package nl.spoonpaco.ninegrid.ui.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Eén lijn: punten met tijd (millis) en waarde. */
data class Series(
    val key: String, val label: String, val color: Color, val points: List<Pair<Long, Double>>,
    /** Punten tot en met dit tijdstip komen uit de Sheet-historie en krijgen een lichtere tint. */
    val sheetUntil: Long? = null,
)

/** Onder- en bovengrens van een as die de waarden volgt (niet vanaf 0), met wat ruimte erboven en eronder. */
fun fitAxis(values: List<Double>): Pair<Double, Double> {
    if (values.isEmpty()) return 0.0 to 1.0
    val lo = values.min(); val hi = values.max()
    // Alles gelijk (of bijna): een band eromheen, zodat de lijn in het midden loopt.
    val spread = hi - lo
    val pad = if (spread < 1e-9) maxOf(kotlin.math.abs(hi) * 0.05, 1.0) else spread * 0.12
    var min = lo - pad; val max = hi + pad
    // Niet onder nul zakken als de waarden zelf niet negatief zijn.
    if (lo >= 0 && min < 0) min = 0.0
    return min to max
}

/**
 * Eenvoudige lijngrafiek, zelf getekend. Tik of veeg over de grafiek om de waarden van die dag te zien.
 * De verticale as volgt de laagste en hoogste waarde in beeld, zodat ook kleine veranderingen zichtbaar zijn.
 * Met [secondary] komt er een tweede lijn bij met een eigen as rechts (bijvoorbeeld het aantal kaarten).
 */
