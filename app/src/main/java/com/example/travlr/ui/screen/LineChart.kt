package com.example.travlr.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun LineChart(
    label: String,
    values: List<Float>,
    lineColor: Color,
    unit: String,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return

    val min = values.min()
    val max = values.max()
    val range = (max - min).coerceAtLeast(0.001f)

    Column(modifier = modifier) {
        Text(
            text = "$label  (${formatChartValue(min, unit)} – ${formatChartValue(max, unit)})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(top = 4.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (values.size - 1)

            // Fill area under curve
            val fillPath = Path().apply {
                moveTo(0f, h)
                values.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = h - ((v - min) / range) * h
                    lineTo(x, y)
                }
                lineTo(w, h)
                close()
            }
            drawPath(fillPath, color = lineColor.copy(alpha = 0.15f))

            // Line
            val linePath = Path().apply {
                values.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = h - ((v - min) / range) * h
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(linePath, color = lineColor, style = Stroke(width = 3f))
        }
    }
}

private fun formatChartValue(value: Float, unit: String): String {
    return when {
        value >= 1000 -> "%.0f%s".format(value, unit)
        value >= 100 -> "%.0f%s".format(value, unit)
        value >= 10 -> "%.1f%s".format(value, unit)
        else -> "%.1f%s".format(value, unit)
    }
}
