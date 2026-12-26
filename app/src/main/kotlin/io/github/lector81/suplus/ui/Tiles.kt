package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.Settings
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Event
import io.github.lector81.suplus.core.Gate
import io.github.lector81.suplus.core.HvacMode
import io.github.lector81.suplus.core.Kind
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.Section
import io.github.lector81.suplus.core.fmt
import io.github.lector81.suplus.core.sectionOf
import io.github.lector81.suplus.core.stepSetpoint
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private const val GAP = 16
private val SMALL = setOf(Section.SENSOR, Section.SWITCH, Section.POWER, Section.VALVE)

/** Sekcje z kafelkami. Uklad jak w SupLans: bramy i termostaty po pol szerokosci, rolety pol, czujniki i swiatla po cwierc. */
@Composable
fun Sections(list: List<ChannelView>, home: Boolean, width: Int, settings: Settings, now: LocalDateTime, actions: Actions, ask: (Question) -> Unit) {
    val groups = list.groupBy { sectionOf(it, home) }
    fun n(s: Section) = groups[s]?.size ?: 0
    val wide = width >= 900
    val small = Section.entries.count { it in SMALL && n(it) > 0 }       // zwarte listy: czujniki, swiatla, wlaczniki, zawory
    val shares = Section.entries.filter { n(it) > 0 }.map { s ->
        s to when {
            !home -> 1f
            s == Section.GATE || s == Section.HVAC ->
                if (wide && n(Section.GATE) in 1..2 && n(Section.HVAC) in 1..2) 0.5f else 1f
            s == Section.SHUTTER -> if (wide && small > 0) 0.5f else 1f
            s in SMALL && wide && small > 1 && n(Section.SHUTTER) > 0 -> 0.25f
            s in SMALL && small > 1 || wide && n(Section.SHUTTER) > 0 -> 0.5f
            else -> 1f
        }
    }
    val rows = ArrayList<List<Pair<Section, Float>>>()
    var row = ArrayList<Pair<Section, Float>>()
    fun flush() {
        val sum = row.sumOf { it.second.toDouble() }.toFloat()
        rows += row.map { it.first to it.second / sum }                  // niepelny wiersz wypelnia cala szerokosc
        row = ArrayList()
    }
    for (p in shares) {
        if (row.sumOf { it.second.toDouble() } + p.second > 1.001) flush()
        row += p
    }
    if (row.isNotEmpty()) flush()

    Column(verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
        for (r in rows) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
            for ((s, share) in r) {
                val w = (width * share).toInt() - (if (share < 1f) GAP else 0) - 40
                Box(Modifier.weight(share).fillMaxHeight()) { SectionCard(s, groups.getValue(s), w, settings, now, actions, ask) }
            }
        }
    }
}

