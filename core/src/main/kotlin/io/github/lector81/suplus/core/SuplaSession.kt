package io.github.lector81.suplus.core

import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Dane, ktorymi aplikacja przedstawia sie serwerowi. guid i authKey sa losowane raz i zapamietywane. */
class Identity(
    val server: String,
    val email: String,
    val password: String,
    val guid: ByteArray,
    val authKey: ByteArray,
    val clientName: String,
    val softVer: String,
)

/**
 * Sesja protokolu SUPLA (odpowiednik supla_proto.cpp z SupLans): rejestracja jako aplikacja kliencka, lista kanalow i ich stan,
 * wysylanie akcji. Nie dotyka sieci: dane przychodza przez [receive], a wychodza przez [send].
 */
class SuplaSession(private val version: Int, private val send: (ByteArray) -> Unit) {
    enum class State { REGISTERING, REGISTERED, REJECTED, VERSION_ERROR }

    var state = State.REGISTERING
        private set
    var resultCode = 0
        private set
    var activityTimeout = 120
        private set
    /** Wersja protokolu, ktora podal serwer po odrzuceniu naszej (0 = nie podal). */
    var serverVersion = 0
        private set
    /** Rosnie po kazdej zmianie listy lub stanu kanalow. */
    var changes = 0
        private set
    /** Wyniki akcji odebrane od serwera, jeszcze nieodczytane. */
    val actionResults = ArrayDeque<Int>()

    val channels: List<SuplaChannel> get() = map.values.toList()

    private val map = LinkedHashMap<Int, SuplaChannel>()
    private val reader = PacketReader()
    private var rrId = 0
    private var relationsFromStart = true

    fun find(id: Int): SuplaChannel? = map[id]

    private fun call(callId: Int, data: ByteArray = ByteArray(0)) {
        rrId++
        if (rrId == 0) rrId++
        send(encodePacket(version, rrId, callId, data))
    }

    private fun body(size: Int, fill: ByteBuffer.() -> Unit): ByteArray =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()

    // ---- wysylanie ----
    fun register(id: Identity) {
        val size = P.EMAIL + P.PASSWORD + P.KEY + P.KEY + P.CLIENT_NAME + P.SOFTVER + P.SERVER_NAME
        call(P.REGISTER_CLIENT_D, body(size) {
            putText(id.email, P.EMAIL)
            putText(id.password, P.PASSWORD)
            put(id.authKey, 0, P.KEY)
            put(id.guid, 0, P.KEY)
            putText(id.clientName, P.CLIENT_NAME)
            putText(id.softVer, P.SOFTVER)
            putText(id.server, P.SERVER_NAME)
        })
    }

    fun ping(nowMs: Long = System.currentTimeMillis()) = call(P.PING, body(16) {
        putLong(nowMs / 1000)
        putLong(nowMs % 1000 * 1000)
    })

    fun action(channelId: Int, actionId: Int, param: ByteArray = ByteArray(0)) {
        // serwer oczekuje calej struktury TCS_Action albo skroconej do uzytych parametrow - tak jak w srpc.c
        call(P.EXECUTE_ACTION, body(11 + param.size) {
            putInt(actionId)
            putInt(channelId)
            put(P.SUBJECT_CHANNEL.toByte())
            putShort(param.size.toShort())
            put(param)
        })
    }

    /** Roleta: 0 = otwarta, 100 = zamknieta. */
    fun shutPartially(channelId: Int, percent: Int) = action(channelId, Action.SHUT_PARTIALLY, body(16) {
        put(percent.coerceIn(0, 100).toByte())
        put(0)
        put(-1)                                              // bez zmiany pochylenia lameli
    })

    fun setBrightness(channelId: Int, percent: Int, rgb: Boolean, cct: Boolean) = action(channelId, Action.SET_RGBW, body(16) {
        val p = percent.coerceIn(0, 100).toByte()
        put(if (rgb) -1 else p)                              // -1 = bez zmiany
        put(if (rgb) p else -1)
        putInt(0)
        put(0)
        put(0)
        put(0)
        put(if (cct) -1 else 0)
    })

    /** Termostat: setne czesci stopnia, null = bez zmiany. */
    fun setTemperature(channelId: Int, heat: Int?, cool: Int?) {
        if (heat == null && cool == null) return
        action(channelId, Action.HVAC_SET, body(11) {
            putInt(0)
            put(0)                                           // tryb bez zmian
            putShort((heat ?: 0).toShort())
            putShort((cool ?: 0).toShort())
            putShort(((if (heat != null) Hvac.HEAT_SET else 0) or (if (cool != null) Hvac.COOL_SET else 0)).toShort())
        })
    }

    // ---- odbior ----
    fun receive(data: ByteArray) {
        reader.feed(data) { p ->
            try {
                handle(p)
            } catch (_: BufferUnderflowException) {
                throw ProtocolException("niepełne dane od serwera (pakiet ${p.callId})")
            }
        }
    }

