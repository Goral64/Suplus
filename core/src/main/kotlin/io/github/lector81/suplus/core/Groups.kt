package io.github.lector81.suplus.core

/** Scena z SUPLA Cloud. until = czas zakonczenia w milisekundach (zegar tabletu), 0 = nie trwa. */
data class Scene(val id: Int, val name: String, val until: Long = 0)

/** Grupa kanalow z SUPLA Cloud. */
data class Group(val id: Int, val func: Int, val name: String, val members: Set<Int> = emptySet())

/** Grupa gotowa do pokazania. members = kanaly, ktore widzi panel. */
data class GroupView(val id: Int, val func: Int, val kind: Kind, val name: String, val members: List<ChannelView>, val state: String, val active: Boolean) {
    /** Bez widocznych kanalow nie znamy stanu, ale polecenie nadal ma sens. */
    val online: Boolean get() = members.isEmpty() || members.any { it.online }
    /** Ostrzezenie przed otwarciem zaworow z grupy. */
    val valve: ValveAlert get() = members.map { it.valve }.filter { it != ValveAlert.NONE }.minByOrNull { it.ordinal } ?: ValveAlert.NONE
}

fun groupView(g: Group, channels: Map<Int, ChannelView>): GroupView {
    val all = g.members.sorted().mapNotNull { channels[it] }
    val live = all.filter { it.online && it.event != Event.NONE }
    val kind = kindOf(g.func)
    val on = live.count { it.event == Event.ON || it.event == Event.PARTIAL }
    val some = if (live.size > 1) "$on z ${live.size}" else ""
    val text = when {
        all.isEmpty() -> ""
        all.none { it.online } -> "offline"
        live.isEmpty() -> ""
        kind == Kind.SHUTTER -> live.mapNotNull { it.level }.let { l ->
            if (l.isEmpty()) "" else if (l.min() == l.max()) (if (l[0] == 0) "Otwarte" else if (l[0] == 100) "Zamknięte" else "Zamknięte ${l[0]}%") else "Średnio ${l.average().toInt()}%"
        }
        kind == Kind.SWITCH || kind == Kind.HVAC -> if (on == 0) "Wyłączone" else "Włączone $some".trim()
        else -> if (on == 0) "Zamknięte" else "Otwarte $some".trim()
    }
    return GroupView(g.id, g.func, kind, g.name.ifBlank { "Grupa ${g.id}" }, all, text, on > 0 && kind != Kind.SHUTTER)
}

/** Akcja dla calej grupy; [flooded] = ktorys zawor zamknal sie po zalaniu albo zostal zamkniety recznie. */
fun decideGroup(func: Int, op: Op, flooded: Boolean = false, sure: Boolean = false): Decision {
    val no = Decision(0, "niedozwolone polecenie")
    return when (kindOf(func)) {
        Kind.GATE -> if (op == Op.HOLD) Decision(Action.OPEN_CLOSE) else no
        Kind.LOCK -> if (op == Op.HOLD || op == Op.A) Decision(Action.OPEN) else no
        Kind.SWITCH -> if (op == Op.A) Decision(Action.TURN_ON) else if (op == Op.B) Decision(Action.TURN_OFF) else no
        Kind.SHUTTER -> if (op == Op.A) Decision(Action.REVEAL) else if (op == Op.B) Decision(Action.SHUT) else if (op == Op.STOP) Decision(Action.STOP) else no
        Kind.VALVE -> when {
            op == Op.B -> Decision(Action.CLOSE)
            op != Op.A -> no
            flooded && !sure -> Decision(0, "zawór zamknięty przez zalanie albo ręcznie, nic nie wysłano")
            else -> Decision(Action.OPEN)
        }
        Kind.HVAC -> when (op) {
            Op.A -> Decision(Action.TURN_ON)
            Op.B -> Decision(Action.TURN_OFF)
            Op.PROGRAM -> Decision(Action.PROGRAM_MODE)
            Op.MANUAL -> Decision(Action.MANUAL_MODE)
            else -> no
        }
        Kind.READONLY -> no
    }
}
