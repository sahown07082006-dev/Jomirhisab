package com.rafi.jomi.ui.screens.area

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.rafi.jomi.R
import com.rafi.jomi.core.Motion
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.core.rememberReduceMotion
import com.rafi.jomi.ui.theme.CardShape
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

sealed interface SketchSpec {
    val unitLabel: String

    data class Triangle(
        val a: Double,
        val b: Double,
        val c: Double,
        override val unitLabel: String
    ) : SketchSpec

    data class Quadrilateral(
        val a: Double,
        val b: Double,
        val c: Double,
        val d: Double,
        val p: Double,
        override val unitLabel: String
    ) : SketchSpec
}

private data class SketchPoint(val x: Float, val y: Float)

private data class SketchEdge(
    val fromIndex: Int,
    val toIndex: Int,
    val length: Double,
    val isDiagonal: Boolean = false
)

private data class SketchGeometry(
    val vertices: List<SketchPoint>,
    val edges: List<SketchEdge>
)

@Composable
fun LandSketchCard(
    spec: SketchSpec,
    banglaDigits: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.area_sketch_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LandSketch(
                spec = spec,
                banglaDigits = banglaDigits,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )
        }
    }
}

/**
 * Draws a scaled geometric land plot with sequential edge draw-in animation,
 * fill fade-in, edge length labels, and a dashed diagonal when applicable.
 */
@Composable
fun LandSketch(
    spec: SketchSpec,
    banglaDigits: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceMotion()
    val drawProgress = remember { Animatable(0f) }
    val fillAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            drawProgress.snapTo(1f)
            fillAlpha.snapTo(1f)
        } else {
            drawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = Motion.duration(Motion.SKETCH_DRAW_MS, reduceMotion),
                    easing = Motion.StandardEasing
                )
            )
            fillAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = Motion.duration(Motion.STANDARD_MS, reduceMotion),
                    easing = Motion.StandardEasing
                )
            )
        }
    }

    val geometry = remember(spec) { buildSketchGeometry(spec) }
    val textMeasurer = rememberTextMeasurer()

    val primaryColor = MaterialTheme.colorScheme.primary
    val diagonalColor = MaterialTheme.colorScheme.tertiary
    val labelColor = MaterialTheme.colorScheme.onSurface
    val labelBgColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)

    Canvas(modifier = modifier) {
        if (geometry.vertices.size < 3) return@Canvas

        val minX = geometry.vertices.minOf { it.x }
        val maxX = geometry.vertices.maxOf { it.x }
        val minY = geometry.vertices.minOf { it.y }
        val maxY = geometry.vertices.maxOf { it.y }

        val shapeW = maxX - minX
        val shapeH = maxY - minY
        if (shapeW <= 0f || shapeH <= 0f) return@Canvas

        val paddingPx = 36.dp.toPx()
        val availW = (size.width - paddingPx * 2f).coerceAtLeast(1f)
        val availH = (size.height - paddingPx * 2f).coerceAtLeast(1f)
        val scale = min(availW / shapeW, availH / shapeH)

        val offsetX = (size.width - shapeW * scale) / 2f - minX * scale
        val offsetY = (size.height - shapeH * scale) / 2f - minY * scale

        val points = geometry.vertices.map { v ->
            Offset(x = v.x * scale + offsetX, y = v.y * scale + offsetY)
        }

        val centroid = Offset(
            x = points.map { it.x }.average().toFloat(),
            y = points.map { it.y }.average().toFloat()
        )

        if (fillAlpha.value > 0f) {
            val fillPath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
                close()
            }
            drawPath(
                path = fillPath,
                color = primaryColor.copy(alpha = 0.14f * fillAlpha.value)
            )
        }

        val totalSegments = geometry.edges.size.coerceAtLeast(1)
        val strokePx = 2.5.dp.toPx()
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

        geometry.edges.forEachIndexed { index, edge ->
            val segProgress = ((drawProgress.value * totalSegments) - index).coerceIn(0f, 1f)
            if (segProgress <= 0f) return@forEachIndexed

            val start = points[edge.fromIndex]
            val end = points[edge.toIndex]
            val currentEnd = Offset(
                x = start.x + (end.x - start.x) * segProgress,
                y = start.y + (end.y - start.y) * segProgress
            )

            drawLine(
                color = if (edge.isDiagonal) diagonalColor else primaryColor,
                start = start,
                end = currentEnd,
                strokeWidth = if (edge.isDiagonal) strokePx * 0.8f else strokePx,
                cap = StrokeCap.Round,
                pathEffect = if (edge.isDiagonal) dashEffect else null
            )
        }

        if (drawProgress.value > 0f) {
            val vertexRadius = 3.5.dp.toPx()
            points.forEach { pt ->
                drawCircle(
                    color = primaryColor,
                    radius = vertexRadius,
                    center = pt
                )
            }
        }

        if (drawProgress.value >= 1f) {
            geometry.edges.forEach { edge ->
                val start = points[edge.fromIndex]
                val end = points[edge.toIndex]
                val labelText = formatEdgeLabel(edge.length, spec.unitLabel, banglaDigits)
                drawEdgeLabel(
                    textMeasurer = textMeasurer,
                    text = labelText,
                    start = start,
                    end = end,
                    centroid = centroid,
                    isDiagonal = edge.isDiagonal,
                    style = labelStyle,
                    bgColor = labelBgColor
                )
            }
        }
    }
}

