package com.example.travlr.util

import android.graphics.Color

object SpeedColorMapper {
    /**
     * Maps a speed value to a color on the green→yellow→red spectrum.
     * Green at slow, yellow at mid, red at fast.
     */
    fun speedToColor(speed: Float, minSpeed: Float, maxSpeed: Float): Int {
        val range = (maxSpeed - minSpeed).coerceAtLeast(0.001f)
        val ratio = ((speed - minSpeed) / range).coerceIn(0f, 1f)
        val hue = 120f * (1f - ratio)
        return Color.HSVToColor(floatArrayOf(hue, 0.9f, 0.9f))
    }
}