@Composable
private fun SectionCard(s: Section, list: List<ChannelView>, inner: Int, settings: Settings, now: LocalDateTime, actions: Actions, ask: (Question) -> Unit) {
    Column(Modifier.fillMaxWidth().fillMaxHeight().background(C.Card, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(s.title, T.s16.copy(letterSpacing = T.s16.fontSize / 16), C.Mut, Modifier.weight(1f), lines = 1)
            if (s == Section.SHUTTER && list.size > 1) Btn({
                ask(Question("Rolety", "Zamknąć wszystkie rolety w tej sekcji (${list.size})?", "Zamknij") { list.forEach { actions.send(Op.B, it.id) } })
            }, Modifier.size(190.dp, 36.dp), "Zamknij wszystkie", style = T.s16)
        }
        val window = s == Section.SHUTTER && settings.shutterWindow
        val columns = if (window) (inner / 230).coerceIn(1, 5) else if (s == Section.SHUTTER) (if (inner >= 1000) 2 else 1) else if (inner >= 1000) 3 else if (inner >= 480) 2 else 1
        val gap = if (s == Section.SENSOR) 0 else if (s in SMALL || s == Section.SHUTTER && !window) 10 else 12
        Column(verticalArrangement = Arrangement.spacedBy(gap.dp)) {
            for (chunk in list.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (v in chunk) key(v.id) {
                    Box(Modifier.weight(1f)) {
                        when (s) {
                            Section.GATE -> GateTile(v, settings.gateConfirm, actions, ask)
                            Section.HVAC -> HvacTile(v, actions)
                            Section.SHUTTER -> if (window) ShutterTile(v, actions) else ShutterRow(v, actions)
                            Section.SWITCH, Section.POWER, Section.VALVE -> SwitchRow(v, actions)
                            Section.TEMP -> TempTile(v, now)
                            Section.SENSOR -> SensorRow(v, now)
                        }
                    }
                }
                repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun TileBox(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().background(C.Tile, RoundedCornerShape(16.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }

private fun stateOf(v: ChannelView) = if (!v.online) "offline" else v.state

@Composable
private fun GateTile(v: ChannelView, confirm: Boolean, actions: Actions, ask: (Question) -> Unit) = TileBox {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(v.name, T.s20, modifier = Modifier.weight(1f), lines = 2)
        if (v.battery != null) Box(Modifier.padding(top = 7.dp)) { BatteryIcon(v.battery) }
        val short = if (v.gate == Gate.PARTIAL) (if (v.func == 90) "uchylone" else "uchylona") else stateOf(v).lowercase()
        Chip(short, colorOf(v.tone))
    }
    if (v.kind == Kind.GATE && v.gate == Gate.UNKNOWN) Txt("bez czujnika położenia", T.s16, C.Mut)
    val op = when {
        v.kind == Kind.LOCK || v.gate == Gate.CLOSED -> Op.A
        v.gate == Gate.OPEN -> Op.B
        else -> Op.HOLD                                      // stan nieznany albo brama w polowie: impuls
    }
    fun impulse() {
        if (confirm) ask(Question("Impuls", "Wysłać impuls do: ${v.name}?") { actions.send(Op.HOLD, v.id) }) else actions.send(Op.HOLD, v.id)
    }
    Btn(
        onClick = {
            when {
                op == Op.HOLD -> impulse()
                op == Op.A && confirm -> ask(Question("Otwarcie", "Otworzyć: ${v.name}?", "Otwórz") { actions.send(Op.A, v.id) })
                else -> actions.send(op, v.id)
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
        text = if (op == Op.A) "Otwórz" else if (op == Op.B) "Zamknij" else "Impuls",
        enabled = v.online,
        onLongClick = if (v.kind == Kind.GATE) ({ impulse() }) else null,
    )
}

@Composable
private fun HvacTile(v: ChannelView, actions: Actions) = TileBox {
    // zmiany z przyciskow zbieramy przez chwile i wysylamy raz; na ekranie widac je od razu
    var wanted by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(wanted) {
        val w = wanted ?: return@LaunchedEffect
        delay(700)
        actions.send(Op.TEMP, v.id, w)
        delay(8000)                                          // serwer nie potwierdzil: pokaz prawdziwa wartosc
        wanted = null
    }
    LaunchedEffect(v.set.lo) { if (wanted == v.set.lo) wanted = null }
    val active = v.online && v.mode != HvacMode.OFF && v.set.ok
    val shown = wanted ?: v.set.lo
    fun step(d: Int) { wanted = stepSetpoint(v.func, wanted ?: v.set.lo, d) }  // biezacy stan: szybkie dotkniecia sie sumuja

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(v.name, T.s20, modifier = Modifier.weight(1f), lines = 1)
        BatteryIcon(v.battery)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { WorkChip(v.work) }
        val mode = if (!v.online) "" else when (v.mode) {
            HvacMode.OFF -> "Włącz"
            HvacMode.PROGRAM -> "Program"
            HvacMode.MANUAL -> "Ręcznie"
        }
        if (v.online) Btn(
            { actions.send(Op.HOLD, v.id) }, Modifier.height(32.dp), mode, label = if (v.mode == HvacMode.OFF) "włącz termostat" else "wyłącz termostat",
            style = T.s16, bg = C.Tile, fg = C.Mut, pad = PaddingValues(0.dp),
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Btn({ step(-5) }, Modifier.size(52.dp), "−", label = "chłodniej", style = T.s36, shape = CircleShape, enabled = active, pad = PaddingValues(0.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(if (active) fmt("%.1f°", shown / 10.0) else "--", T.s36, workColor(v.work) ?: C.Fg, lines = 1)
            Txt(v.temp?.let { fmt("teraz %.1f°", it) } ?: "", T.s16, C.Mut, lines = 1)
        }
        Btn({ step(5) }, Modifier.size(52.dp), "+", label = "cieplej", style = T.s36, shape = CircleShape, enabled = active, pad = PaddingValues(0.dp))
    }
}

@Composable
private fun ShutterRow(v: ChannelView, actions: Actions) {
    val p = rememberPosition(v)
    val shown = p.shown
    Row(
        Modifier.fillMaxWidth().height(60.dp).background(C.Tile, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Txt(v.name, T.s20, if (v.online) C.Fg else C.Mut, Modifier.width(170.dp), lines = 1)
        BatteryIcon(v.battery)
        Bar(shown, Modifier.weight(1f), v.name, v.online, onMove = { p.drag = it }) {
            p.target = it
            actions.send(Op.SET, v.id, it)
        }
        Txt(if (!v.online) "offline" else shown?.let { "$it%" } ?: "--", T.s16, C.Mut, Modifier.width(if (v.online) 48.dp else 64.dp), lines = 1, align = TextAlign.End)
        ShutterButtons(v, actions)
    }
}

@Composable
private fun SwitchRow(v: ChannelView, actions: Actions) {
    // w zaworach SUPLA wartosc niezerowa oznacza zamkniety, dlatego stan bierzemy ze zdarzenia, a nie z samej wartosci
    val on = v.online && v.event == Event.ON
    val text = when {
        !v.online -> "offline"
        v.kind == Kind.VALVE -> v.state
        on && v.level != null && v.level!! > 0 -> "Wł. ${v.level}%"
        else -> if (on) "Wł." else "Wył."
    }
    val c = if (!v.online) C.Mut else if (on) C.Yellow else C.Fg
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)).background(if (on) C.Lit else C.Tile)
            .clickable(enabled = v.online, role = Role.Button) { actions.send(Op.HOLD, v.id) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Txt(v.name, T.s16, c, Modifier.weight(1f), lines = 1)
        BatteryIcon(v.battery)
        Txt(text, T.s16, c, lines = 1)
    }
}

fun measureText(v: ChannelView): String =
    listOfNotNull(v.temp?.let { fmt("%.1f °C", it) }, v.hum?.let { fmt("%.0f%%", it) }).joinToString(" · ")

@Composable
private fun SensorRow(v: ChannelView, now: LocalDateTime) {
    val measure = measureText(v)
    val old = v.old
    Column {
        Row(Modifier.fillMaxWidth().height(43.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt(v.name, T.s16, modifier = Modifier.weight(1f), lines = 1)
            BatteryIcon(v.battery)
            if (old != null) Column(horizontalAlignment = Alignment.End) {
                Txt(old.state, T.s16, C.Mut, lines = 1)
                Txt(seenText(old, now), T.s16.copy(fontSize = 13.sp, lineHeight = 15.sp), C.Mut, lines = 1)
            }
            else if (v.online && measure.isNotEmpty()) Txt(measure, T.s16, lines = 1)
            else Txt(v.state.ifEmpty { "--" }, T.s16, colorOf(v.tone), lines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
    }
}

@Composable
private fun TempTile(v: ChannelView, now: LocalDateTime) = TileBox {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(v.name, T.s20, modifier = Modifier.weight(1f), lines = 2)
        BatteryIcon(v.battery, percent = true)
        if (!v.online) Chip("offline", C.Mut)
    }
    val old = v.old
    val t = v.temp ?: old?.temp
    val h = v.hum ?: old?.hum
    Txt(if (t == null && h != null) fmt("%.0f%%", h) else t?.let { fmt("%.1f °C", it) } ?: "--", T.s36, if (old == null) C.Fg else C.Mut)
    val hum = if (h != null && t != null) fmt("wilgotność %.0f%%", h) else if (h != null) "wilgotność" else ""
    Txt(listOfNotNull(hum.ifEmpty { null }, old?.let { "odczyt ${seenText(it, now)}" }).joinToString(" · "), T.s16, C.Mut)
}
