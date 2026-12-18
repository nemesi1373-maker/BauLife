package com.baulife.app

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Un punto del grafico: etichetta sull'asse X, valore sull'asse Y, testo sopra il punto e colore. */
data class ChartPoint(val xLabel: String, val value: Float, val valueLabel: String, val color: Color)

/**
 * Grafico a linea disegnato a mano (nessuna libreria esterna).
 * - Asse X: etichette (date/settimane); asse Y: valori con griglia.
 * - Linea che collega i punti e valore numerico sopra ogni punto.
 * - Toccando un punto viene evidenziato.
 * yFixed: se non nullo usa questi limiti e queste etichette (es. scala appetito 1..4).
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    lineColor: Color,
    yUnit: String = "",
    yFixed: Pair<Float, Float>? = null,
    yTickLabels: Map<Float, String>? = null,
    modifier: Modifier = Modifier
) {
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val positions = remember(points) { mutableListOf<Offset>() }
    Canvas(
        modifier.fillMaxWidth().height(240.dp).pointerInput(points) {
            detectTapGestures { tap ->
                selected = positions.indices.minByOrNull { abs(positions[it].x - tap.x) }
                    ?.takeIf { abs(positions[it].x - tap.x) < 60f }
            }
        }
    ) {
        if (points.isEmpty()) return@Canvas
        val left = 110f; val right = size.width - 30f
        val top = 50f; val bottom = size.height - 70f
        val minV: Float; val maxV: Float
        if (yFixed != null) { minV = yFixed.first; maxV = yFixed.second } else {
            val lo = points.minOf { it.value }; val hi = points.maxOf { it.value }
            val pad = maxOf((hi - lo) * 0.2f, 0.5f)
            minV = lo - pad; maxV = hi + pad
        }
        fun y(v: Float) = bottom - (v - minV) / (maxV - minV) * (bottom - top)
        val text = Paint().apply { isAntiAlias = true; textSize = 26f; color = android.graphics.Color.DKGRAY }
        val grid = Color(0x22000000)
        // Griglia e etichette asse Y
        val ticks = yTickLabels?.keys?.toList() ?: (0..4).map { minV + (maxV - minV) * it / 4f }
        ticks.forEach { t ->
            drawLine(grid, Offset(left, y(t)), Offset(right, y(t)), 2f)
            val label = yTickLabels?.get(t) ?: String.format("%.1f%s", t, yUnit)
            drawContext.canvas.nativeCanvas.drawText(label, 4f, y(t) + 9f, text)
        }
        drawLine(Color.Gray, Offset(left, bottom), Offset(right, bottom), 3f)
        // Posizioni X
        positions.clear()
        val step = if (points.size == 1) 0f else (right - left - 40f) / (points.size - 1)
        points.forEachIndexed { i, p ->
            val x = if (points.size == 1) (left + right) / 2 else left + 20f + i * step
            positions.add(Offset(x, y(p.value)))
        }
        // Linea
        val path = Path()
        positions.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(path, lineColor, style = Stroke(width = 5f))
        // Punti, valori ed etichette X (diradate se tante)
        val every = maxOf(1, points.size / 6)
        val small = Paint(text).apply { textSize = 22f; textAlign = Paint.Align.CENTER }
        val bold = Paint(text).apply { textSize = 25f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        points.forEachIndexed { i, p ->
            val o = positions[i]
            val isSel = selected == i
            drawCircle(p.color, if (isSel) 14f else 9f, o)
            drawCircle(Color.White, if (isSel) 6f else 4f, o)
            if (isSel || points.size <= 12 || i % every == 0)
                drawContext.canvas.nativeCanvas.drawText(p.valueLabel, o.x, o.y - 20f, bold.apply {
                    color = if (isSel) lineColor.toArgb() else android.graphics.Color.DKGRAY })
            if (i % every == 0 || i == points.lastIndex)
                drawContext.canvas.nativeCanvas.drawText(p.xLabel, o.x, bottom + 34f, small)
        }
    }
}
