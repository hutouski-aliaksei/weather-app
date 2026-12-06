package dev.weatherapp.ui

import dev.weatherapp.core.location.Geo
import dev.weatherapp.core.model.Place

/** State of the "my location" page. */
sealed interface CurrentLocation {
    /** The user hid the page. */
    data object Disabled : CurrentLocation

    data object NoPermission : CurrentLocation

    /** Looking for the first position; nothing found earlier. */
    data object Locating : CurrentLocation

    /** Location is off or no position came; nothing found earlier. */
    data object Unavailable : CurrentLocation

    /** [place] is the latest known position; [updating] while a newer one is being looked for. */
    data class Ready(val place: Place, val updating: Boolean = false) : CurrentLocation
}

/** One swipeable page of the main screen. */
sealed interface Page {
    val key: String
    val place: Place?

    data class Current(val state: CurrentLocation) : Page {
        override val key get() = "current"
        override val place get() = (state as? CurrentLocation.Ready)?.place
    }

    data class Saved(override val place: Place) : Page {
        override val key get() = place.id
    }

    /** A search result being looked at before (or without) bookmarking it. */
    data class Preview(override val place: Place) : Page {
        override val key get() = "preview:${place.id}"
    }
}

object Pages {
    /** "My location" first (unless hidden), then bookmarks in the user's order, then a previewed place. */
    fun build(useLocation: Boolean, current: CurrentLocation, bookmarks: List<Place>, preview: Place?): List<Page> = buildList {
        if (useLocation) add(Page.Current(current))
        bookmarks.forEach { add(Page.Saved(it)) }
        if (preview != null && bookmarks.none { it.id == preview.id }) add(Page.Preview(preview))
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double) = Geo.distanceKm(lat1, lon1, lat2, lon2)

    /** "Lithuania, Kaunas County" — the second line of a place in lists. */
    fun subtitle(place: Place): String = listOfNotNull(place.country, place.region?.takeIf { it != place.name })
        .distinct().joinToString(", ")

    /** Where an item dragged from [from] by [offsetRows] rows lands, kept inside the list. */
    fun dropIndex(from: Int, offsetRows: Int, size: Int): Int = (from + offsetRows).coerceIn(0, (size - 1).coerceAtLeast(0))
}
