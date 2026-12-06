package dev.weatherapp.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.weatherapp.R
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.ui.theme.Onest
import dev.weatherapp.ui.theme.wc
import java.time.format.DateTimeFormatter

private const val HOURS = 24
private val COLUMN = 48.dp

/**
 * «Графики» (settings → Главный экран): the next 24 hours as a temperature line with the
 * chance of precipitation as bars under it. Scrolls sideways like the list it replaces.
 */
@Composable
internal fun HourlyChartCard(f: Forecast) {
    val hours = f.hourly.take(HOURS)
    if (hours.isEmpty()) return
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hourFmt = DateTimeFormatter.ofPattern(if (is24) "HH" else "ha", locale())
    val temps = hours.map { temp(it.temperatureC) }
    val lo = hours.minOf { it.temperatureC }
    val hi = hours.maxOf { it.temperatureC }
    val maxP = hours.maxOf { it.precipitationProbabilityPct }
    val summary = stringResource(R.string.a11y_chart, temp(lo), temp(hi), maxP)
    val measurer = rememberTextMeasurer()
    val c = wc
    val labelStyle = TextStyle(fontFamily = Onest, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
    val smallStyle = TextStyle(fontFamily = Onest, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.accentInk)
    val timeStyle = TextStyle(fontFamily = Onest, fontSize = 12.sp, color = c.mute)
    // The first column is the current hour: labelled with the clock time at the place, like the list.
    val clockFmt = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm")
    val now by produceState(ZonedDateTime.now(f.zone).format(clockFmt), f.zone, is24) {
        while (true) {
            value = ZonedDateTime.now(f.zone).format(clockFmt)
            delay(15_000)
        }
    }
    val times = hours.mapIndexed { i, h -> if (i == 0) now else h.time.format(hourFmt) }

    Card(padding = PaddingValues(top = 16.dp, bottom = 12.dp), gap = 12.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionTitle(R.string.hourly_title)
            Text(stringResource(R.string.chart_hint), fontSize = 13.sp, color = wc.mute)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            Canvas(Modifier.width(COLUMN * hours.size).height(176.dp).clearAndSetSemantics { contentDescription = summary }) {
                val col = COLUMN.toPx()
                val topText = 18.dp.toPx()
                val lineTop = topText + 8.dp.toPx()
                val lineBottom = 86.dp.toPx()
                val barTop = 104.dp.toPx()
                val barBottom = 148.dp.toPx()
                // At least 6 degrees of height, centred: a nearly flat day draws a calm line in the middle.
                val span = (hi - lo).coerceAtLeast(6.0)
                val base = (hi + lo) / 2 - span / 2
                fun x(i: Int) = col * i + col / 2
                fun y(t: Double) = (lineBottom - (t - base) / span * (lineBottom - lineTop)).toFloat()

                // Precipitation bars on a faint track.
                hours.forEachIndexed { i, h ->
                    val w = 14.dp.toPx()
                    drawRoundRect(c.track, Offset(x(i) - w / 2, barTop), Size(w, barBottom - barTop), CornerRadius(w / 2))
                    val p = h.precipitationProbabilityPct
                    if (p >= 5) {
                        val hBar = ((barBottom - barTop) * p / 100f).coerceAtLeast(w)
                        drawRoundRect(c.accent, Offset(x(i) - w / 2, barBottom - hBar), Size(w, hBar), CornerRadius(w / 2))
                    }
                    if (p >= 20) {
                        val t = measurer.measure("$p%", smallStyle)
                        drawText(t, topLeft = Offset(x(i) - t.size.width / 2, barTop - t.size.height - 2.dp.toPx()))
                    }
                    val tt = measurer.measure(times[i], if (i == 0) timeStyle.copy(color = c.ink2, fontWeight = FontWeight.SemiBold) else timeStyle)
                    drawText(tt, topLeft = Offset(x(i) - tt.size.width / 2, barBottom + 8.dp.toPx()))
                }

                // Temperature: a smooth line through the hours, a dot and a label at each.
                val path = Path()
                hours.forEachIndexed { i, h ->
                    val px = x(i)
                    val py = y(h.temperatureC)
                    if (i == 0) path.moveTo(px, py) else {
                        val prevX = x(i - 1)
                        val prevY = y(hours[i - 1].temperatureC)
                        val mid = (prevX + px) / 2
                        path.cubicTo(mid, prevY, mid, py, px, py)
                    }
                }
                drawPath(path, c.warm, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                hours.forEachIndexed { i, h ->
                    val p = Offset(x(i), y(h.temperatureC))
                    drawCircle(c.card, 5.dp.toPx(), p)
                    drawCircle(c.warm, 3.5.dp.toPx(), p)
                    val t = measurer.measure(temps[i], labelStyle)
                    drawText(t, topLeft = Offset(p.x - t.size.width / 2, p.y - t.size.height - 6.dp.toPx()))
                }
            }
        }
    }
}
