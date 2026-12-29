package ru.wear.dns

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
@LooperMode(LooperMode.Mode.PAUSED)
class CompatibilityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun tap(list: String, title: String) {
        compose.onNodeWithTag(list).performScrollToNode(hasText(title))
        compose.onNodeWithText(title).performClick()
    }

    private fun screen(width: Int, round: Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(width, config.screenWidthDp)
        assertEquals(round, config.isScreenRound)
        compose.waitUntil(15000) { compose.waitForIdle(); (compose.activity.application as WearDns).state.value.ready }
        compose.onNodeWithTag("home").assertIsDisplayed()
        compose.onNodeWithText("WearDNS",substring=true).assertDoesNotExist()
        tap("home", if (width == 233) "Все профили" else "All profiles")
        compose.onNodeWithTag("profiles").performScrollToNode(hasText("MagicDNS"))
        compose.onNodeWithText("MagicDNS").assertIsDisplayed()
        compose.onNodeWithText("dns.magicdns.ru").assertIsDisplayed()
        val add = if (width == 233) "Добавить" else "Add"
        tap("profiles", add)
        val color = if (width == 233) "Цвет 3" else "Color 3"
        compose.onNodeWithTag("edit").performScrollToNode(hasContentDescription(color))
        compose.onNodeWithContentDescription(color).assertIsDisplayed().performClick()
    }

    @Test @Config(sdk=[30], qualifiers="en-w192dp-h192dp-round-watch-xhdpi")
    fun smallRound() = screen(192,true)

    @Test @Config(sdk=[34], qualifiers="ru-w233dp-h233dp-round-watch-xhdpi")
    fun largeRound() = screen(233,true)

    @Test @Config(sdk=[33], qualifiers="en-w204dp-h228dp-notround-watch-xhdpi")
    fun rectangular() = screen(204,false)

    @Test @Config(sdk=[34], qualifiers="en-w192dp-h192dp-round-watch-xhdpi")
    fun rightEdgeOpensSettingsAndAboutWithoutSelectingDns() {
        val app = compose.activity.application as WearDns
        compose.waitUntil(15000) { compose.waitForIdle(); app.state.value.ready }
        val before = app.state.value.dns
        compose.onNodeWithTag("home").performTouchInput { swipeLeft() }
        tap("settings", "About")
        for (text in listOf("Original idea","KamidashiVM","Developer","ChatGPT")) {
            compose.onNodeWithTag("about").performScrollToNode(hasText(text))
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("settings").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("home").assertIsDisplayed()
        assertEquals(before,app.state.value.dns)
    }

    @Test @Config(sdk=[35], qualifiers="en-w225dp-h225dp-round-watch-xhdpi")
    fun languageSwitchKeepsProfiles() {
        val app = compose.activity.application as WearDns
        compose.waitUntil(15000) { compose.waitForIdle(); app.state.value.ready }
        val before = app.state.value.config
        compose.onNodeWithTag("home").performScrollToNode(hasContentDescription("Settings"))
        compose.onNodeWithContentDescription("Settings").performClick()
        tap("settings","Language")
        tap("language","Русский")
        compose.waitUntil(10000) { compose.waitForIdle(); app.state.value.config.language == "ru" }
        compose.onNodeWithText("Язык").assertExists()
        assertEquals(before.copy(language="ru"), app.state.value.config)
        assertEquals(app.state.value.config,runBlocking { app.loadConfig() })
        assertEquals("Автоматически",app.localized("ru").title(requireNotNull(before.profile(AUTO))))
        assertEquals("Automatic",app.localized("en").title(requireNotNull(before.profile(AUTO))))
    }
}
