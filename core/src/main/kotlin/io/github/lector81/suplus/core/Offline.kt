package io.github.lector81.suplus.core

import java.time.LocalDateTime

/** Kanal offline: od kiedy (ms) panel go takim widzi i czy ukryto go przyciskiem. */
data class Away(val since: Long, val put: Boolean = false)

/** Pamieta, od kiedy kanaly sa offline. Serwer tego nie podaje, wiec czas liczy sie od chwili, gdy zauwazyl to panel. */
class Offline(start: Map<Int, Away> = emptyMap()) {
    var all: Map<Int, Away> = start
        private set

    /** Kanaly spoza listy zostaja bez zmian: po polaczeniu serwer przysyla ja w kawalkach. */
    fun feed(list: List<SuplaChannel>, now: Long) {
        val next = HashMap(all)
        for (c in list) {
            if (c.online) next.remove(c.id)
            else next[c.id] = next[c.id]?.let { if (it.since > now) it.copy(since = now) else it } ?: Away(now)
        }
        all = next
    }

    /** Ukrywa od razu, do powrotu polaczenia. */
    fun put(ids: Set<Int>) { all = all.mapValues { (id, a) -> if (id in ids) a.copy(put = true) else a } }

    /** Cofa ukrycie przyciskiem. */
    fun back() { all = all.mapValues { (_, a) -> a.copy(put = false) } }

    fun clear() { all = emptyMap() }

    fun save(): String = all.entries.joinToString(";") { (id, a) -> "$id,${a.since},${if (a.put) 1 else 0}" }

    companion object {
        fun load(text: String): Map<Int, Away> = text.split(';').mapNotNull { row ->
            val p = row.split(',')
            val id = p.getOrNull(0)?.toIntOrNull()
            val since = p.getOrNull(1)?.toLongOrNull()
            if (p.size != 3 || id == null || since == null) null else id to Away(since, p[2] == "1")
        }.toMap()
    }
}

/** Kanaly ukryte, bo sa offline od [hours] godzin (0 = od razu, -1 = nigdy) albo ukryto je przyciskiem. Pilnowane [keep] zostaja na ekranie. */
fun hiddenAway(away: Map<Int, Away>, hours: Int, keep: Set<Int>, now: Long): Set<Int> =
    away.filter { (id, a) -> id !in keep && (a.put || hours >= 0 && now - a.since >= hours * 3600_000L) }.keys

/** Od kiedy: "14:32" albo "20.12". */
fun awayText(at: LocalDateTime, now: LocalDateTime): String =
    if (at.toLocalDate() == now.toLocalDate()) "%d:%02d".format(at.hour, at.minute) else "%d.%02d".format(at.dayOfMonth, at.monthValue)
