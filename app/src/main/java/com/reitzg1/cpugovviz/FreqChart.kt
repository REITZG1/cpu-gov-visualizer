package com.reitzg1.cpugovviz

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val CoreColors = listOf(
    Color(0xFF59E2C2),
    Color(0xFF7C8CFF),
    Color(0xFFBB7CFF),
    Color(0xFFFF8C7C),
    Color(0xFFFFCC7C),
    Color(0xFF7CFFCC),
    Color(0xFFFF7CC8),
    Color(0xFF7CFF8C),
)

@Composable
fun FreqChart(
    history: List<List<Float>>,
    coreCount: Int,
    maxFreq: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(200.dp)) {
        if (history.isEmpty()) return@Canvas

        val w = size.width
        val h = size.height
        val padding = 32f
        val chartW = w - padding * 2
        val chartH = h - padding * 2
        val fMax = maxFreq.coerceAtLeast(1) / 1000f

        drawGrid(chartW, chartH, padding, fMax)

        for (ci in 0 until coreCount) {
            if (ci >= history.size) break
            val data = history[ci]
            if (data.isEmpty()) continue

            val color = CoreColors[ci % CoreColors.size]
            val path = Path()
            var first = true

            for (i in data.indices) {
                val x = padding + (i.toFloat() / (data.size - 1).coerceAtLeast(1)) * chartW
                val y = padding + chartH - (data[i] / fMax).coerceIn(0f, 1f) * chartH

                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(path, color, style = Stroke(width = 2.5f))
        }

        drawLegend(coreCount, w, h)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrid(
    chartW: Float, chartH: Float, pad: Float, fMax: Float
) {
    val gridColor = Color(0xFF1E3550)
    val gridCount = 4

    for (i in 0..gridCount) {
        val y = pad + (chartH / gridCount) * i
        drawLine(gridColor, Offset(pad, y), Offset(pad + chartW, y), strokeWidth = 1f)

        val label = ((fMax * (1f - i.toFloat() / gridCount))).roundToInt().toString()
        drawLine(gridColor, Offset(pad, y), Offset(pad - 4, y), strokeWidth = 0.5f)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLegend(coreCount: Int, w: Float, h: Float) {
    val legendY = h - 8f
    var x = 8f

    for (i in 0 until coreCount) {
        val color = CoreColors[i % CoreColors.size]
        drawCircle(color, radius = 4f, center = Offset(x, legendY))
        x += 14f
    }
}
