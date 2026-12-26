package io.github.lector81.suplus.core

import java.time.LocalDate
import java.time.LocalDateTime

/** Zapamietany odczyt: 8 bajtow wartosci kanalu i chwila (ms), w ktorej byl jeszcze aktualny. */
data class Reading(val value: Long, val at: Long)

fun hasReading(c: SuplaChannel): Boolean = c.online && isReading(c.func) && stateText(c, false).first.isNotEmpty()

/** Pamieta ostatnie odczyty czujnikow, zeby pokazac je, gdy czujnik milczy. */
class Readings(start: Map<Int, Reading> = emptyMap()) {
    private val fresh = HashSet<Int>()
    var all: Map<Int, Reading> = start
        private set

    fun feed(list: List<SuplaChannel>, now: Long) {
        val next = HashMap(all)
        for (c in list) {
            if (!isReading(c.func)) continue
            if (hasReading(c)) {
                next[c.id] = Reading(c.value, now)
                fresh += c.id
            } else if (fresh.remove(c.id)) next[c.id]?.let { next[c.id] = it.copy(at = now) }   // do tej chwili odczyt byl aktualny
        }
        all = next
    }

    /** Biezace odczyty sa aktualne do tej chwili. */
    fun mark(now: Long) { all = all.mapValues { (id, r) -> if (id in fresh) r.copy(at = now) else r } }

    /** Polaczenie z serwerem padlo. */
    fun lost(now: Long) {
        mark(now)
        fresh.clear()
    }

    fun clear() {
        all = emptyMap()
        fresh.clear()
    }

    fun save(): String = all.entries.joinToString(";") { (id, r) -> "$id,${r.value},${r.at}" }

    companion object {
        fun load(text: String): Map<Int, Reading> = text.split(';').mapNotNull { row ->
            val p = row.split(',')
            val id = p.getOrNull(0)?.toIntOrNull()
            val value = p.getOrNull(1)?.toLongOrNull()
            val at = p.getOrNull(2)?.toLongOrNull()
            if (p.size != 3 || id == null || value == null || at == null) null else id to Reading(value, at)
        }.toMap()
    }
}

/** Kiedy byl ostatni odczyt: "o 14:32", "wczoraj 14:32" albo "24.12, 14:32". */
fun seenText(at: LocalDateTime, now: LocalDateTime): String {
    val hour = "%d:%02d".format(at.hour, at.minute)
    val day: LocalDate = at.toLocalDate()
    return when (day) {
        now.toLocalDate() -> "o $hour"
        now.toLocalDate().minusDays(1) -> "wczoraj $hour"
        else -> "%d.%02d, %s".format(day.dayOfMonth, day.monthValue, hour)
    }
}
