package com.marting94.registrobebe

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream
import java.time.LocalDate

private const val LEFT = 38f
private const val RIGHT = 557f
private const val BOTTOM = 780f
private const val WIDTH = RIGHT - LEFT
private val ink = Color.rgb(24, 50, 45)
private val green = Color.rgb(32, 93, 81)
private val muted = Color.rgb(77, 100, 95)
private val line = Color.rgb(218, 229, 223)
private val pale = Color.rgb(243, 248, 245)

internal fun ConsultationReport.writePdf(out: OutputStream, photos: PhotoStore): Int {
    val document = PdfDocument()
    try {
        val writer = PediatricPdf(document, this)
        try {
            writer.summary()
            writer.growth()
            writer.sleep()
            writer.detail()
            writer.attachments(photos)
        } finally {
            writer.closePage()
        }
        document.writeTo(out)
        return document.pages.size
    } finally {
        document.close()
    }
}

// A4 in points. Each section reserves space for its heading and first item.
private class PediatricPdf(private val pdf: PdfDocument, private val report: ConsultationReport) {
    private var page: PdfDocument.Page? = null
    private val canvas: Canvas get() = checkNotNull(page).canvas
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val period = if (report.start == report.end) report.start.format(reportDate)
        else "${report.start.format(reportDate)} al ${report.end.format(reportDate)}"
    private var y = 0f
    private var number = 0

    private fun style(size: Float, color: Int, strong: Boolean = false) {
        paint.textSize = size
        paint.color = color
        paint.typeface = if (strong) bold else regular
    }

    private fun text(value: String, x: Float, baseline: Float, size: Float = 11f,
                     color: Int = ink, strong: Boolean = false, limit: Float = RIGHT - x,
                     right: Boolean = false) {
        style(size, color, strong)
        val length = paint.measureText(value)
        if (length > limit) paint.textSize = size * limit / length
        canvas.drawText(value, if (right) x - paint.measureText(value) else x, baseline, paint)
    }

    private fun box(x: Float, top: Float, w: Float, h: Float, color: Int, round: Float = 0f) {
        paint.color = color
        canvas.drawRoundRect(x, top, x + w, top + h, round, round, paint)
    }