    private fun handle(p: Packet) {
        val d = le(p.data)
        var next = true                                      // po paczkach danych klient prosi serwer o kolejne
        when (p.callId) {
            P.VERSION_ERROR -> {
                d.get()
                serverVersion = d.get().toInt() and 255
                state = State.VERSION_ERROR
                next = false
            }

            P.REGISTER_CLIENT_RESULT_D -> {
                resultCode = d.int
                if (resultCode == P.RESULT_TRUE) {
                    d.position(20)                           // ClientID, 4 liczniki, flagi
                    val t = d.get().toInt() and 255
                    if (t > 0) activityTimeout = t
                    state = State.REGISTERED
                } else state = State.REJECTED
                next = false
            }

            P.CHANNEL_PACK_D -> takeChannels(d, false)
            P.CHANNEL_PACK_E -> takeChannels(d, true)
            P.RELATION_PACK -> takeRelations(d)
            P.VALUE_UPDATE -> takeValue(d, false)
            P.VALUE_UPDATE_B -> takeValue(d, true)
            P.VALUE_PACK, P.VALUE_PACK_B -> {
                val n = count(d, P.PACK_MAX)
                repeat(n) { takeValue(d, p.callId == P.VALUE_PACK_B) }
            }

            P.ACTION_RESULT -> {
                actionResults.addLast(d.get().toInt() and 255)
                next = false
            }

            // te paczki nie sa potrzebne, ale serwer czeka na potwierdzenie
            P.LOCATION_UPDATE, P.LOCATION_PACK, P.GROUP_PACK, P.GROUP_PACK_B, P.GROUP_RELATION_PACK,
            P.SCENE_PACK, P.SCENE_STATE_PACK, P.EXTENDED_VALUE_PACK, P.STATE_PACK -> Unit

            else -> next = false
        }
        if (next) call(P.GET_NEXT)
    }

    private fun count(d: ByteBuffer, max: Int): Int {
        val n = d.int
        d.int                                                // ile jeszcze zostalo
        if (n < 0 || n > max) throw ProtocolException("nieprawidłowa liczba pozycji: $n")
        return n
    }

    private fun takeChannels(d: ByteBuffer, e: Boolean) {
        repeat(count(d, P.PACK_MAX)) {
            d.get()                                          // EOL
            val id = d.int
            repeat(3) { d.int }                              // urzadzenie, lokalizacja, typ
            val func = d.int
            repeat(2) { d.int }                              // ikony
            d.int                                            // producent, produkt
            if (e) { d.int; d.long } else d.int              // suma konfiguracji, flagi
            d.get()                                          // wersja protokolu urzadzenia
            val online = d.get().toInt()
            val value = d.long
            val sub = d.long
            val subType = d.get().toInt()
            val n = d.int
            if (n < 0 || n > P.CAPTION || n > d.remaining()) throw ProtocolException("nieprawidłowa nazwa kanału")
            val raw = ByteArray(n)
            d.get(raw)
            val end = raw.indexOf(0).let { if (it < 0) n else it }
            val old = map[id]
            map[id] = SuplaChannel(
                id = id,
                func = func,
                online = online and 1 != 0,
                hasSensor = subType == P.SUBV_SENSOR,
                value = value,
                sub0 = (sub and 255).toInt(),
                sub1 = (sub ushr 8 and 255).toInt(),
                caption = String(raw, 0, end, Charsets.UTF_8),
                thermoId = old?.thermoId ?: 0,
                parentId = old?.parentId ?: 0,
            )
            changes++
        }
    }

    private fun takeValue(d: ByteBuffer, b: Boolean) {
        d.get()
        val id = d.int
        val online = d.get().toInt()
        val value = d.long
        val sub = d.long
        val sub0 = (sub and 255).toInt()
        val sub1 = (sub ushr 8 and 255).toInt()
        val subType = if (b) d.get().toInt() else null
        val c = map[id] ?: SuplaChannel(id, 0)
        map[id] = c.copy(
            online = online and 1 != 0,
            value = value,
            sub0 = sub0,
            sub1 = sub1,
            hasSensor = if (subType != null) subType == P.SUBV_SENSOR else c.hasSensor || sub0 != 0 || sub1 != 0,
        )
        changes++
    }

    /** Ktory kanal jest przypisany do ktorego. Znacznik: 2 = poczatek listy, 1 = koniec; po zmianie serwer przysyla cala liste od nowa. */
    private fun takeRelations(d: ByteBuffer) {
        repeat(count(d, P.RELATION_PACK_MAX)) {
            val eol = d.get().toInt()
            val child = d.int
            val parent = d.int
            val type = d.short.toInt()
            if (relationsFromStart || eol and 2 != 0) map.keys.toList().forEach { map[it] = map.getValue(it).copy(thermoId = 0, parentId = 0) }
            relationsFromStart = eol and 1 != 0
            changes++
            if (child == 0 || parent == 0 || child == parent) return@repeat
            // powiazanie liczy sie tylko wtedy, gdy widac oba kanaly - inaczej czujnik nie bylby widoczny nigdzie
            val p = map[parent] ?: return@repeat
            if (type == P.RELATION_MAIN_THERMOMETER) map[parent] = p.copy(thermoId = child)
            val c = map[child] ?: return@repeat
            if (p.func != 0 && p.parentId != child && c.parentId == 0) map[child] = c.copy(parentId = parent)
        }
    }
}

fun registrationError(code: Int): String = when (code) {
    4 -> "serwer chwilowo niedostępny"
    5 -> "błędny e-mail lub hasło"
    9 -> "identyfikator dostępu wyłączony"
    11 -> "aplikacja zablokowana w SUPLA Cloud"
    12 -> "przekroczony limit aplikacji"
    14 -> "błąd identyfikatora aplikacji (GUID)"
    17 -> "włącz rejestrację aplikacji w SUPLA Cloud"
    18 -> "przypisz aplikacji identyfikator dostępu w SUPLA Cloud"
    19 -> "usuń aplikację w SUPLA Cloud i zarejestruj ponownie"
    31 -> "konto SUPLA jest nieaktywne"
    else -> "nieznany błąd rejestracji (kod $code)"
}
