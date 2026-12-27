package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Part
import io.github.lector81.suplus.core.PartRole
import io.github.lector81.suplus.core.fmt

/** Szary = spokoj, kolor = pracuje, jest otwarte albo alarmuje. */
private fun partColor(p: Part): Color = when {
    !p.online -> C.Mut
    p.role == PartRole.MAIN || p.role == PartRole.AUX -> C.Blue
    !p.active -> C.Mut
    p.role == PartRole.PUMP -> C.Green
    p.role == PartRole.SOURCE -> C.Heat
    p.flood -> C.Red
    else -> C.Orange
}

/** Ikona przypisanego kanalu. Zostaje takze w spoczynku, a bez lacznosci ma wykrzyknik. */
@Composable
internal fun PartIcon(p: Part, size: Int = 20) {
    val color = partColor(p)
    Box(
        Modifier.size((size + 2).dp).semantics { contentDescription = "${p.name}: ${p.state.lowercase()}" }.drawWithContent {
            drawContent()
            if (!p.online) {
                val u = 1.dp.toPx()
                val x = this.size.width - 2 * u
                val h = this.size.height
                // obwodka w kolorze kafelka oddziela wykrzyknik od ikony
                drawLine(C.Tile, Offset(x, h - 13 * u), Offset(x, h - u), 7 * u, StrokeCap.Round)
                drawLine(C.Orange, Offset(x, h - 13 * u), Offset(x, h - 6 * u), 3 * u, StrokeCap.Round)
                drawCircle(C.Orange, 1.8f * u, Offset(x, h - 1.5f * u))
            }
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.of(p.func), null, Modifier.height(size.dp).widthIn(max = (size + 2).dp), tint = color) }
}

/** Dotkniecie nazwy tez otwiera szczegoly. Pilot trafia w same ikony. */
internal fun Modifier.opens(v: ChannelView, open: (Int) -> Unit): Modifier =
    if (v.parts.isEmpty()) this else pointerInput(v.id) { detectTapGestures { open(v.id) } }

/** Same ikony, np. przy rolecie albo zaworze. */
@Composable
internal fun PartIcons(v: ChannelView, open: (Int) -> Unit) {
    if (v.parts.isEmpty()) return
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.ring(shape).clip(shape).clickable(onClickLabel = "szczegóły: ${v.name}") { open(v.id) }.heightIn(min = 36.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { for (p in v.parts) PartIcon(p) }
}

/** Dolna linia termostatu: pompa, zrodlo ciepla, dodatkowy termometr i czujnik. Termometr glowny jest juz na kafelku. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PartLine(v: ChannelView, tight: Boolean, open: (Int) -> Unit) {
    val parts = v.parts.filter { it.role != PartRole.MAIN }
    if (parts.isEmpty()) return
    val shape = RoundedCornerShape(8.dp)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        FlowRow(
            Modifier.fillMaxWidth().ring(shape).clip(shape).clickable(onClickLabel = "szczegóły: ${v.name}") { open(v.id) }.padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(if (tight) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (p in parts) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PartIcon(p, 18)
                val temp = p.temp?.let { fmt("%.1f°", it) }
                val text = when {
                    tight -> temp
                    p.role == PartRole.SOURCE -> null
                    p.role == PartRole.AUX -> "${p.label} ${temp ?: "--"}"
                    p.role == PartRole.SENSOR && p.online -> "${p.label} ${p.state.lowercase()}"
                    else -> p.label
                }
                if (text != null) Txt(text, T.s16.copy(fontSize = 14.sp), if (p.active) partColor(p) else if (p.role == PartRole.AUX && p.online) C.Fg else C.Mut, lines = 1)
            }
        }
    }
}

/** Wszystko, co jest przypisane do kanalu: pelne nazwy, stany i baterie. */
@Composable
internal fun PartsBox(v: ChannelView, close: () -> Unit) = Shade(close) {
    Column(
        Modifier.width(640.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Txt(v.name, T.s24, lines = 2)
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for (p in v.parts) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PartIcon(p, 24)
                Column(Modifier.weight(1f)) {
                    Txt(p.name, T.s20, lines = 2)
                    Txt(describe(p), T.s16, C.Mut, lines = 1)
                }
                BatteryIcon(p.battery, percent = true)
                Txt(p.state.ifEmpty { "--" }, T.s20, if (p.active) partColor(p) else if (p.online && p.temp != null) C.Fg else C.Mut, lines = 1)
            }
        }
        Btn(close, Modifier.fillMaxWidth().height(60.dp), "Zamknij", style = T.s24)
    }
}

private fun describe(p: Part): String = when (p.role) {
    PartRole.MAIN -> "Termometr główny"
    PartRole.AUX -> "Termometr dodatkowy: ${p.label.lowercase()}"
    PartRole.PUMP -> "Pompa"
    PartRole.SOURCE -> "Źródło ciepła lub chłodu"
    PartRole.SENSOR -> if (p.flood) "Czujnik zalania" else if (p.func == 990) "Czujnik poziomu" else if (p.label == "Czujnik") "Czujnik" else "Czujnik otwarcia"
}