@Composable
fun HistoryChart(
    series: List<Series>,
    fromDay: Long,
    toDay: Long,
    /** Toon tijden in plaats van datums (bij een korte periode). */
    showTime: Boolean = false,
    /** Waarde in het kader bij een geselecteerde dag. */
    formatY: (Double) -> String,
    axisColor: Color,
    textColor: Color,
    /** Datum (en tijd) onder de grafiek en in het kader, volgens de instellingen. */
    formatX: ((Long, Boolean) -> String)? = null,
    /** Meer dan dit tussen twee punten (buiten de Sheet-historie) is een gat: stippellijn. 0 = nooit. */
    gapMs: Long = 0,
    modifier: Modifier = Modifier,
    /** Getal langs de as: waarde en de stap tussen twee hulplijnen (voor het aantal decimalen). Standaard [formatY]. */
    formatAxis: ((Double, Double) -> String)? = null,
    /** Tweede lijn met een eigen as rechts. */
    secondary: Series? = null,
    formatSecondary: (Double) -> String = { it.toInt().toString() },
    /** Alleen hele getallen langs de as (aantal kaarten). */
    wholeOnly: Boolean = false,
    /** Datums langs de tijdlijn (30 dec): kort, bijv. 29/12, 15:00 of 12/26. Null = alleen begin en eind via [formatX]. */
    axisDate: ((Long) -> String)? = null,
    /** Stipjes op de eerste lijn (30 dec): tijdstip en uitleg, bijv. "+38 kaarten · booster LCI". */
    markers: List<Pair<Long, String>> = emptyList(),
    /** Meetlat (30 dec): het verschil tussen twee momenten als tekst; null = geen meetlat. */
    formatDiff: ((Double, Double) -> String)? = null,
) {
    var selected by remember(series, fromDay, secondary) { mutableStateOf<Long?>(null) }
    // Meetlat: slepen over de grafiek meet van het beginpunt naar waar je vinger is.
    var measureFrom by remember(series, fromDay, secondary) { mutableStateOf<Long?>(null) }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val dateFmt = remember(showTime) {
        if (showTime) DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT) else DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
    }
    fun label(ms: Long) = formatX?.invoke(ms, showTime) ?: java.time.Instant.ofEpochMilli(ms).atZone(zone).format(dateFmt)
    val allPoints = series.flatMap { it.points }
    // Ronde stappen langs de as (1, 2, 5, 10 …), die vanzelf meeschalen.
    val axis = nl.spoonpaco.ninegrid.domain.ChartAxis.fit(allPoints.map { it.second }, 4, wholeOnly)
    val minY = axis.min; val maxY = axis.max
    val rangeY = (maxY - minY).let { if (it <= 0) 1.0 else it }
    val second = secondary?.takeIf { it.points.isNotEmpty() }
    val axis2 = nl.spoonpaco.ninegrid.domain.ChartAxis.aligned(second?.points.orEmpty().map { it.second }, axis.intervals, wholeOnly = true)
    val minY2 = axis2.min; val maxY2 = axis2.max
    val rangeY2 = (maxY2 - minY2).let { if (it <= 0) 1.0 else it }
    val span = (toDay - fromDay).coerceAtLeast(1)
    val pickPoints = allPoints + second?.points.orEmpty()
    val rightPadDp = if (second != null) 38 else 8

    Canvas(
        modifier.fillMaxWidth().height(200.dp)
            .pointerInput(series, fromDay, toDay, secondary) {
                fun pick(x: Float) {
                    val left = 52.dp.toPx(); val w = size.width - left - rightPadDp.dp.toPx()
                    val day = fromDay + (((x - left) / w).coerceIn(0f, 1f).toDouble() * span).toLong()
                    // De dichtstbijzijnde dag waarop er een meting is.
                    selected = pickPoints.map { it.first }.distinct().minByOrNull { kotlin.math.abs(it - day) }
                }
                detectTapGestures { measureFrom = null; pick(it.x) }
            }
            .pointerInput(series, fromDay, toDay, secondary) {
                fun nearest(px: Float): Long? {
                    val left = 52.dp.toPx(); val w = size.width - left - rightPadDp.dp.toPx()
                    val day = fromDay + (((px - left) / w).coerceIn(0f, 1f).toDouble() * span).toLong()
                    return pickPoints.map { it.first }.distinct().minByOrNull { kotlin.math.abs(it - day) }
                }
                detectDragGestures(
                    onDragStart = { o -> measureFrom = if (formatDiff != null) nearest(o.x) else null; selected = nearest(o.x) },
                    onDragEnd = { },
                    onDragCancel = { measureFrom = null },
                ) { change, _ -> selected = nearest(change.position.x) }
            },
    ) {
        val left = 52.dp.toPx(); val right = size.width - rightPadDp.dp.toPx()
        val top = 8.dp.toPx(); val bottom = size.height - 22.dp.toPx()
        val w = right - left; val h = bottom - top
        fun x(day: Long) = left + w * ((day - fromDay).toDouble() / span).toFloat()
        fun y(v: Double) = bottom - h * ((v - minY) / rangeY).toFloat()
        fun y2(v: Double) = bottom - h * ((v - minY2) / rangeY2).toFloat()
        val paint = android.graphics.Paint().apply { color = textColor.toArgb(); textSize = 10.sp.toPx(); isAntiAlias = true }
        // Met twee assen krijgen de getallen de kleur van hun eigen lijn, zodat duidelijk is wat bij wat hoort.
        val leftColor = if (second != null && series.size == 1) series[0].color.toArgb() else textColor.toArgb()

        // Hulplijnen met waarden. De nullijn alleen als nul in beeld is (bijvoorbeeld bij prijsbeweging).
        if (minY < 0 && maxY > 0) drawLine(axisColor.copy(alpha = 0.6f), Offset(left, y(0.0)), Offset(right, y(0.0)), strokeWidth = 1.5f)
        axis.ticks.forEachIndexed { i, v ->
            val yy = y(v)
            drawLine(axisColor.copy(alpha = 0.25f), Offset(left, yy), Offset(right, yy), strokeWidth = 1f)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            paint.color = leftColor
            drawContext.canvas.nativeCanvas.drawText(formatAxis?.invoke(v, axis.step) ?: formatY(v), left - 4.dp.toPx(), yy + 3.dp.toPx(), paint)
            if (second != null) {
                paint.textAlign = android.graphics.Paint.Align.LEFT
                paint.color = second.color.toArgb()
                drawContext.canvas.nativeCanvas.drawText(formatSecondary(minY2 + axis2.step * i), right + 4.dp.toPx(), yy + 3.dp.toPx(), paint)
            }
        }
        paint.color = textColor.toArgb()
        if (axisDate != null) {
            // Datums langs de tijdlijn: vier gelijk verdeeld, met een streepje.
            val n = 3
            for (i in 0..n) {
                val t = fromDay + span * i / n
                val xx = x(t)
                drawLine(axisColor.copy(alpha = 0.35f), Offset(xx, bottom), Offset(xx, bottom + 3.dp.toPx()), strokeWidth = 1f)
                paint.textAlign = when (i) { 0 -> android.graphics.Paint.Align.LEFT; n -> android.graphics.Paint.Align.RIGHT; else -> android.graphics.Paint.Align.CENTER }
                drawContext.canvas.nativeCanvas.drawText(axisDate(t), xx, size.height - 4.dp.toPx(), paint)
            }
        } else {
            // Begin- en einddatum.
            paint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText(label(fromDay), left, size.height - 4.dp.toPx(), paint)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(label(toDay), right, size.height - 4.dp.toPx(), paint)
        }

        // De tweede lijn eerst (dunner), zodat de hoofdlijn erbovenop ligt.
        second?.let { s ->
            val pts = s.points.sortedBy { it.first }
            if (pts.size == 1) drawCircle(s.color, 3.dp.toPx(), Offset(x(pts[0].first), y2(pts[0].second)))
            else {
                val path = Path()
                pts.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y2(v)) else path.lineTo(x(d), y2(v)) }
                drawPath(path, s.color, style = Stroke(width = 1.8f.dp.toPx()))
            }
        }

        series.forEach { s ->
            val pts = s.points.sortedBy { it.first }
            if (pts.size == 1) {
                drawCircle(s.color, 4.dp.toPx(), Offset(x(pts[0].first), y(pts[0].second)))
            } else if (pts.size > 1) {
                // Per stuk tekenen: Sheet-historie lichter, gaten als stippellijn, de rest doorgetrokken.
                val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                var path = Path(); var kind = -1
                fun flush() {
                    if (kind < 0) return
                    drawPath(path, if (kind == 1) s.color.copy(alpha = 0.4f) else s.color,
                        style = Stroke(width = 2.5f.dp.toPx(), pathEffect = if (kind == 2) dash else null))
                }
                for (i in 1 until pts.size) {
                    val (d0, v0) = pts[i - 1]; val (d1, v1) = pts[i]
                    val k = when {
                        s.sheetUntil != null && d1 <= s.sheetUntil -> 1
                        gapMs > 0 && d1 - d0 > gapMs -> 2
                        else -> 0
                    }
                    if (k != kind) { flush(); path = Path(); path.moveTo(x(d0), y(v0)); kind = k }
                    path.lineTo(x(d1), y(v1))
                }
                flush()
            }
        }

        // Stipjes bij grote toevoegingen op de eerste lijn.
        series.firstOrNull()?.let { s ->
            val pts = s.points.sortedBy { it.first }
            markers.forEach { (t, _) ->
                if (t < fromDay || t > toDay) return@forEach
                val v = pts.minByOrNull { kotlin.math.abs(it.first - t) }?.second ?: return@forEach
                drawCircle(Color.White, 4.5f.dp.toPx(), Offset(x(t), y(v)))
                drawCircle(s.color, 3f.dp.toPx(), Offset(x(t), y(v)))
            }
        }

        // Meetlat: van het beginpunt tot de vinger, met het verschil.
        val mFrom = measureFrom; val mTo = selected
        if (formatDiff != null && mFrom != null && mTo != null && mFrom != mTo) {
            val s = series.firstOrNull()
            val a = s?.points?.firstOrNull { it.first == mFrom }?.second
            val b = s?.points?.firstOrNull { it.first == mTo }?.second
            if (s != null && a != null && b != null) {
                val (t0, t1) = if (mFrom < mTo) mFrom to mTo else mTo to mFrom
                val (v0, v1) = if (mFrom < mTo) a to b else b to a
                drawRect(axisColor.copy(alpha = 0.08f), Offset(x(t0), top), Size(x(t1) - x(t0), bottom - top))
                drawLine(axisColor.copy(alpha = 0.6f), Offset(x(t0), top), Offset(x(t0), bottom), strokeWidth = 1.5f)
                drawLine(axisColor.copy(alpha = 0.6f), Offset(x(t1), top), Offset(x(t1), bottom), strokeWidth = 1.5f)
                drawCircle(s.color, 3.5f.dp.toPx(), Offset(x(t0), y(v0)))
                drawCircle(s.color, 3.5f.dp.toPx(), Offset(x(t1), y(v1)))
                val text = label(t0) + " → " + label(t1) + ": " + formatDiff(v0, v1)
                val tp = android.graphics.Paint().apply { textSize = 11.sp.toPx(); isAntiAlias = true; color = android.graphics.Color.WHITE }
                val boxW = tp.measureText(text) + 16.dp.toPx(); val boxH = 14.sp.toPx() + 8.dp.toPx()
                val bx = ((x(t0) + x(t1)) / 2 - boxW / 2).coerceIn(0f, (size.width - boxW).coerceAtLeast(0f))
                drawRoundRect(Color.Black.copy(alpha = 0.78f), Offset(bx, top), Size(boxW, boxH), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                drawContext.canvas.nativeCanvas.drawText(text, bx + 8.dp.toPx(), top + boxH - 7.dp.toPx(), tp)
                return@Canvas
            }
        }

        // Geselecteerde dag: lijn en kader met de waarden.
        selected?.let { day ->
            val xx = x(day)
            drawLine(axisColor.copy(alpha = 0.6f), Offset(xx, top), Offset(xx, bottom), strokeWidth = 1.5f)
            val rows = listOf(label(day) to Color.Unspecified) +
                // Zelfde volgorde als de lijnen op die dag: hoogste bovenaan. Schuif je naar een andere dag, dan wisselt het mee.
                series.mapNotNull { s -> s.points.firstOrNull { it.first == day }?.let { it.second to ("${s.label}: ${formatY(it.second)}" to s.color) } }
                    .sortedByDescending { it.first }.map { it.second } +
                listOfNotNull(second?.let { s -> s.points.firstOrNull { it.first == day }?.let { "${s.label}: ${formatSecondary(it.second)}" to s.color } }) +
                // Een stipje op of vlak bij deze dag: de uitleg erbij.
                markers.filter { kotlin.math.abs(it.first - day) < 12L * 3600 * 1000 }.map { it.second to Color.Unspecified }
            val tp = android.graphics.Paint().apply { textSize = 11.sp.toPx(); isAntiAlias = true }
            val lineH = 14.sp.toPx()
            val boxW = rows.maxOf { tp.measureText(it.first) } + 16.dp.toPx()
            val boxH = rows.size * lineH + 8.dp.toPx()
            val bx = if (xx + boxW + 8.dp.toPx() < right) xx + 6.dp.toPx() else (xx - boxW - 6.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(Color.Black.copy(alpha = 0.78f), Offset(bx, top), Size(boxW, boxH), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
            rows.forEachIndexed { i, (t, c) ->
                tp.color = if (c == Color.Unspecified) android.graphics.Color.WHITE else c.toArgb()
                drawContext.canvas.nativeCanvas.drawText(t, bx + 8.dp.toPx(), top + 4.dp.toPx() + lineH * (i + 1) - 3.dp.toPx(), tp)
            }
            series.forEach { s -> s.points.firstOrNull { it.first == day }?.let { drawCircle(s.color, 3.5f.dp.toPx(), Offset(xx, y(it.second))) } }
            second?.let { s -> s.points.firstOrNull { it.first == day }?.let { drawCircle(s.color, 3f.dp.toPx(), Offset(xx, y2(it.second))) } }
        }
    }
}
