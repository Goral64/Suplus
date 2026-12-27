package io.github.lector81.suplus.core

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class OfflineTest {
    private val hour = 3600_000L
    private val start = 1_800_000_000_000L
    private fun ch(id: Int, online: Boolean) = SuplaChannel(id, 140, online)

    @Test
    fun poCzasie() {
        val o = Offline()
        o.feed(listOf(ch(1, false), ch(2, true), ch(3, false)), start)
        o.feed(listOf(ch(1, false), ch(2, false)), start + 100 * hour)           // kanal 3 jeszcze nie przyszedl: czas biegnie dalej
        fun hidden(h: Int, at: Long, keep: Set<Int> = emptySet()) = hiddenAway(o.all, h, keep, start + at * hour)
        assertEquals(emptySet(), hidden(-1, 10_000))
        assertEquals(setOf(1, 2, 3), hidden(0, 100))
        assertEquals(emptySet(), hidden(168, 167))
        assertEquals(setOf(1, 3), hidden(168, 168))
        assertEquals(setOf(3), hidden(168, 168, keep = setOf(1)))                // z ostrzezeniem: zawsze na ekranie
        o.feed(listOf(ch(1, true)), start + 169 * hour)
        o.feed(listOf(ch(1, false)), start + 170 * hour)                         // po powrocie liczy od nowa
        assertEquals(setOf(3), hidden(168, 171))
    }

    @Test
    fun przyciskiem() {
        val o = Offline()
        o.feed(listOf(ch(1, false), ch(2, false), ch(3, true)), start)
        o.put(setOf(1, 3))
        fun hidden(keep: Set<Int> = emptySet()) = hiddenAway(o.all, -1, keep, start)
        assertEquals(setOf(1), hidden())
        assertEquals(emptySet(), hidden(setOf(1)))
        o.feed(listOf(ch(1, false)), start + hour)
        assertEquals(setOf(1), hidden())
        o.feed(listOf(ch(1, true)), start + hour)
        o.feed(listOf(ch(1, false)), start + hour)                               // powrot kasuje ukrycie
        assertEquals(emptySet(), hidden())
        o.put(setOf(1, 2))
        o.back()
        assertEquals(emptySet(), hidden())
    }

    @Test
    fun zapisIZegar() {
        val o = Offline()
        o.feed(listOf(ch(1, false), ch(2, false)), start)
        o.put(setOf(2))
        assertEquals(mapOf(1 to Away(start), 2 to Away(start, true)), Offline.load(o.save()))
        assertEquals(emptyMap(), Offline.load("zle;1,2;a,3,0;"))
        o.feed(listOf(ch(1, false)), start - hour)                               // zegar tabletu cofniety
        assertEquals(start - hour, o.all.getValue(1).since)
        val now = LocalDateTime.of(2026, 12, 27, 12, 0)
        assertEquals("9:05", awayText(LocalDateTime.of(2026, 12, 27, 9, 5), now))
        assertEquals("20.12", awayText(LocalDateTime.of(2026, 12, 20, 9, 5), now))
    }
}
