package io.github.lector81.suplus.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Uspione czujniki, ostatnie odczyty, baterie, liczniki i kanaly ogolnego przeznaczenia. */
class CzujnikiTest {
    private val sent = ArrayList<Packet>()
    private val out = PacketReader()
    private val s = SuplaSession(29) { b -> out.feed(b) { sent += it } }

    private fun data(n: Int, f: ByteBuffer.() -> Unit) = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN).apply(f).array()
    private fun get(call: Int, d: ByteArray) = s.receive(encodePacket(29, 1, call, d))
    private fun ByteBuffer.field(t: String, size: Int) { val b = t.toByteArray(); put(b); position(position() + size - b.size) }

    /** Paczka E z jednym kanalem. */
    private fun channel(id: Int, func: Int, online: Int, value: Long) = get(P.CHANNEL_PACK_E, data(8 + 70) {
        putInt(1); putInt(0)
        put(1); putInt(id); position(position() + 12); putInt(func); position(position() + 12 + 4 + 8 + 1)
        put(online.toByte()); putLong(value); putLong(0); put(0); putInt(2); put('K'.code.toByte()); put(0)
    })

    private fun state(id: Int, fields: Int, level: Int = 0, powered: Int = 0, low: Int = 0) = get(P.STATE_PACK, data(58) {
        putInt(1); putInt(0)
        putInt(12); putInt(id); putInt(fields)
        put(8 + 26, level.toByte()); put(8 + 27, powered.toByte()); put(8 + 40, low.toByte())
    })

    private val one get() = viewsOf(s.channels, emptySet()).single()

    @Test
    fun uspionyCzujnikJestOffline() {
        for ((state, online) in listOf(0 to false, 1 to true, 2 to false, 3 to false, 4 to true)) {
            channel(7, 230, state, 0)
            assertEquals(online, one.online, "stan $state")
            assertEquals(if (online) Event.ON else Event.NONE, one.event, "stan $state")      // uspione okno nie ostrzega
            assertEquals(if (online) "Otwarte" else "Offline", one.state)
        }
        channel(7, 230, 1, 1)
        get(P.VALUE_UPDATE_B, data(23) { put(1); putInt(7); put(3) }.copyOf(23))
        assertEquals("Offline", one.state)
    }

    @Test
    fun ostatniOdczyt() {
        val r = Readings()
        fun t(online: Boolean, v: Double) = SuplaChannel(1, 40, online, value = v.toRawBits())
        val window = SuplaChannel(2, 230, true, value = 1)
        r.feed(listOf(t(true, 21.4), window), 1000)
        r.feed(listOf(t(true, 21.4), window), 5000)
        assertEquals(setOf(1), r.all.keys)
        assertNull(viewsOf(listOf(t(true, 21.4)), emptySet(), r.all).single().old)
        r.feed(listOf(t(false, 0.0)), 9000)                                      // do tej chwili byl polaczony
        r.feed(listOf(t(false, 0.0)), 20000)
        val again = Readings(Readings.load(r.save()))                            // po ponownym uruchomieniu
        for (c in listOf(t(false, 0.0), t(true, -275.0))) {
            val v = viewsOf(listOf(c), emptySet(), again.all).single()
            assertNull(v.temp)
            assertEquals(Old(9000, "21,4 °C", 21.4, null), v.old)
        }
        again.feed(listOf(t(false, 0.0)), 30000)
        assertEquals(9000, again.all.getValue(1).at)
        r.feed(listOf(t(true, 19.0)), 40000)
        r.lost(50000)
        assertEquals(50000, r.all.getValue(1).at)
        assertEquals(emptyMap(), Readings.load("zle;1,2;a,b,c;"))
    }

    @Test
    fun kiedyBylOdczyt() {
        val now = LocalDateTime.of(2026, 12, 26, 9, 5)
        assertEquals("o 7:03", seenText(now.minusHours(2).minusMinutes(2), now))
        assertEquals("wczoraj 23:05", seenText(now.minusHours(10), now))
        assertEquals("24.12, 9:05", seenText(now.minusDays(2), now))
    }

    @Test
    fun bateria() {
        channel(7, 40, 1, 21.0.toRawBits())
        assertNull(one.battery)
        state(7, 0x4 or 0x8, level = 62, powered = 1)
        assertEquals(Battery(62, false), one.battery)
        assertEquals(P.GET_NEXT, sent.last().callId)
        state(7, 0x4 or 0x8, level = 100, powered = 0)                          // zasilanie z sieci
        assertNull(one.battery)
        state(7, 0x20000, low = 1)
        assertEquals(Battery(null, true), one.battery)
        state(7, 0x20000, low = 0)
        assertNull(one.battery)
        state(7, 0x1, level = 50)                                                // pole poziomu nieustawione
        assertNull(one.battery)
        state(7, 0x4, level = 200)
        assertNull(one.battery)
    }

    @Test
    fun bateriaCzujnikaNaKafelkuBramy() {
        val list = listOf(
            SuplaChannel(1, 20, true), SuplaChannel(2, 60, true, parentId = 1, battery = Battery(80, false)),
            SuplaChannel(3, 70, true, parentId = 1, battery = Battery(15, false)),
            SuplaChannel(4, 420, true, thermoId = 5), SuplaChannel(5, 40, true, parentId = 4, battery = Battery(40, false)),
        )
        val v = viewsOf(list, emptySet())
        assertEquals(listOf(15, 80, 15, 40, 40), v.map { it.battery?.level })
    }

    private fun config(func: Int, precision: Int, before: String, after: String, tightAfter: Int = 0, result: Int = 1) = get(P.CHANNEL_CONFIG, data(1 + 4 + 4 + 1 + 2 + 120) {
        put(result.toByte()); putInt(7); putInt(func); put(0); putShort(120)
        if (func == 530) put(1)
        putInt(5000); putInt(7000); putLong(9)
        put(precision.toByte()); field(before, 15); field(after, 15); put(0); put(tightAfter.toByte())
    })

    @Test
    fun kanalyOgolnegoPrzeznaczenia() {
        channel(7, 520, 1, 12.638.toRawBits())
        val ask = assertNotNull(sent.find { it.callId == P.GET_CHANNEL_CONFIG })
        assertEquals("070000000000000000", ask.data.joinToString("") { "%02x".format(it) })
        assertEquals("12,64", one.state)
        val n = sent.size
        config(520, 2, "", "V")
        assertEquals(n, sent.size)                                               // odpowiedz nie wymaga potwierdzenia
        assertEquals("12,64 V", one.state)
        config(520, 0, "PM2.5", "µg/m³", tightAfter = 1)
        assertEquals("PM2.5 13µg/m³", one.state)
        config(520, 3, "x", "x", result = 0)
        assertEquals("PM2.5 13µg/m³", one.state)
        channel(7, 520, 1, Double.NaN.toRawBits())
        assertEquals("", one.state)
        channel(7, 530, 1, (-0.001).toRawBits())
        config(530, 1, "", "szt.")
        assertEquals("0,0 szt.", one.state)
        assertEquals(Tab.SENSORS, tabOf(one))
    }

    @Test
    fun licznikWody() {
        channel(7, 330, 1, 123_456)
        assertEquals("123,456 m³", one.state)
        channel(7, 315, 1, 5_000)
        assertEquals("5,000 kWh", one.state)
        get(P.EXTENDED_VALUE_PACK, data(12 + 9 + 40 + 9 + 3) {
            putInt(2); putInt(0); putInt(61)
            putInt(8); put(99); putInt(3); position(position() + 3)              // inny rodzaj danych: pominiety
            putInt(7); put(20); putInt(40); position(position() + 11); field("l", 9)
        })
        assertEquals("5,000 l", one.state)
        assertEquals(P.GET_NEXT, sent.last().callId)
        assertEquals("Licznik energii", funcName(one.func))
    }

    @Test
    fun termostatCzekaAlboPracuje() {
        fun work(online: Boolean, mode: Int, flags: Int) = hvacWork(SuplaChannel(1, 420, online, value = (mode.toLong() shl 8) or (flags.toLong() shl 48)))
        assertEquals(HvacWork.WAITING, work(true, 2, 1))
        assertEquals(HvacWork.HEATING, work(true, 2, 1 or 4))
        assertEquals(HvacWork.COOLING, work(true, 3, 2 or 8))
        assertEquals(HvacWork.OFF, work(true, 1, 1))
        assertEquals(HvacWork.OFFLINE, work(false, 2, 4))
        assertTrue(HvacWork.entries.size == 5)
    }
}
