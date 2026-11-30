package com.md.gallery.util

import com.md.gallery.data.db.GeoRow
import com.md.gallery.data.media.Trip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Trips {
    fun km(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(bLat - aLat)
        val dLon = Math.toRadians(bLon - aLon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }

    /** Clusters geotagged photos by time gap (<= 2 days) and distance, dropping clusters near "home". */
    fun cluster(rows: List<GeoRow>, minPhotos: Int = 5, zone: ZoneId = ZoneId.systemDefault()): List<Trip> {
        if (rows.isEmpty()) return emptyList()
        val sorted = rows.sortedBy { it.dateMs }
        // Home = most common 0.1° cell.
        val home = sorted.groupBy { (it.lat * 10).toInt() to (it.lon * 10).toInt() }.maxByOrNull { it.value.size }!!.value
            .let { g -> g.map { it.lat }.average() to g.map { it.lon }.average() }

        val groups = ArrayList<MutableList<GeoRow>>()
        for (r in sorted) {
            val cur = groups.lastOrNull()
            val first = cur?.firstOrNull()
            val last = cur?.lastOrNull()
            if (cur != null && first != null && last != null &&
                r.dateMs - last.dateMs <= 2 * 24 * 3600_000L && km(first.lat, first.lon, r.lat, r.lon) < 100
            ) cur += r else groups += mutableListOf(r)
        }
        val fmtDay = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        val fmtYear = DateTimeFormatter.ofPattern("yyyy", Locale.getDefault())
        return groups.filter { g ->
            g.size >= minPhotos && km(g.map { it.lat }.average(), g.map { it.lon }.average(), home.first, home.second) > 30
        }.reversed().mapIndexed { i, g ->
            val s = Instant.ofEpochMilli(g.first().dateMs).atZone(zone)
            val e = Instant.ofEpochMilli(g.last().dateMs).atZone(zone)
            val range = if (s.toLocalDate() == e.toLocalDate()) s.format(fmtDay) else "${s.format(fmtDay)}–${e.format(fmtDay)}"
            Trip(i, "Trip · $range, ${s.format(fmtYear)}", g.map { it.id }, g.first().dateMs, g.last().dateMs)
        }
    }

    /** Grid-based clustering for the map: cell size shrinks as zoom grows. */
    data class Cluster(val lat: Double, val lon: Double, val ids: List<Long>)

    fun mapClusters(rows: List<GeoRow>, zoom: Double): List<Cluster> {
        val cell = 48.0 / (256.0 * 2.0.pow(zoom)) * 360.0
        return rows.groupBy { (it.lat / cell).toLong() to (it.lon / cell).toLong() }.values.map { g ->
            Cluster(g.map { it.lat }.average(), g.map { it.lon }.average(), g.map { it.id })
        }
    }

    @Suppress("unused") private fun clamp(v: Double) = max(-1.0, min(1.0, v))
}
