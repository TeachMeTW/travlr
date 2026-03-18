package com.example.travlr.util

import android.content.Context
import android.location.Geocoder
import android.location.Location
import com.example.travlr.data.LocationPoint
import java.util.Locale

object GeoUtils {

    // ---- Distance ----

    fun distanceBetween(a: LocationPoint, b: LocationPoint): Float {
        val results = FloatArray(1)
        Location.distanceBetween(
            a.latitude, a.longitude,
            b.latitude, b.longitude,
            results
        )
        return results[0]
    }

    fun totalDistance(points: List<LocationPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            total += distanceBetween(points[i - 1], points[i])
        }
        return total
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000) {
            "%.0f m".format(meters)
        } else {
            "%.1f km".format(meters / 1000.0)
        }
    }

    // ---- Place Clustering ----

    data class Place(
        val centerLat: Double,
        val centerLon: Double,
        val pointCount: Int,
        val visitCount: Int,
        val sessionIds: Set<Long>
    )

    fun clusterPlaces(
        points: List<LocationPoint>,
        radiusM: Float = 100f
    ): List<Place> {
        if (points.isEmpty()) return emptyList()

        data class ClusterAccum(
            var sumLat: Double = 0.0,
            var sumLon: Double = 0.0,
            var count: Int = 0,
            val sessionIds: MutableSet<Long> = mutableSetOf()
        )

        val clusters = mutableListOf<ClusterAccum>()
        val clusterCenters = mutableListOf<Pair<Double, Double>>()

        for (point in points) {
            var bestIdx = -1
            var bestDist = Float.MAX_VALUE

            for (i in clusterCenters.indices) {
                val (cLat, cLon) = clusterCenters[i]
                val results = FloatArray(1)
                Location.distanceBetween(point.latitude, point.longitude, cLat, cLon, results)
                if (results[0] < radiusM && results[0] < bestDist) {
                    bestDist = results[0]
                    bestIdx = i
                }
            }

            if (bestIdx >= 0) {
                val cluster = clusters[bestIdx]
                cluster.sumLat += point.latitude
                cluster.sumLon += point.longitude
                cluster.count++
                point.sessionId?.let { cluster.sessionIds.add(it) }
                clusterCenters[bestIdx] = Pair(
                    cluster.sumLat / cluster.count,
                    cluster.sumLon / cluster.count
                )
            } else {
                val accum = ClusterAccum(
                    sumLat = point.latitude,
                    sumLon = point.longitude,
                    count = 1,
                    sessionIds = mutableSetOf<Long>().also { set ->
                        point.sessionId?.let { set.add(it) }
                    }
                )
                clusters.add(accum)
                clusterCenters.add(Pair(point.latitude, point.longitude))
            }
        }

        return clusters.map { accum ->
            Place(
                centerLat = accum.sumLat / accum.count,
                centerLon = accum.sumLon / accum.count,
                pointCount = accum.count,
                visitCount = accum.sessionIds.size,
                sessionIds = accum.sessionIds
            )
        }
    }

    fun findHomeBase(places: List<Place>): Place? {
        return places.maxByOrNull { it.pointCount }
    }

    fun farthestPointFrom(
        refLat: Double, refLon: Double,
        points: List<LocationPoint>
    ): Pair<LocationPoint, Float>? {
        if (points.isEmpty()) return null
        var best: LocationPoint? = null
        var bestDist = 0f
        for (point in points) {
            val results = FloatArray(1)
            Location.distanceBetween(refLat, refLon, point.latitude, point.longitude, results)
            if (results[0] > bestDist) {
                bestDist = results[0]
                best = point
            }
        }
        return best?.let { Pair(it, bestDist) }
    }

    // ---- Stat Helpers ----

    fun mostActiveHour(timestamps: List<Long>): Int? {
        if (timestamps.isEmpty()) return null
        val hourCounts = IntArray(24)
        val calendar = java.util.Calendar.getInstance()
        for (ts in timestamps) {
            calendar.timeInMillis = ts
            hourCounts[calendar.get(java.util.Calendar.HOUR_OF_DAY)]++
        }
        return hourCounts.indices.maxByOrNull { hourCounts[it] }
    }

    fun formatHourPeriod(hour: Int): String {
        val h12 = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        val amPm = if (hour < 12) "AM" else "PM"
        return when (hour) {
            in 5..8 -> "Early Morning ($h12 $amPm)"
            in 9..11 -> "Morning ($h12 $amPm)"
            12 -> "Noon (12 PM)"
            in 13..16 -> "Afternoon ($h12 $amPm)"
            in 17..20 -> "Evening ($h12 $amPm)"
            else -> "Night ($h12 $amPm)"
        }
    }

    // ---- Reverse Geocoding ----

    @Suppress("DEPRECATION")
    fun reverseGeocode(context: Context, lat: Double, lon: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                // Build a concise name: locality, admin area (or feature name as fallback)
                val parts = listOfNotNull(
                    addr.featureName?.takeIf { it != addr.subThoroughfare && it != addr.thoroughfare },
                    addr.thoroughfare,
                    addr.locality,
                    addr.adminArea
                )
                if (parts.isNotEmpty()) {
                    // Pick the most useful combo: street + city or just city + state
                    val locality = addr.locality
                    val area = addr.adminArea
                    val street = addr.thoroughfare
                    when {
                        locality != null && street != null -> "$street, $locality"
                        locality != null && area != null -> "$locality, $area"
                        locality != null -> locality
                        area != null -> area
                        else -> parts.take(2).joinToString(", ")
                    }
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
