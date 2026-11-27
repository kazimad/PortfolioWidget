package com.portfoliowidget.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.portfoliowidget.data.ChartPoint
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

fun ChartPoint.date(): String =
    dayFormat.format(Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()))

/** Price line with a gradient fill, dashed baseline at the first value, and touch-to-inspect. */
@Composable
fun PriceChart(
    points: List<ChartPoint>,
    color: Color,
    label: (ChartPoint) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
) {
    if (points.size < 2) return
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val guide = MaterialTheme.colorScheme.outline

    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(
            Modifier
                .matchParentSize()
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { selected = nearest(points, it.x, size.width.toFloat()) },
                        onDragEnd = { selected = null },
                        onDragCancel = { selected = null },
                        onHorizontalDrag = { change, _ ->
                            selected = nearest(points, change.position.x, size.width.toFloat())
                        },
                    )
                }
                .pointerInput(points) {
                    detectTapGestures { selected = nearest(points, it.x, size.width.toFloat()) }
                },
        ) {
            val minT = points.first().epochSec.toFloat()
            val spanT = (points.last().epochSec - points.first().epochSec).coerceAtLeast(1).toFloat()
            val minV = points.minOf { it.close }
            val maxV = points.maxOf { it.close }
            val spanV = (maxV - minV).takeIf { it > 0 } ?: 1.0
            val pad = 6f
            fun x(p: ChartPoint) = (p.epochSec - minT) / spanT * size.width
            fun y(v: Double) = pad + ((maxV - v) / spanV).toFloat() * (size.height - 2 * pad)

            val line = Path()
            points.forEachIndexed { i, p ->
                if (i == 0) line.moveTo(x(p), y(p.close)) else line.lineTo(x(p), y(p.close))
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(x(points.last()), size.height)
                lineTo(x(points.first()), size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)))
            val baseY = y(points.first().close)
            drawLine(
                guide.copy(alpha = 0.6f), Offset(0f, baseY), Offset(size.width, baseY),
                strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
            )
            drawPath(line, color, style = Stroke(width = 4f))

            selected?.let { idx ->
                val p = points[idx]
                drawLine(guide, Offset(x(p), 0f), Offset(x(p), size.height), strokeWidth = 2f)
                drawCircle(color, radius = 9f, center = Offset(x(p), y(p.close)))
            }
        }
        selected?.let { idx ->
            Text(
                text = label(points[idx]),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }
    }
}

data class Series(val name: String, val color: Color, val points: List<ChartPoint>)

/** Several assets on one chart, each as % change from its first point. */
@Composable
fun ComparisonChart(series: List<Series>, modifier: Modifier = Modifier, height: Dp = 200.dp) {
    val usable = series.filter { it.points.size >= 2 }
    if (usable.isEmpty()) return
    val guide = MaterialTheme.colorScheme.outline
    Canvas(modifier.fillMaxWidth().height(height)) {
        val normalized = usable.map { s ->
            val base = s.points.first().close
            s to s.points.map { it.epochSec to (it.close - base) / base * 100 }
        }
        val minT = normalized.minOf { it.second.first().first }.toFloat()
        val maxT = normalized.maxOf { it.second.last().first }.toFloat()
        val spanT = (maxT - minT).coerceAtLeast(1f)
        val all = normalized.flatMap { n -> n.second.map { it.second } }
        val minV = minOf(all.min(), 0.0)
        val maxV = maxOf(all.max(), 0.0)
        val spanV = (maxV - minV).takeIf { it > 0 } ?: 1.0
        val pad = 6f
        fun x(t: Long) = (t - minT) / spanT * size.width
        fun y(v: Double) = pad + ((maxV - v) / spanV).toFloat() * (size.height - 2 * pad)

        val zero = y(0.0)
        drawLine(
            guide.copy(alpha = 0.6f), Offset(0f, zero), Offset(size.width, zero),
            strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
        normalized.forEach { (s, pts) ->
            val path = Path()
            pts.forEachIndexed { i, (t, v) -> if (i == 0) path.moveTo(x(t), y(v)) else path.lineTo(x(t), y(v)) }
            drawPath(path, s.color, style = Stroke(width = 3.5f))
        }
    }
}

private fun nearest(points: List<ChartPoint>, px: Float, width: Float): Int {
    val minT = points.first().epochSec
    val spanT = (points.last().epochSec - minT).coerceAtLeast(1)
    val t = minT + (px / width).coerceIn(0f, 1f) * spanT
    return points.indices.minBy { abs(points[it].epochSec - t) }
}
