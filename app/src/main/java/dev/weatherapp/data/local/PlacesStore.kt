package dev.weatherapp.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.remote.OpenMeteoClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer

/** Saved bookmarks in user order (the order of swiping on the main screen). */
class PlacesStore(private val store: DataStore<Preferences>) {

    val places: Flow<List<Place>> = store.data.map { decode(it[KEY]) }

    suspend fun add(place: Place) = update { list ->
        if (list.any { it.id == place.id }) list else list + place.copy(isCurrentLocation = false)
    }

    suspend fun remove(placeId: String) = update { list -> list.filterNot { it.id == placeId } }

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
        val SERIALIZER = ListSerializer(Place.serializer())
    }
}
