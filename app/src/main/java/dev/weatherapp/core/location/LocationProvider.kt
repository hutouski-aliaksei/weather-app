package dev.weatherapp.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import dev.weatherapp.core.model.Place
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * The phone's position for the "my location" page. Approximate location is enough for
 * weather, so the app asks only for ACCESS_COARSE_LOCATION (about 1–3 km).
 */
class LocationProvider(private val context: Context) {
    private val fused = LocationServices.getFusedLocationProviderClient(context)

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean =
        context.getSystemService(LocationManager::class.java)?.isLocationEnabled == true

    /** A fresh fix, or the last known one if none arrives in time; null without permission or location. */
    @SuppressLint("MissingPermission")
    suspend fun currentFix(): Location? {
        if (!hasPermission()) return null
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(10 * 60_000L)
            .setDurationMillis(15_000L)
            .build()
        val fresh = runCatching {
            withTimeoutOrNull(16_000L) {
                val cancel = CancellationTokenSource()
                try { fused.getCurrentLocation(request, cancel.token).await() } finally { cancel.cancel() }
            }
        }.getOrNull()
        return fresh ?: runCatching { fused.lastLocation.await() }.getOrNull()
    }

    /** The town at [location] in the UI language; null when the system geocoder has no answer. */
    suspend fun describe(location: Location, locale: Locale): Place? {
        if (!Geocoder.isPresent()) return null
        val address: Address = suspendCancellableCoroutine { cont ->
            Geocoder(context, locale).getFromLocation(
                location.latitude, location.longitude, 1,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses.firstOrNull()) }
                    override fun onError(errorMessage: String?) { cont.resume(null) }
                },
            )
        } ?: return null
        val name = address.locality ?: address.subAdminArea ?: address.adminArea ?: address.featureName ?: return null
        return currentPlace(location.latitude, location.longitude, name, address.adminArea, address.countryName)
    }

    companion object {
        /**
         * The "my location" place. Its id follows a ~1 km grid, so the forecast cache is reused while
         * the phone stays in the same area and a new forecast is fetched after a move.
         */
        fun currentPlace(lat: Double, lon: Double, name: String, region: String?, country: String?) = Place(
            id = gridId(lat, lon), name = name, region = region, country = country,
            latitude = lat, longitude = lon, isCurrentLocation = true,
        )

        fun gridId(lat: Double, lon: Double) = "gps:${(lat * 100).roundToInt()},${(lon * 100).roundToInt()}"
    }
}

private suspend fun <T> Task<T>.await(): T? = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task -> cont.resume(if (task.isSuccessful) task.result else null) }
}
