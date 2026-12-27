package io.github.lector81.suplus

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Event
import io.github.lector81.suplus.core.Identity
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.LinkStatus
import io.github.lector81.suplus.core.Group
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.Scene
import io.github.lector81.suplus.core.OpenWarn
import io.github.lector81.suplus.core.SuplaChannel
import io.github.lector81.suplus.core.Readings
import io.github.lector81.suplus.core.SuplaClient
import io.github.lector81.suplus.core.TlsConnector
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.core.VoiceParser
import io.github.lector81.suplus.core.VoiceReply
import io.github.lector81.suplus.core.canWarn
import io.github.lector81.suplus.core.cleanHost
import io.github.lector81.suplus.core.inQuiet
import io.github.lector81.suplus.core.sinceText
import io.github.lector81.suplus.core.viewsOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalTime

class SuplusApp : Application() {
    lateinit var panel: Panel
        private set

    override fun onCreate() {
        super.onCreate()
        panel = Panel(this)
    }
}

/** Kanal z ostrzezeniem: nazwa i "od 12 min". */
data class Warning(val name: String, val since: String)

/** Stan aplikacji poza ekranem: ustawienia, polaczenie z SUPLA, ostrzezenia, aktualizacje. Metody wolac na glownym watku. */
class Panel(private val app: Application) : SuplaClient.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val store = SettingsStore(app)
    val settings get() = store.flow
    val updater = Updater(app, store, scope)
    val weather = WeatherSource(store, scope)
    private val sound = Sound()

    private val linkState = MutableStateFlow(LinkStatus(Link.CONNECTING))
    val link: StateFlow<LinkStatus> get() = linkState
    private val raw = MutableStateFlow<List<SuplaChannel>>(emptyList())
    private val readings = Readings(Readings.load(store.readings))
    private val known = MutableStateFlow(readings.all)       // ostatnie odczyty dla czujnikow, ktore teraz milcza
    val channels: StateFlow<List<ChannelView>> = combine(raw, settings.map { it.inverted }.distinctUntilChanged(), known) { list, inv, old ->
        viewsOf(list, inv, old)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Komunikat na dole ekranu; numer odroznia dwa takie same komunikaty. */
    private val messageState = MutableStateFlow(0 to "")
    private val sceneState = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> get() = sceneState
    private val groupState = MutableStateFlow<List<Group>>(emptyList())
    val groups: StateFlow<List<Group>> get() = groupState
    val message: StateFlow<Pair<Int, String>> get() = messageState
    private val warningState = MutableStateFlow<List<Warning>>(emptyList())
    val warnings: StateFlow<List<Warning>> get() = warningState
    val connecting = MutableStateFlow(false)                 // trwa szukanie serwera
    val setupError = MutableStateFlow("")

    /** Rosnie, gdy ekran ma sie rozjasnic bez dotyku (ostrzezenie). */
    val wake = MutableStateFlow(0)

    // ---- sterowanie glosem ----
    private val voiceStateFlow = MutableStateFlow<VoiceState>(VoiceState.Off)
    val voiceState: StateFlow<VoiceState> get() = voiceStateFlow
    private val voice = Voice(
        app,
        onPartial = { voiceStateFlow.value = VoiceState.Listening(it); wake.value++ },
        onText = ::heard,
        onError = { voiceStateFlow.value = VoiceState.Reply("", VoiceReply.Unknown(it)); wake.value++ },
    )

    private val wakeWord = WakeWord(
        app.assets,
        onHeard = { wake.value++; listen() },
        onError = { store.update { s -> s.copy(wakeWord = false) }; say(it) },
    )
    private var front = false
    val listeningForWakeWord get() = wakeWord.running

    /** Panel jest na wierzchu albo zaslonilo go cos innego, np. rozmowa z domofonu: wtedy od razu oddaje mikrofon. */
    fun front(on: Boolean) {
        front = on
        if (!on && voiceStateFlow.value is VoiceState.Listening) closeVoice()
        updateWakeWord()
    }

    /** Wlacza nasluch hasla, gdy panel jest na ekranie i mikrofon jest wolny, a w innych chwilach go wylacza. */
    private fun updateWakeWord() {
        val s = settings.value
        val allowed = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (front && s.voice && s.wakeWord && allowed && voiceStateFlow.value == VoiceState.Off) wakeWord.start() else wakeWord.stop()
    }

    fun listen() {
        wakeWord.stop()
        voiceStateFlow.value = VoiceState.Listening()
        voice.start()
    }

    fun closeVoice() {
        voice.stop()
        voiceStateFlow.value = VoiceState.Off
    }

    fun runVoice(commands: List<VoiceCommand>) {
        closeVoice()
        commands.forEach { send(it.op, it.id, it.param) }
    }

    /** Pierwszy zrozumialy wariant. Z dalszych wariantow, mniej pewnych, nic nie wykonuje sie bez potwierdzenia. */
    private fun heard(texts: List<String>) {
        wake.value++
        val parser = VoiceParser(channels.value, settings.value.hidden)
        val replies = texts.map { it to parser.parse(it) }
        val best = replies.indexOfFirst { it.second !is VoiceReply.Unknown }.coerceAtLeast(0)
        val (text, reply) = replies[best]
        if (reply is VoiceReply.Run && best == 0) return runVoice(reply.commands)
        voiceStateFlow.value = VoiceState.Reply(text, if (reply is VoiceReply.Run) VoiceReply.Confirm("Wykonać: „$text”?", reply.commands) else reply)
    }

    private val client = SuplaClient(
        connector = TlsConnector(store),
        identity = {
            val s = store.value
            if (!s.configured) null
            else Identity(s.server, s.email, store.password, store.guid, store.authKey, "Suplus " + Build.MODEL, "Suplus " + BuildConfig.VERSION_NAME)
        },
        inverted = { it in store.value.inverted },
        listener = this,
    )

    private var ticker: Job? = null
    private var stopping: Job? = null
    private val openWarn = OpenWarn()
    private var warned = 0
    private var soundAt = 0L

    init {
        app.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = client.retryNow()
        })
        scope.launch { combine(settings.map { it.voice && it.wakeWord }.distinctUntilChanged(), voiceState.map { it == VoiceState.Off }.distinctUntilChanged()) { _, _ -> }.collect { updateWakeWord() } }
    }

    // ---- ekran widoczny / niewidoczny ----
    fun show() {
        stopping?.cancel()
        stopping = null
        client.start()
        if (ticker == null) ticker = scope.launch {
            var checked = 0L
            var saved = SystemClock.elapsedRealtime()
            while (true) {
                warnTick()
                weather.tick()
                val now = SystemClock.elapsedRealtime()
                if (settings.value.checkUpdates && settings.value.setupDone && (checked == 0L || now - checked > 6 * 3600_000L)) {
                    checked = now
                    if (updater.flow.value !is UpdateState.Available) updater.check(quiet = true)
                }
                if (now - saved > 5 * 60_000L) {             // na wypadek naglego braku pradu
                    saved = now
                    keepReadings()
                }
                delay(1000)
            }
        }
    }

    /** Po minucie w tle aplikacja rozlacza sie, zeby nie zuzywac baterii. */
    fun hide() {
        closeVoice()
        keepReadings()
        stopping?.cancel()
        stopping = scope.launch {
            delay(60_000)
            ticker?.cancel()
            ticker = null
            sound.stop()
            client.stop()
        }
    }

    // ---- polecenia ----
    fun send(op: Op, id: Int, param: Int = 0) = client.send(op, id, param)
    fun group(op: Op, id: Int, param: Int = 0) = client.sendGroup(op, id, param)
    fun scene(id: Int, run: Boolean) = client.sendScene(id, run)
    fun say(text: String) { messageState.value = messageState.value.first + 1 to text }
    fun testSound() = sound.play(settings.value.warnSound, settings.value.volume)

    fun connect(email: String, server: String, password: String) {
        if (connecting.value) return
        val mail = email.trim()
        setupError.value = ""
        if (!mail.contains('@')) {
            setupError.value = "Wpisz e-mail konta SUPLA."
            return
        }
        connecting.value = true
        scope.launch {
            try {
                val host = cleanHost(server).ifEmpty { withContext(Dispatchers.IO) { findServer(mail) } }
                if (host.isEmpty()) {
                    setupError.value = "Nie znaleziono serwera dla tego e-maila. Wpisz adres serwera, np. svr5.supla.org."
                    return@launch
                }
                if (mail != store.value.email || host != store.value.server) forgetChannels()
                store.password = password
                store.update { it.copy(email = mail, server = host) }
                client.reconnect()
            } finally {
                connecting.value = false
            }
        }
    }

    /** Ten sam sposob co w oficjalnej aplikacji: SUPLA podaje serwer dla konta. */
    private fun findServer(email: String): String = try {
        val c = URL("https://autodiscover.supla.org/users/" + Uri.encode(email)).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            cleanHost(JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("server"))
        } finally {
            c.disconnect()
        }
    } catch (e: Exception) {
        Log.w("Suplus", "autodiscover", e)
        ""
    }

    fun acceptCertificate() {
        store.forgetCertificate(store.value.server)
        client.reconnect()
    }

    fun erase() {
        store.erase()
        forgetChannels()
        client.reconnect()
    }

    // ---- ostrzezenie o otwarciu: sygnal co minute, az do zamkniecia albo dotkniecia ekranu ----
    fun mute() {
        openWarn.mute(SystemClock.elapsedRealtime() / 1000, settings.value.warnMin)
        sound.stop()
        warnTick()
    }

    private fun warnTick() {
        val s = settings.value
        val now = SystemClock.elapsedRealtime() / 1000
        val byId = channels.value.associateBy { it.id }
        openWarn.feed(s.warn.associateWith { id ->
            val v = byId[id]
            if (link.value.link == Link.OK && v != null && canWarn(v.func)) v.event else Event.NONE
        }, now)
        val active = openWarn.active(now, s.warnMin)
        warningState.value = active.mapNotNull { (id, min) -> byId[id]?.let { Warning(it.name, sinceText(min)) } }
        val more = active.size > warned                      // doszedl kolejny kanal: nie czekaj do nastepnej minuty
        if (active.isEmpty() && warned > 0) sound.stop()
        warned = active.size
        if (active.isEmpty()) return
        if (more) wake.value++
        val t = LocalTime.now()
        if (s.warnQuiet && inQuiet(t.hour * 60 + t.minute, s.warnFrom, s.warnTo)) return
        if (!more && now - soundAt < 60) return
        soundAt = now
        wake.value++
        if (s.soundOn) sound.play(s.warnSound, s.volume)
    }

    // ---- zdarzenia klienta SUPLA (z jego watku) ----
    override fun onStatus(status: LinkStatus) {
        if (status.link != Link.OK) synchronized(readings) { readings.lost(System.currentTimeMillis()) }
        linkState.value = status
    }

    override fun onChannels(channels: List<SuplaChannel>) {
        synchronized(readings) {
            readings.feed(channels, System.currentTimeMillis())
            known.value = readings.all
        }
        raw.value = channels
    }

    private fun keepReadings() = synchronized(readings) {
        readings.mark(System.currentTimeMillis())
        store.readings = readings.save()
    }

    private fun forgetChannels() {
        raw.value = emptyList()
        sceneState.value = emptyList()
        groupState.value = emptyList()
        synchronized(readings) {
            readings.clear()
            known.value = emptyMap()
            store.readings = ""
        }
    }

    override fun onLists(scenes: List<Scene>, groups: List<Group>) {
        sceneState.value = scenes
        groupState.value = groups
    }

    override fun onMessage(text: String) { scope.launch { say(text) } }
    override fun onRegistered() {
        store.password = ""
        store.update { it.copy(setupDone = true) }
    }
}