    private fun newPage() {
        closePage()
        page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++number).create())
        box(LEFT, 29f, 24f, 24f, green, 12f)
        paint.color = Color.rgb(255, 217, 174)
        canvas.drawCircle(50f, 37.5f, 3f, paint)
        paint.color = Color.WHITE
        canvas.drawPath(Path().apply {
            moveTo(42f, 40f); quadTo(48f, 40f, 52f, 47f); quadTo(45f, 49f, 42f, 40f)
            moveTo(52f, 44f); quadTo(54f, 40f, 58f, 40f); quadTo(57f, 45f, 53f, 46f)
        }, paint)
        text("Registro Bebé", 70f, 45f, 12f, green, true)
        text("Generado el ${LocalDate.now().format(reportDate)}", RIGHT, 45f, 10f, muted,
            limit = 210f, right = true)
        box(LEFT, 65f, WIDTH, 1f, line)
        box(LEFT, 796f, WIDTH, 1f, line)
        text(period, LEFT, 815f, 9.5f, muted)
        text("Página $number", RIGHT, 815f, 9.5f, green, true, 100f, true)
        y = 80f
    }

    fun closePage() {
        page?.let { pdf.finishPage(it) }
        page = null
    }

    private fun heading(title: String) {
        text(title, LEFT, y + 14f, 16f, ink, true)
        y += 27f
    }

    private fun card(x: Float, w: Float, title: String, value: String, caption: String, background: Int) {
        box(x, y, w, 75f, background, 10f)
        text(title, x + 12f, y + 18f, 10.5f, muted, true, w - 24f)
        text(value, x + 12f, y + 43f, 20f, ink, true, w - 24f)
        text(caption, x + 12f, y + 62f, 10f, ink, limit = w - 24f)
    }

    fun summary() {
        newPage()
        text("Informe para pediatría", LEFT, y + 18f, 24f, ink, true)
        text(period, LEFT, y + 40f, 13f, green, true)
        y += 51f
        report.profileLine?.let {
            paragraph(it, LEFT, ink)
            y += 4f
        }
        if (report.recordCount == 0) {
            if (report.entries.isEmpty() && report.growth.isEmpty() && report.sleep == null) {
                paragraph("Fotos seleccionadas para la consulta · ${report.photos.size}", LEFT, ink)
            }
            return
        }
        if (y + 248f > BOTTOM) newPage()
        val count = report.recordCount
        val coverage = if (report.dayCount == 1L) "1 día con registros"
            else "${report.days.size} de ${report.dayCount} días con registros"
        box(LEFT, y, WIDTH, 32f, green, 8f)
        text("Tomas, extracciones y pañales · $count",
            LEFT + 12f, y + 20.5f, 11f, Color.WHITE, true, 222f)
        text(coverage, RIGHT - 12f, y + 20.5f, 11f, Color.WHITE, false, 250f, true)
        y += 41f
        val t = report.totals
        fun value(m: Metric) = m.format(t[m])
        card(LEFT, 167f, "Tomas", value(Metric.FEEDS),
            "Pecho ${value(Metric.BREAST)}   ·   Mamadera ${value(Metric.BOTTLES)}", Color.rgb(253, 238, 230))
        card(214f, 167f, "Leche tomada", value(Metric.DRUNK), "Solo mamaderas", Color.rgb(240, 237, 252))
        card(390f, 167f, "Intervalo medio", value(Metric.GAP), "Fin a inicio de otra toma", pale)
        y += 84f
        card(LEFT, 255f, "Extracciones", value(Metric.PUMPS),
            "Leche extraída   ${value(Metric.EXPRESSED)}", Color.rgb(225, 243, 235))
        card(302f, 255f, "Pañales", value(Metric.DIAPERS),
            "Con pis ${value(Metric.WET)}   ·   Con caca ${value(Metric.DIRTY)}", Color.rgb(255, 244, 218))
        y += 94f
        text("Un pañal con ambos contenidos cuenta una sola vez en el total y figura en los dos desgloses.",
            LEFT, y, 10f, muted)
        y += 22f
        dailyTable()
    }

    fun growth() {
        if (report.growth.isEmpty()) return
        val rowHeight = 35f
        fun header() {
            heading("Peso y crecimiento")
            text("Cada cambio compara con la medida anterior del mismo tipo dentro del período.", LEFT, y + 4f, 10f, muted)
            y += 17f
            box(LEFT, y, WIDTH, 24f, green, 5f)
            listOf("Fecha", "Peso", "Talla", "Perímetro cefálico").forEachIndexed { i, name ->
                text(name, LEFT + 9f + i * 126f, y + 16f, 10f, Color.WHITE, true)
            }
            y += 24f
        }
        if (y + 68f + rowHeight * minOf(report.growth.size, 2) > BOTTOM) newPage()
        header()
        report.growth.forEachIndexed { index, row ->
            if (y + rowHeight > BOTTOM) {
                newPage()
                header()
            }
            if (index % 2 == 0) box(LEFT, y, WIDTH, rowHeight, pale)
            val check = row.check
            text(check.date.format(reportDate), LEFT + 9f, y + 14f, 10f, green, true)
            fun cell(column: Int, metric: GrowthMetric, change: Int?) {
                val left = LEFT + 9f + column * 126f
                val amount = metric.value(check)
                val caption = when (metric) {
                    GrowthMetric.WEIGHT -> amount?.let { " · " + kilos(it) }
                    GrowthMetric.HEIGHT -> check.posture?.let { " · " + it.label.lowercase() }
                    GrowthMetric.HEAD -> null
                }
                val label = amount?.let { metric.format(it) + caption.orEmpty() } ?: "—"
                text(label, left, y + 14f, 10f, ink, limit = 118f)
                if (change != null) text(metric.variation(change), left, y + 27f, 9.5f, muted)
            }
            cell(1, GrowthMetric.WEIGHT, row.gramsChange)
            cell(2, GrowthMetric.HEIGHT, row.heightChange)
            cell(3, GrowthMetric.HEAD, row.headChange)
            y += rowHeight
        }
        y += 15f
    }

    private fun dailyTable() {
        val metrics = listOf(Metric.BREAST, Metric.BOTTLES, Metric.DRUNK, Metric.PUMPS,
            Metric.EXPRESSED, Metric.DIAPERS, Metric.WET, Metric.DIRTY)
        val columns = listOf(164f, 208f, 278f, 319f, 392f, 450f, 495f, 548f)
        val labels = listOf("Pecho", "Mam.", "ml tomados", "Extr.", "ml extraídos", "Pañales", "Con pis", "Con caca")
        fun header() {
            heading("Resumen diario")
            text("Se muestran los días con anotaciones. Un guion indica que no hay datos para ese indicador.",
                LEFT, y + 4f, 10f, muted)
            y += 16f
            box(LEFT, y, WIDTH, 24f, green, 5f)
            text("Fecha", LEFT + 8f, y + 16f, 10f, Color.WHITE, true)
            labels.forEachIndexed { i, label ->
                text(label, columns[i], y + 16f, 9.2f, Color.WHITE, true, 70f, true)
            }
            y += 24f
        }
        if (y + 95f > BOTTOM) newPage()
        header()
        val rowHeight = 20f
        report.days.forEachIndexed { row, day ->
            if (y + rowHeight > BOTTOM) {
                newPage()
                header()
            }
            if (row % 2 == 0) box(LEFT, y, WIDTH, rowHeight, pale)
            text(day.date.format(reportDate), LEFT + 8f, y + 14f, 10f, green, true)
            metrics.forEachIndexed { i, metric ->
                val width = columns[i] - (columns.getOrNull(i - 1) ?: 116f) - 6f
                text(day.totals[metric]?.toString() ?: "-", columns[i], y + 14f, 10f,
                    ink, false, width, true)
            }
            y += rowHeight
        }
        y += 15f
    }

    private fun paragraph(value: String, x: Float, color: Int, continuation: String? = null) {
        style(11f, color)
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, (RIGHT - x - 4).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
        for (i in 0 until layout.lineCount) {
            if (y + 16f > BOTTOM) {
                newPage()
                if (continuation != null) heading("$continuation (continuación)")
            }
            val part = value.substring(layout.getLineStart(i), layout.getLineEnd(i)).trimEnd()
            text(part, x, y + 11f, 11f, color)
            y += 16f
        }
    }

    fun sleep() {
        val stats = report.sleep ?: return
        if (y + 128f > BOTTOM) newPage()
        heading("Sueño")
        paragraph("Promedio por día con registro · ${elapsed(stats.average ?: 0)}     " +
            "Tramo más largo · ${elapsed(stats.longest)}", LEFT, ink)
        paragraph("Solo tramos finalizados. Las horas se reparten a medianoche. " +
            "Se cuentan los despertares entre tramos de la misma noche.", LEFT, muted)
        fun header() {
            box(LEFT, y, WIDTH, 23f, green, 5f)
            listOf("Fecha", "Total", "Siestas", "Noche", "Despertares").forEachIndexed { index, label ->
                text(label, LEFT + 8f + 103f * index, y + 15f, 10f, Color.WHITE, true)
            }
            y += 23f
        }
        header()
        stats.days.forEachIndexed { i, day ->
            if (y + 24f > BOTTOM) {
                newPage()
                heading("Sueño (continuación)")
                header()
            }
            if (i % 2 == 0) box(LEFT, y, WIDTH, 23f, pale)
            fun duration(ms: Long) = if (ms == 0L) "—" else elapsed(ms)
            listOf(day.date.format(reportDate), duration(day.total), duration(day.nap), duration(day.night),
                day.wakes.toString()).forEachIndexed { col, label ->
                text(label, LEFT + 8f + 103f * col, y + 15f, 10f, ink)
            }
            y += 23f
        }
        y += 15f
    }

    fun detail() {
        val (pediatric, records) = report.entries.partition { it.kind.isPediatric }
        val (vaccines, rest) = records.partition { it.kind == Kind.VACCINE }
        val (medication, others) = rest.partition { it.kind == Kind.MEDICINE }
        val (health, cares) = others.partition { it.kind == Kind.HEALTH }
        section(if (report.mode == ReportDetail.MARKED) "Para consultar" else "Detalle de cuidados", cares)
        section("Medicamentos y suplementos", medication)
        section("Vacunas aplicadas", vaccines)
        section(Kind.HEALTH.title, health)
        section("Preguntas y observaciones", pediatric)
    }

    private fun section(title: String, entries: List<ReportEntry>) {
        if (entries.isEmpty()) return
        val measurements = entries.filter { it.temperature != null }
        fun startSection() {
            heading(title)
            box(LEFT, y, WIDTH, 1f, line)
            y += 9f
        }
        val chartHeight = if (measurements.size >= 2) 114f else 0f
        if (y + 100f + chartHeight > BOTTOM) newPage()
        startSection()
        if (chartHeight > 0) {
            temperaturePlot(measurements)
            y += chartHeight
        }
        entries.forEach { entry ->
            if (y + (if (entry.note.isBlank()) 48 else 64) > BOTTOM) {
                newPage()
                startSection()
            }
            val label = "${entry.date.format(reportDate)}   ·   ${entry.time}"
            val title = if (entry.kind == Kind.HEALTH) "Control" else entry.kind.title
            text(title, LEFT, y + 11f, 12f, green, true, 106f)
            text(label, 145f, y + 11f, 10.5f, muted, limit = 299f)
            if (!entry.kind.isPediatric && entry.marked && report.mode == ReportDetail.ALL) {
                text("Para consultar", RIGHT, y + 11f, 10f, green, true, 95f, true)
            }
            y += 18f
            val context = "${entry.kind.title} · ${entry.date.format(reportDate)}"
            paragraph(entry.description, LEFT, ink, context)
            if (entry.note.isNotBlank()) paragraph(entry.note, LEFT, muted, context)
            entry.answer?.let { paragraph(it, LEFT, green, context) }
            y += 6f
            box(LEFT, y, WIDTH, 1f, line)
            y += 8f
        }
    }

    private fun temperaturePlot(entries: List<ReportEntry>) {
        val scale = TemperatureScale(entries.map { checkNotNull(it.temperature) })
        val left = LEFT + 56f
        val top = y + 10f
        val width = RIGHT - left - 8f
        val height = 67f
        for (i in 0..2) box(left, top + i * height / 2, width, 0.65f, line)
        fun tick(value: Int, offset: Float) = text("${temperatureText(value)} °C", LEFT, top + offset + 3, 10f, green)
        if (scale.min == scale.max) tick(scale.min, height / 2)
        else {
            tick(scale.max, 0f)
            tick(scale.min, height)
        }
        fun px(i: Int) = left + scale.x(i) * width
        fun py(i: Int) = top + scale.y(i) * height
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = green
            strokeWidth = 1.5f
        }
        entries.indices.forEach { i ->
            if (i > 0) canvas.drawLine(px(i - 1), py(i - 1), px(i), py(i), stroke)
            canvas.drawCircle(px(i), py(i), 2.7f, stroke)
        }
        fun stamp(entry: ReportEntry) = "${entry.date.format(reportDate)} · ${entry.time}"
        text(stamp(entries.first()), left, top + height + 17, 10f, muted)
        if (scale.duration > 0) text(stamp(entries.last()), RIGHT, top + height + 17, 10f, muted,
            right = true, limit = width / 2)
    }

    fun attachments(store: PhotoStore) {
        report.photos.forEachIndexed { index, photo ->
            if (index % 2 == 0) {
                newPage()
                heading("Fotos seleccionadas")
            }
            text(photo.caption, LEFT, y + 14f, 11.5f, green, true)
            y += 24f
            val height = if (index == report.photos.lastIndex && index % 2 == 0) 613f else 285f
            box(LEFT, y, WIDTH, height, pale, 8f)
            val image = store.read(photo.id, 1024)
            try {
                drawImage(image, height)
            } finally {
                image.recycle()
            }
            y += height + 18f
        }
    }

    private fun drawImage(bitmap: Bitmap, height: Float) {
        val scale = minOf((WIDTH - 12) / bitmap.width, (height - 12) / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val left = LEFT + (WIDTH - w) / 2
        val top = y + (height - h) / 2
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