private fun DrawScope.drawEdgeLabel(
    textMeasurer: TextMeasurer,
    text: String,
    start: Offset,
    end: Offset,
    centroid: Offset,
    isDiagonal: Boolean,
    style: TextStyle,
    bgColor: androidx.compose.ui.graphics.Color
) {
    val measured = textMeasurer.measure(text = text, style = style)
    val midX = (start.x + end.x) / 2f
    val midY = (start.y + end.y) / 2f

    val offsetDistance = 14.dp.toPx()
    val anchor = if (isDiagonal) {
        Offset(midX, midY - offsetDistance * 0.7f)
    } else {
        val dx = midX - centroid.x
        val dy = midY - centroid.y
        val len = hypot(dx, dy)
        if (len > 0.001f) {
            Offset(midX + (dx / len) * offsetDistance, midY + (dy / len) * offsetDistance)
        } else {
            Offset(midX, midY - offsetDistance)
        }
    }

    val topLeftX = (anchor.x - measured.size.width / 2f)
        .coerceIn(2f, (size.width - measured.size.width - 2f).coerceAtLeast(2f))
    val topLeftY = (anchor.y - measured.size.height / 2f)
        .coerceIn(2f, (size.height - measured.size.height - 2f).coerceAtLeast(2f))

    val padX = 4.dp.toPx()
    val padY = 2.dp.toPx()
    drawRect(
        color = bgColor,
        topLeft = Offset((topLeftX - padX).coerceAtLeast(0f), (topLeftY - padY).coerceAtLeast(0f)),
        size = androidx.compose.ui.geometry.Size(
            width = measured.size.width + padX * 2f,
            height = measured.size.height + padY * 2f
        )
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(topLeftX, topLeftY)
    )
}

private fun formatEdgeLabel(length: Double, unitLabel: String, banglaDigits: Boolean): String {
    val num = NumberFormat.formatNumber(
        value = length,
        maxDecimals = 2,
        useGrouping = false,
        banglaDigits = banglaDigits,
        applySmallValueRule = false
    )
    return if (unitLabel.isNotBlank()) "$num $unitLabel" else num
}

private fun buildSketchGeometry(spec: SketchSpec): SketchGeometry {
    return when (spec) {
        is SketchSpec.Triangle -> {
            val a = spec.a
            val b = spec.b
            val c = spec.c
            val cx = (a * a + c * c - b * b) / (2.0 * c)
            val cy = sqrt(max(0.0, a * a - cx * cx))
            val vertices = listOf(
                SketchPoint(0f, 0f),
                SketchPoint(c.toFloat(), 0f),
                SketchPoint(cx.toFloat(), (-cy).toFloat())
            )
            val edges = listOf(
                SketchEdge(0, 1, c),
                SketchEdge(1, 2, b),
                SketchEdge(2, 0, a)
            )
            SketchGeometry(vertices = vertices, edges = edges)
        }

        is SketchSpec.Quadrilateral -> {
            val a = spec.a
            val b = spec.b
            val c = spec.c
            val d = spec.d
            val p = spec.p
            val bx = (a * a + p * p - b * b) / (2.0 * p)
            val by = sqrt(max(0.0, a * a - bx * bx))
            val dx = (d * d + p * p - c * c) / (2.0 * p)
            val dy = -sqrt(max(0.0, d * d - dx * dx))
            val vertices = listOf(
                SketchPoint(0f, 0f),
                SketchPoint(bx.toFloat(), (-by).toFloat()),
                SketchPoint(p.toFloat(), 0f),
                SketchPoint(dx.toFloat(), (-dy).toFloat())
            )
            val edges = listOf(
                SketchEdge(0, 1, a),
                SketchEdge(1, 2, b),
                SketchEdge(2, 3, c),
                SketchEdge(3, 0, d),
                SketchEdge(0, 2, p, isDiagonal = true)
            )
            SketchGeometry(vertices = vertices, edges = edges)
        }
    }
}
