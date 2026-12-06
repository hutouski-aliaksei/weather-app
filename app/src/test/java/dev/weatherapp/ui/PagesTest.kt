package dev.weatherapp.ui

import dev.weatherapp.core.location.LocationProvider
import dev.weatherapp.core.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PagesTest {
    private val kaunas = Place("geo:1", "Kaunas", "Kaunas County", "Lithuania", 54.9, 23.9)
    private val klaipeda = Place("geo:2", "Klaipėda", "Klaipėda County", "Lithuania", 55.7, 21.1)
    private val riga = Place("geo:3", "Riga", "Riga", "Latvia", 56.95, 24.1)

    @Test
    fun `my location first, then bookmarks, then a previewed place`() {
        val pages = Pages.build(true, CurrentLocation.Locating, listOf(kaunas, klaipeda), riga)
        assertEquals(listOf("current", "geo:1", "geo:2", "preview:geo:3"), pages.map { it.key })
    }

    @Test
    fun `hidden location page and a preview that is already saved`() {
        val pages = Pages.build(false, CurrentLocation.Disabled, listOf(kaunas), kaunas)
        assertEquals(listOf("geo:1"), pages.map { it.key })
    }

    @Test
    fun `current page keeps its key while its state changes`() {
        val ready = CurrentLocation.Ready(LocationProvider.currentPlace(54.687, 25.28, "Vilnius", null, null))
        assertEquals(Page.Current(CurrentLocation.Locating).key, Page.Current(ready).key)
        assertEquals("Vilnius", Page.Current(ready).place?.name)
    }

    @Test
    fun `grid id changes only after a real move`() {
        val a = LocationProvider.gridId(54.6872, 25.2797)
        assertEquals(a, LocationProvider.gridId(54.6890, 25.2810))
        assertNotEquals(a, LocationProvider.gridId(54.70, 25.30))
    }

    @Test
    fun `distance, subtitle and drop index`() {
        assertEquals(92.0, Pages.distanceKm(54.6872, 25.2797, 54.8985, 23.9036), 2.0) // Vilnius–Kaunas
        assertEquals("Lithuania, Kaunas County", Pages.subtitle(kaunas))
        assertEquals("Latvia", Pages.subtitle(riga)) // region equal to the name is dropped
        assertEquals(0, Pages.dropIndex(2, -5, 4))
        assertEquals(3, Pages.dropIndex(1, 9, 4))
        assertEquals(2, Pages.dropIndex(1, 1, 4))
    }
}
