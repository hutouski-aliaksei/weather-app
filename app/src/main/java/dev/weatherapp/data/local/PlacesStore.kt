package dev.weatherapp.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.remote.OpenMeteoClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer

/**
 * Saved bookmarks in user order (the order of swiping on the main screen), plus the
 * "my location" page: whether it is shown, the last place found for it, and whether the
 * app has already asked for the location permission.
 */
class PlacesStore(private val store: DataStore<Preferences>) {

    val places: Flow<List<Place>> = store.data.map { decode(it[KEY]) }

    /** Show the "my location" page. On by default; the user can hide it after refusing the permission. */
    val useLocation: Flow<Boolean> = store.data.map { it[USE_LOCATION] ?: true }

    val lastCurrentPlace: Flow<Place?> = store.data.map { prefs ->
        prefs[CURRENT]?.let { runCatching { OpenMeteoClient.JSON.decodeFromString(Place.serializer(), it) }.getOrNull() }
    }

    val locationAsked: Flow<Boolean> = store.data.map { it[ASKED] ?: false }

    suspend fun setUseLocation(on: Boolean) = store.edit { it[USE_LOCATION] = on }

    suspend fun setLastCurrentPlace(place: Place) =
        store.edit { it[CURRENT] = OpenMeteoClient.JSON.encodeToString(Place.serializer(), place) }

    suspend fun setLocationAsked() = store.edit { it[ASKED] = true }

    suspend fun add(place: Place) = update { list ->
        if (list.any { it.id == place.id }) list else list + place.copy(isCurrentLocation = false)
    }

    suspend fun remove(placeId: String) = update { list -> list.filterNot { it.id == placeId } }

    /** Updates a saved place in place (e.g. its name in a new UI language). */
    suspend fun replace(place: Place) = update { list -> list.map { if (it.id == place.id) place.copy(isCurrentLocation = false) else it } }

    suspend fun move(from: Int, to: Int) = update { list ->
        if (from !in list.indices || to !in list.indices) list
        else list.toMutableList().apply { add(to, removeAt(from)) }
    }

    private suspend fun update(change: (List<Place>) -> List<Place>) {
        store.edit { prefs -> prefs[KEY] = encode(change(decode(prefs[KEY]))) }
    }

    private fun decode(raw: String?): List<Place> =
        raw?.let { runCatching { OpenMeteoClient.JSON.decodeFromString(SERIALIZER, it) }.getOrNull() }.orEmpty()

    private fun encode(list: List<Place>): String = OpenMeteoClient.JSON.encodeToString(SERIALIZER, list)

    private companion object {
        val KEY = stringPreferencesKey("places")
        val USE_LOCATION = booleanPreferencesKey("use_location")
        val CURRENT = stringPreferencesKey("current_place")
        val ASKED = booleanPreferencesKey("location_asked")
        val SERIALIZER = ListSerializer(Place.serializer())
    }
}
