package io.github.lector81.suplus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.core.Battery
import io.github.lector81.suplus.core.HvacWork
import io.github.lector81.suplus.core.Old
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

fun seenText(old: Old, now: LocalDateTime): String =
    io.github.lector81.suplus.core.seenText(LocalDateTime.ofInstant(Instant.ofEpochMilli(old.at), ZoneId.systemDefault()), now)

/** Bateria czujnika. Nic nie rysuje, gdy SUPLA nie podaje jej poziomu. */
@Composable
fun BatteryIcon(b: Battery?, percent: Boolean = false) {
    if (b == null) return
    val level = b.level
    val low = b.low || level != null && level <= 20
    val color = if (low) C.Red else if (level != null && level <= 40) C.Orange else C.Mut
    Row(
        Modifier.semantics { contentDescription = if (level != null) "bateria $level%" else "słaba bateria" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(28.dp, 14.dp)) {
            val u = 1.dp.toPx()
            drawRoundRect(color, Offset(u, u), Size(23 * u, 12 * u), CornerRadius(3 * u), style = Stroke(1.6f * u))
            drawRoundRect(color, Offset(25 * u, 4.5f * u), Size(2.5f * u, 5 * u), CornerRadius(u))
            val fill = 18 * u * (if (low && level == null) 0.12f else (level ?: 0) / 100f)
            drawRoundRect(color, Offset(3.5f * u, 3.5f * u), Size(fill.coerceAtLeast(2 * u), 7 * u), CornerRadius(1.2f * u))
        }
        if (percent && level != null) Txt("$level%", T.s16, color, lines = 1)
    }
}

/** Kolor pracy termostatu; null = teraz nie grzeje i nie chlodzi. */
fun workColor(w: HvacWork): Color? = when (w) {
    HvacWork.HEATING -> C.Heat
    HvacWork.COOLING -> C.Blue
    else -> null
}

@Composable
fun WorkChip(w: HvacWork) {
    val color = workColor(w) ?: C.Mut
    Row(
        Modifier.background(workColor(w)?.copy(alpha = 0.16f) ?: C.Line, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (w != HvacWork.OFFLINE) Canvas(Modifier.size(18.dp)) {
            when (w) {
                HvacWork.HEATING -> flame(color)
                HvacWork.COOLING -> snow(color)
                HvacWork.WAITING -> for (x in listOf(5f, 11f)) drawRoundRect(color, Offset(x.dp.toPx(), 3.dp.toPx()), Size(3.dp.toPx(), 12.dp.toPx()), CornerRadius(1.dp.toPx()))
                else -> drawCircle(color, 6.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
        }
        val text = when (w) {
            HvacWork.HEATING -> "Grzeje"
            HvacWork.COOLING -> "Chłodzi"
            HvacWork.WAITING -> "Czeka"
            HvacWork.OFF -> "Wyłączony"
            HvacWork.OFFLINE -> "offline"
        }
        Txt(text, T.s16, color, lines = 1)
    }
}

private fun DrawScope.flame(color: Color) {
    val k = size.width / 24
    fun Path.to(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = cubicTo(a * k, b * k, c * k, d * k, e * k, f * k)
    drawPath(Path().apply {
        moveTo(12.5f * k, 1 * k)
        to(13.5f, 6f, 19.5f, 8.5f, 19.5f, 15f)
        to(19.5f, 19.5f, 16f, 23f, 12f, 23f)
        to(8f, 23f, 4.5f, 19.5f, 4.5f, 15f)
        to(4.5f, 11.5f, 6.3f, 9.5f, 7.6f, 7.2f)
        to(8.2f, 9.2f, 9f, 10.2f, 10.2f, 10.8f)
        to(9.8f, 7.2f, 10.6f, 3.6f, 12.5f, 1f)
        close()
    }, color)
}

private fun DrawScope.snow(color: Color) {
    val r = size.width / 2 - 1.dp.toPx()
    val w = 1.8.dp.toPx()
    for (i in 0 until 6) {
        val a = Math.PI / 3 * i + Math.PI / 6
        fun at(dist: Float, turn: Double = 0.0) = center + Offset((dist * cos(a + turn)).toFloat(), (dist * sin(a + turn)).toFloat())
        drawLine(color, center, at(r), w, StrokeCap.Round)
        for (t in listOf(-0.38, 0.38)) drawLine(color, at(r * 0.55f), at(r * 0.88f, t), w * 0.8f, StrokeCap.Round)
    }
}
