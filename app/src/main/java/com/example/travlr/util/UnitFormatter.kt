package com.example.travlr.util

object UnitFormatter {

    fun formatDistance(meters: Double, unit: UnitSystem): String {
        return when (unit) {
            UnitSystem.METRIC -> {
                if (meters < 1000) "%.0f m".format(meters)
                else "%.1f km".format(meters / 1000.0)
            }
            UnitSystem.IMPERIAL -> {
                val feet = meters * 3.28084
                if (feet < 5280) "%.0f ft".format(feet)
                else "%.1f mi".format(meters / 1609.344)
            }
        }
    }

    fun formatSpeed(metersPerSecond: Float, unit: UnitSystem): String {
        return when (unit) {
            UnitSystem.METRIC -> "%.0f km/h".format(metersPerSecond * 3.6)
            UnitSystem.IMPERIAL -> "%.0f mph".format(metersPerSecond * 2.23694)
        }
    }

    fun speedValue(metersPerSecond: Float, unit: UnitSystem): Float {
        return when (unit) {
            UnitSystem.METRIC -> metersPerSecond * 3.6f
            UnitSystem.IMPERIAL -> metersPerSecond * 2.23694f
        }
    }

    fun speedUnit(unit: UnitSystem): String {
        return when (unit) {
            UnitSystem.METRIC -> "km/h"
            UnitSystem.IMPERIAL -> "mph"
        }
    }

    fun formatAltitude(meters: Double, unit: UnitSystem): String {
        return when (unit) {
            UnitSystem.METRIC -> "%.0fm alt".format(meters)
            UnitSystem.IMPERIAL -> "%.0fft alt".format(meters * 3.28084)
        }
    }

    fun altitudeValue(meters: Float, unit: UnitSystem): Float {
        return when (unit) {
            UnitSystem.METRIC -> meters
            UnitSystem.IMPERIAL -> meters * 3.28084f
        }
    }

    fun altitudeUnit(unit: UnitSystem): String {
        return when (unit) {
            UnitSystem.METRIC -> "m"
            UnitSystem.IMPERIAL -> "ft"
        }
    }
}
