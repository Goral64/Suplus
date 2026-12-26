package io.github.lector81.suplus

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.lector81.suplus.core.Battery
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.LinkStatus
import io.github.lector81.suplus.core.Reading
import io.github.lector81.suplus.core.Units
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.SuplaChannel
import io.github.lector81.suplus.core.Tab
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.core.VoiceParser
import io.github.lector81.suplus.core.viewsOf
import io.github.lector81.suplus.ui.Actions
import io.github.lector81.suplus.ui.Page
import io.github.lector81.suplus.ui.PanelScreen
import io.github.lector81.suplus.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/** Rysuje ekrany z przykladowymi kanalami (te same co w SupLans) do docs/ i sprawdza, co wysylaja przyciski. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi", application = android.app.Application::class)
class EkranyTest {
    @get:Rule val rule = createComposeRule()

    private fun hvac(set: Int, flags: Int) = (2L shl 8) or (set.toLong() shl 16) or (flags.toLong() shl 48)
    private fun humTemp(t: Int, h: Int) = (t.toLong() and 0xFFFFFFFFL) or (h.toLong() shl 32)

    private val raw = listOf(
        SuplaChannel(1, 20, true, true, sub0 = 1, caption = "Brama wjazdowa"),
        SuplaChannel(2, 10, true, true, sub1 = 1, caption = "Furtka", battery = Battery(55, false)),
        SuplaChannel(3, 420, true, value = hvac(2200, 5), caption = "Salon", thermoId = 30),
        SuplaChannel(4, 420, true, value = hvac(1950, 17), caption = "Sypialnia", thermoId = 31),
        SuplaChannel(5, 110, true, value = 100, caption = "Salon"),
        SuplaChannel(6, 110, true, value = 60, caption = "Kuchnia"),
        SuplaChannel(7, 110, true, value = 0, caption = "Sypialnia"),
        SuplaChannel(8, 110, true, value = 30, caption = "Gabinet"),
        SuplaChannel(9, 230, true, value = 0, caption = "Okno – kuchnia", battery = Battery(85, false)),
        SuplaChannel(10, 1000, true, value = 0, caption = "Zalanie – łazienka"),
        SuplaChannel(11, 1010, true, value = 0, caption = "Ruch – garaż"),
        SuplaChannel(12, 42, true, value = humTemp(0, 47000), caption = "Wilgotność – salon", battery = Battery(12, false)),
        SuplaChannel(13, 100, true, value = 1, caption = "Drzwi wejściowe"),
        SuplaChannel(14, 140, true, value = 1, caption = "Salon"),
        SuplaChannel(15, 140, true, value = 0, caption = "Ogród"),
        SuplaChannel(16, 180, true, value = 0, caption = "Podjazd"),
        SuplaChannel(17, 45, true, value = humTemp(-2400, 86000), caption = "Taras"),
        SuplaChannel(18, 500, true, value = 1, caption = "Zawór wody"),
        SuplaChannel(19, 130, true, value = 1, caption = "Gniazdko biurko"),
        SuplaChannel(20, 130, true, value = 0, caption = "Gniazdko TV"),
        SuplaChannel(21, 960, true, value = 0, caption = "Pompa obiegowa"),
        SuplaChannel(22, 40, false, caption = "Piwnica", battery = Battery(8, false)),
        SuplaChannel(23, 520, true, value = 12.638.toRawBits(), caption = "Bateria skrzynki", units = Units("", " V", 2)),
        SuplaChannel(24, 330, true, value = 123_456, caption = "Woda"),
        SuplaChannel(25, 420, true, value = hvac(2400, 9), caption = "Klimatyzacja"),
        SuplaChannel(26, 420, true, value = 1L shl 8, caption = "Łazienka"),
        SuplaChannel(27, 420, false, caption = "Garaż"),
        SuplaChannel(28, 230, false, caption = "Okno – strych", battery = Battery(null, true)),
        SuplaChannel(30, 40, true, value = 21.4.toRawBits(), parentId = 3),
        SuplaChannel(31, 40, true, value = 19.6.toRawBits(), parentId = 4, battery = Battery(64, false)),
    )
    private val at = LocalDateTime.of(2026, 12, 21, 14, 32).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val views = viewsOf(raw, emptySet(), mapOf(22 to Reading(8.5.toRawBits(), at)))
    private val sent = ArrayList<String>()
    private val actions = object : Actions {
        override fun send(op: Op, id: Int, param: Int) { sent += "$op $id $param" }
        override fun change(f: (Settings) -> Settings) = Unit
        override fun connect(email: String, server: String, password: String) = Unit
        override fun acceptCertificate() = Unit
        override fun erase() = Unit
        override fun say(text: String) = Unit
        override fun muteWarning() { sent += "mute" }
        override fun testSound() = Unit
        override fun checkUpdate() = Unit
        override fun installUpdate() = Unit
        override fun allowAutostart() = Unit
        override fun listen() { sent += "listen" }
        override fun enableWakeWord() { sent += "wake" }
        override fun closeVoice() { sent += "close" }
        override fun runVoice(commands: List<VoiceCommand>) { commands.forEach { sent += "${it.op} ${it.id} ${it.param}" } }
    }
    private val state = UiState(
        settings = Settings(
            server = "svr5.supla.org", email = "jan@example.com", setupDone = true, outdoor = 17, warn = setOf(1, 9),
            favourites = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16),
        ),
        link = LinkStatus(Link.OK), channels = views, now = LocalDateTime.of(2026, 12, 21, 18, 42), version = "0.1.0",
    )

    private fun show(ui: UiState = state, tab: Tab = Tab.HOME, page: Page = Page.STATUS) = rule.setContent { PanelScreen(ui, actions, tab, page) }
    private fun shot(name: String) = rule.onRoot().captureRoboImage("../docs/$name.png")

    @Test fun glowny() { show(); shot("ekran-glowny") }
    @Test fun rolety() { show(tab = Tab.SHUTTERS); shot("ekran-rolety") }
    @Test fun klimat() {
        show(tab = Tab.CLIMATE)
        shot("ekran-klimat")
        for (t in listOf("Grzeje", "Czeka", "Chłodzi", "Wyłączony", "8,5 °C", "odczyt o 14:32")) rule.onNodeWithText(t).assertExists()
    }

    @Test fun czujniki() {
        show(tab = Tab.SENSORS)
        shot("ekran-czujniki")
        rule.onNodeWithText("12,64 V").assertIsDisplayed()
        rule.onNodeWithText("123,456 m³").assertIsDisplayed()
        rule.onNodeWithContentDescription("bateria 85%").assertIsDisplayed()
        rule.onNodeWithContentDescription("słaba bateria").assertIsDisplayed()
    }

    private val blinds = listOf(110 to 40, 900 to 65, 910 to 50, 920 to 70, 930 to 55, 940 to 80, 950 to 30, 115 to 0, 110 to 255).mapIndexed { i, (func, level) ->
        SuplaChannel(200 + i, func, true, value = level.toLong(), caption = listOf("Salon", "Żaluzja", "Markiza", "Ekran", "Zasłona", "Pionowa", "Garaż", "Dachowe", "Nieznana")[i])
    } + SuplaChannel(220, 110, false, value = 50, caption = "Strych")
    private val window = state.copy(settings = state.settings.copy(shutterWindow = true, favourites = emptyList()))

    @Test fun oknaZRoleta() { show(window.copy(channels = viewsOf(blinds, emptySet())), Tab.SHUTTERS); shot("ekran-rolety-okna") }
    @Test fun glownyZOknami() { show(state.copy(settings = state.settings.copy(shutterWindow = true))); shot("ekran-glowny-okna") }

    @Test
    fun roletaIdzieZaPalcem() {
        show(window.copy(channels = viewsOf(blinds, emptySet())), Tab.SHUTTERS)
        val salon = rule.onNodeWithContentDescription("Salon, zamknięte w 40%")
        salon.performTouchInput {
            down(Offset(centerX, height * 0.4f))
            moveTo(Offset(centerX, height * 0.55f))
            moveTo(Offset(centerX, height * 0.75f))
        }
        assertEquals(emptyList<String>(), sent)                                  // polecenie dopiero po puszczeniu
        rule.onNodeWithText("75%").assertIsDisplayed()
        rule.onNodeWithContentDescription("Salon, zamknięte w 75%").performTouchInput { up() }
        assertEquals(listOf("SET 200 75"), sent)
        // dotkniecie z dala od krawedzi (przewijanie strony) nie rusza rolety
        rule.onNodeWithContentDescription("Garaż, zamknięte w 30%").performTouchInput { swipe(Offset(centerX, height * 0.95f), Offset(centerX, height * 0.6f)) }
        // zaslona: krawedz przesuwa sie w bok
        rule.onNodeWithContentDescription("Zasłona, zamknięte w 55%").performTouchInput { swipe(Offset(width * 0.275f, centerY), Offset(width * 0.4f, centerY)) }
        // offline
        rule.onNodeWithContentDescription("Strych, położenie nieznane").performTouchInput { swipe(Offset(centerX, 0f), Offset(centerX, height * 0.9f)) }
        assertEquals(listOf("SET 200 75", "SET 204 80"), sent)
    }
    @Test fun wlaczniki() {
        show(tab = Tab.POWER)
        shot("ekran-wlaczniki")
        rule.onNodeWithText("Gniazdko TV").performClick()
        rule.onNodeWithText("Ogród").assertDoesNotExist()
        assertEquals(listOf("HOLD 20 0"), sent)
    }
    @Test fun glownyZWszystkim() { show(state.copy(settings = state.settings.copy(favourites = emptyList()))); shot("ekran-glowny-wszystko") }
    @Test fun inne() { show(tab = Tab.OTHER); rule.onNodeWithText("Zamknięty").assertIsDisplayed() }
    @Test fun ostrzezenie() {
        show(state.copy(warnings = listOf(Warning("Furtka", "od 14 min"), Warning("Okno – kuchnia", "od 1 h 05 min"))))
        shot("ekran-ostrzezenie")
        rule.onNodeWithText("Dotknij ekranu, aby wyciszyć.").performClick()
        assertEquals(listOf("mute"), sent)
    }
    @Test fun panel() { show(tab = Tab.PANEL); shot("panel-stan") }
    @Test @Config(qualifiers = "w1280dp-h1500dp-land-mdpi") fun panelRolety() { show(tab = Tab.PANEL, page = Page.DISPLAY); rule.onNodeWithText("Okno z roletą").assertIsDisplayed(); shot("panel-rolety") }
    @Test fun panelEkran() { show(tab = Tab.PANEL, page = Page.DISPLAY); shot("panel-ekran") }
    @Test fun panelKanaly() { show(tab = Tab.PANEL, page = Page.CHANNELS); shot("panel-kanaly") }
    @Test fun panelOstrzezenia() { show(state.copy(settings = state.settings.copy(warnQuiet = true)), Tab.PANEL, Page.WARNING); shot("panel-ostrzezenia") }
    @Test fun start() { show(state.copy(settings = Settings(), link = LinkStatus(Link.NO_CONFIG), channels = emptyList())); shot("pierwsze-uruchomienie") }
    @Test @Config(qualifiers = "w960dp-h600dp-land-mdpi") fun malyTablet() { show(); shot("ekran-8-cali") }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") fun pionowo() { show(); shot("ekran-pionowo") }

    @Test
    fun bramaPytaPrzedOtwarciem() {
        show()
        rule.onAllNodesWithText("Otwórz").onFirst().performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Anuluj").performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onAllNodesWithText("Otwórz").onFirst().performTouchInput { longClick() }
        rule.onNodeWithText("Tak").performClick()
        assertEquals(listOf("HOLD 1 0"), sent)
    }

    @Test fun glosSlucha() { show(state.copy(voice = VoiceState.Listening())); shot("glos-slucha") }

    @Test
    fun glosPotwierdzenieBramy() {
        val text = "otwórz bramę wjazdową"
        show(state.copy(voice = VoiceState.Reply(text, VoiceParser(views).parse(text))))
        shot("glos-brama")
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Anuluj").assertIsDisplayed()
        rule.onNodeWithText("Tak").performClick()
        assertEquals(listOf("A 1 0"), sent)
    }

    @Test
    fun glosWybor() {
        val text = "podnieś roletę"
        show(state.copy(voice = VoiceState.Reply(text, VoiceParser(views).parse(text))))
        shot("glos-wybor")
        rule.onAllNodesWithText("Kuchnia").onLast().performClick()
        assertEquals(listOf("A 6 0"), sent)
    }

    @Test
    fun wyborHasla() {
        show(state.copy(settings = state.settings.copy(wakeWord = true)), Tab.PANEL, Page.VOICE)
        shot("panel-glos")
        rule.onNodeWithText("Komenda „OK Supla”").performClick()
        assertEquals(listOf("wake"), sent)
    }

    @Test
    fun mikrofonNajpierwInformuje() {
        show()
        rule.onNodeWithContentDescription("Mikrofon").performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Dalej").performClick()
        assertEquals(listOf("listen"), sent)
    }

    @Test
    fun roletyISwiatla() {
        show()
        rule.onNodeWithContentDescription("podnieś: Kuchnia").performClick()
        rule.onNodeWithContentDescription("stop: Kuchnia").performClick()
        rule.onNodeWithText("Ogród").performClick()
        assertEquals(listOf("A 6 0", "STOP 6 0", "HOLD 15 0"), sent)
    }

    @Test
    fun termostatWysylaRaz() {
        show()
        rule.onAllNodesWithText("+").onFirst().performClick()
        rule.onNodeWithText("22,5°").assertIsDisplayed()
        rule.onAllNodesWithText("+").onFirst().performClick()
        rule.onNodeWithText("23,0°").assertIsDisplayed()
        assertEquals(emptyList<String>(), sent)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(listOf("TEMP 3 230"), sent)
    }
}
