package com.rafi.jomi.report

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.ui.screens.area.SketchSpec
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ReportLine(
    val label: String,
    val value: String
)

data class ReportData(
    val title: String,
    val inputs: List<ReportLine> = emptyList(),
    val results: List<ReportLine> = emptyList(),
    val sketch: SketchSpec? = null,
    val note: String? = null
)

/**
 * Generates shareable text, 1080px PNG bitmap cards, and A4 PDF documents for calculation results
 * and saved land cards.
 */
object ReportBuilder {

    private const val APP_NAME = "জমির হিসাব"
    private const val APP_FOOTER = "জমির হিসাব অ্যাপ"
    private const val APPROX_NOTE = "আনুমানিক হিসাব। দলিল ও সার্ভেয়ারের মাপ মিলিয়ে নিন।"

    private const val IMAGE_WIDTH = 1080
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842

    private const val COLOR_BG = 0xFFFAF8F3.toInt()
    private const val COLOR_PRIMARY = 0xFF1F7A4D.toInt()
    private const val COLOR_PRIMARY_SOFT = 0xFFC9EFD8.toInt()
    private const val COLOR_SURFACE = 0xFFEFEBE2.toInt()
    private const val COLOR_TEXT = 0xFF1B1C18.toInt()
    private const val COLOR_MUTED = 0xFF5A5D54.toInt()
    private const val COLOR_OUTLINE = 0x4D7A7D74

    fun buildText(data: ReportData): String {
        val sb = StringBuilder()
        sb.appendLine(data.title)
        sb.appendLine("──────────")

        if (data.inputs.isNotEmpty()) {
            data.inputs.forEach { line ->
                sb.appendLine("${line.label}: ${line.value}")
            }
            sb.appendLine()
        }

        if (data.results.isNotEmpty()) {
            data.results.take(6).forEach { line ->
                if (line.label.isNotBlank()) {
                    sb.appendLine("${line.label}: ${line.value}")
                } else {
                    sb.appendLine(line.value)
                }
            }
        }

        if (!data.note.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine(data.note)
        }

        sb.appendLine()
        sb.appendLine(APPROX_NOTE)
        sb.append(APP_FOOTER)
        return sb.toString()
    }

    fun buildBitmap(data: ReportData): Bitmap {
        val outerPad = 56
        val contentWidth = IMAGE_WIDTH - outerPad * 2
        val cardPad = 36
        val cardContentWidth = contentWidth - cardPad * 2

        val appPaint = textPaint(30f, Color.WHITE, bold = true)
        val titlePaint = textPaint(46f, COLOR_TEXT, bold = true)
        val lineLabelPaint = textPaint(32f, COLOR_MUTED, bold = false)
        val lineValuePaint = textPaint(34f, COLOR_TEXT, bold = true)
        val notePaint = textPaint(28f, COLOR_MUTED, bold = false)
        val footerPaint = textPaint(26f, COLOR_PRIMARY, bold = true)

        val titleLayout = staticLayout(data.title, titlePaint, contentWidth)
        val inputLayouts = data.inputs.map { line ->
            staticLayout("${line.label}: ${line.value}", lineLabelPaint, contentWidth)
        }
        val resultLayouts = data.results.take(6).map { line ->
            val text = if (line.label.isNotBlank()) "${line.label}: ${line.value}" else line.value
            staticLayout(text, lineValuePaint, cardContentWidth)
        }
        val extraNoteLayout = data.note?.takeIf { it.isNotBlank() }?.let {
            staticLayout(it, notePaint, contentWidth)
        }
        val approxLayout = staticLayout(APPROX_NOTE, notePaint, contentWidth)
        val footerLayout = staticLayout(APP_FOOTER, footerPaint, contentWidth)

        val headerHeight = 120
        var totalHeight = headerHeight + 44 + titleLayout.height + 24

        if (inputLayouts.isNotEmpty()) {
            totalHeight += inputLayouts.sumOf { it.height + 10 } + 18
        }

        val resultsCardHeight = if (resultLayouts.isNotEmpty()) {
            cardPad * 2 + resultLayouts.sumOf { it.height + 16 } - 16
        } else {
            0
        }
        if (resultsCardHeight > 0) {
            totalHeight += resultsCardHeight + 28
        }

        val sketchHeight = if (data.sketch != null) 380 else 0
        if (sketchHeight > 0) {
            totalHeight += sketchHeight + 28
        }

        if (extraNoteLayout != null) {
            totalHeight += extraNoteLayout.height + 20
        }

        totalHeight += approxLayout.height + 14 + footerLayout.height + 56

        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_BG)

