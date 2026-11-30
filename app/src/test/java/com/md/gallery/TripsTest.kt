package com.md.gallery

import com.md.gallery.data.db.GeoRow
import com.md.gallery.util.Trips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class TripsTest {
    private val day = 86_400_000L

    @Test fun findsATripAwayFromHome() {
        val home = (0 until 30).map { GeoRow(it.toLong(), 40.0, -74.0, it * day) }
        val trip = (0 until 8).map { GeoRow(100L + it, 48.85, 2.35, 60 * day + it * 3_600_000L) }
        val trips = Trips.cluster(home + trip, zone = ZoneOffset.UTC)
        assertEquals(1, trips.size)
        assertEquals(8, trips[0].ids.size)
    }

    @Test fun smallClustersAreIgnored() {
        val rows = (0 until 30).map { GeoRow(it.toLong(), 40.0, -74.0, it * day) } + GeoRow(99, 10.0, 10.0, 100 * day)
        assertTrue(Trips.cluster(rows, zone = ZoneOffset.UTC).isEmpty())
    }

    @Test fun mapClustersMergeNearbyPointsAtLowZoom() {
        val rows = listOf(GeoRow(1, 10.0, 10.0, 0), GeoRow(2, 10.001, 10.001, 0), GeoRow(3, -30.0, 100.0, 0))
        assertEquals(2, Trips.mapClusters(rows, 3.0).size)
        assertEquals(3, Trips.mapClusters(rows, 20.0).size)
    }
}