        // Top green header band
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PRIMARY }
        canvas.drawRect(0f, 0f, IMAGE_WIDTH.toFloat(), headerHeight.toFloat(), headerPaint)
        val appLayout = staticLayout(APP_NAME, appPaint, contentWidth)
        drawLayout(canvas, appLayout, outerPad.toFloat(), (headerHeight - appLayout.height) / 2f)

        var y = headerHeight + 44f
        drawLayout(canvas, titleLayout, outerPad.toFloat(), y)
        y += titleLayout.height + 24f

        if (inputLayouts.isNotEmpty()) {
            inputLayouts.forEach { layout ->
                drawLayout(canvas, layout, outerPad.toFloat(), y)
                y += layout.height + 10f
            }
            y += 18f
        }

        if (resultsCardHeight > 0) {
            val cardRect = RectF(
                outerPad.toFloat(),
                y,
                (IMAGE_WIDTH - outerPad).toFloat(),
                y + resultsCardHeight
            )
            val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE }
            val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_OUTLINE
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(cardRect, 28f, 28f, cardFill)
            canvas.drawRoundRect(cardRect, 28f, 28f, cardStroke)

            var cy = y + cardPad
            resultLayouts.forEach { layout ->
                drawLayout(canvas, layout, (outerPad + cardPad).toFloat(), cy)
                cy += layout.height + 16f
            }
            y += resultsCardHeight + 28f
        }

        if (data.sketch != null) {
            val sketchRect = RectF(
                outerPad.toFloat(),
                y,
                (IMAGE_WIDTH - outerPad).toFloat(),
                y + sketchHeight
            )
            val sketchBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val sketchStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_OUTLINE
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(sketchRect, 28f, 28f, sketchBg)
            canvas.drawRoundRect(sketchRect, 28f, 28f, sketchStroke)
            drawSketch(canvas, data.sketch, sketchRect, labelSize = 26f)
            y += sketchHeight + 28f
        }

        if (extraNoteLayout != null) {
            drawLayout(canvas, extraNoteLayout, outerPad.toFloat(), y)
            y += extraNoteLayout.height + 20f
        }

        drawLayout(canvas, approxLayout, outerPad.toFloat(), y)
        y += approxLayout.height + 14f
        drawLayout(canvas, footerLayout, outerPad.toFloat(), y)

        return bitmap
    }

    fun buildPdfAndSaveToCache(context: Context, data: ReportData): Uri {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val margin = 44
        val contentWidth = A4_WIDTH - margin * 2

        val appPaint = textPaint(13f, COLOR_PRIMARY, bold = true)
        val titlePaint = textPaint(20f, COLOR_TEXT, bold = true)
        val sectionPaint = textPaint(12f, COLOR_MUTED, bold = false)
        val valuePaint = textPaint(13f, COLOR_TEXT, bold = true)
        val notePaint = textPaint(10.5f, COLOR_MUTED, bold = false)

        var y = margin.toFloat()

        val appLayout = staticLayout(APP_NAME, appPaint, contentWidth)
        drawLayout(canvas, appLayout, margin.toFloat(), y)
        y += appLayout.height + 8f

        val dividerPaint = Paint().apply {
            color = COLOR_PRIMARY
            strokeWidth = 1.5f
        }
        canvas.drawLine(margin.toFloat(), y, (A4_WIDTH - margin).toFloat(), y, dividerPaint)
        y += 16f

        val titleLayout = staticLayout(data.title, titlePaint, contentWidth)
        drawLayout(canvas, titleLayout, margin.toFloat(), y)
        y += titleLayout.height + 14f

        if (data.inputs.isNotEmpty()) {
            data.inputs.forEach { line ->
                val layout = staticLayout("${line.label}: ${line.value}", sectionPaint, contentWidth)
                drawLayout(canvas, layout, margin.toFloat(), y)
                y += layout.height + 4f
            }
            y += 12f
        }

        if (data.results.isNotEmpty()) {
            val resLayouts = data.results.take(8).map { line ->
                val text = if (line.label.isNotBlank()) "${line.label}: ${line.value}" else line.value
                staticLayout(text, valuePaint, contentWidth - 24)
            }
            val boxHeight = 24f + resLayouts.sumOf { it.height + 8 }
            val boxRect = RectF(
                margin.toFloat(),
                y,
                (A4_WIDTH - margin).toFloat(),
                y + boxHeight
            )
            val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG }
            val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_OUTLINE
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(boxRect, 8f, 8f, boxFill)
            canvas.drawRoundRect(boxRect, 8f, 8f, boxStroke)

            var ry = y + 12f
            resLayouts.forEach { layout ->
                drawLayout(canvas, layout, (margin + 12).toFloat(), ry)
                ry += layout.height + 8f
            }
            y += boxHeight + 18f
        }

        if (data.sketch != null && y + 200f < A4_HEIGHT - 80f) {
            val sketchRect = RectF(margin.toFloat(), y, (A4_WIDTH - margin).toFloat(), y + 180f)
            drawSketch(canvas, data.sketch, sketchRect, labelSize = 10f)
            y += 196f
        }

        if (!data.note.isNullOrBlank() && y + 40f < A4_HEIGHT - 60f) {
            val noteLayout = staticLayout(data.note, notePaint, contentWidth)
            drawLayout(canvas, noteLayout, margin.toFloat(), y)
        }

        val approxLayout = staticLayout(APPROX_NOTE, notePaint, contentWidth)
        val footerLayout = staticLayout(APP_FOOTER, appPaint, contentWidth)
        val footerY = (A4_HEIGHT - margin - footerLayout.height).toFloat()
        drawLayout(canvas, approxLayout, margin.toFloat(), footerY - approxLayout.height - 6f)
        drawLayout(canvas, footerLayout, margin.toFloat(), footerY)

        document.finishPage(page)

        val file = reportFile(context, "jomi_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun saveBitmapToCache(context: Context, bitmap: Bitmap): Uri {
        val file = reportFile(context, "jomi_report_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareText(context: Context, text: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun reportFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        return File(dir, name)
    }

    private fun textPaint(sizePx: Float, color: Int, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun staticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSketch(canvas: Canvas, spec: SketchSpec, bounds: RectF, labelSize: Float) {
        val pad = min(bounds.width(), bounds.height()) * 0.16f
        val drawLeft = bounds.left + pad
        val drawTop = bounds.top + pad
        val drawW = (bounds.width() - pad * 2).coerceAtLeast(10f)
        val drawH = (bounds.height() - pad * 2).coerceAtLeast(10f)

        val vertices: List<Pair<Float, Float>>
        val edgeLabels: List<Pair<Pair<Int, Int>, String>>
        var diagonalPair: Pair<Pair<Int, Int>, String>? = null

        when (spec) {
            is SketchSpec.Triangle -> {
                val a = spec.a
                val b = spec.b
                val c = spec.c
                if (c <= 0.0) return
                val cx = ((a * a + c * c - b * b) / (2.0 * c)).toFloat()
                val cy = sqrt(max(0.0, a * a - cx * cx)).toFloat()
                vertices = listOf(0f to 0f, c.toFloat() to 0f, cx to cy)
                edgeLabels = listOf(
                    (0 to 1) to formatEdge(c, spec.unitLabel),
                    (1 to 2) to formatEdge(b, spec.unitLabel),
                    (2 to 0) to formatEdge(a, spec.unitLabel)
                )
            }
            is SketchSpec.Quadrilateral -> {
                val p = spec.p
                if (p <= 0.0) return
                val bx = ((spec.a * spec.a + p * p - spec.b * spec.b) / (2.0 * p)).toFloat()
                val by = sqrt(max(0.0, spec.a * spec.a - bx * bx)).toFloat()
                val dx = ((spec.d * spec.d + p * p - spec.c * spec.c) / (2.0 * p)).toFloat()
                val dy = (-sqrt(max(0.0, spec.d * spec.d - dx * dx))).toFloat()
                vertices = listOf(0f to 0f, bx to by, p.toFloat() to 0f, dx to dy)
                edgeLabels = listOf(
                    (0 to 1) to formatEdge(spec.a, spec.unitLabel),
                    (1 to 2) to formatEdge(spec.b, spec.unitLabel),
                    (2 to 3) to formatEdge(spec.c, spec.unitLabel),
                    (3 to 0) to formatEdge(spec.d, spec.unitLabel)
                )
                diagonalPair = (0 to 2) to formatEdge(p, spec.unitLabel)
            }
        }

        val minX = vertices.minOf { it.first }
        val maxX = vertices.maxOf { it.first }
        val minY = vertices.minOf { it.second }
        val maxY = vertices.maxOf { it.second }
        val spanX = (maxX - minX).coerceAtLeast(1e-3f)
        val spanY = (maxY - minY).coerceAtLeast(1e-3f)
        val scale = min(drawW / spanX, drawH / spanY)

        val mapped = vertices.map { (vx, vy) ->
            val sx = drawLeft + (drawW - spanX * scale) / 2f + (vx - minX) * scale
            val sy = drawTop + (drawH - spanY * scale) / 2f + (maxY - vy) * scale
            sx to sy
        }

        val path = Path().apply {
            moveTo(mapped[0].first, mapped[0].second)
            for (i in 1 until mapped.size) {
                lineTo(mapped[i].first, mapped[i].second)
            }
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY_SOFT
            alpha = 140
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY
            strokeWidth = max(2f, labelSize * 0.14f)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT
            textSize = labelSize
            textAlign = Paint.Align.CENTER
        }

        diagonalPair?.let { (indices, text) ->
            val p1 = mapped[indices.first]
            val p2 = mapped[indices.second]
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                strokeWidth = max(1.5f, labelSize * 0.1f)
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
            canvas.drawLine(p1.first, p1.second, p2.first, p2.second, dashPaint)
            canvas.drawText(text, (p1.first + p2.first) / 2f, (p1.second + p2.second) / 2f - 6f, labelPaint)
        }

        edgeLabels.forEach { (indices, text) ->
            val p1 = mapped[indices.first]
            val p2 = mapped[indices.second]
            canvas.drawText(text, (p1.first + p2.first) / 2f, (p1.second + p2.second) / 2f - 6f, labelPaint)
        }
    }

    private fun formatEdge(value: Double, unitLabel: String): String {
        val num = NumberFormat.formatResult(value, banglaDigits = true)
        return if (unitLabel.isNotBlank()) "$num $unitLabel" else num
    }
}
