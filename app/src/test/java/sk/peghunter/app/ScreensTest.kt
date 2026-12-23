package sk.peghunter.app

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Walks through the app like a user and keeps a picture of every screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        // Dialogs live in their own window, so the last root is the one on top.
        val root = rule.onAllNodes(isRoot()).onLast().fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest
        val v = root.view.rootView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(b)) }
        val f = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tab(name: String) = rule.onAllNodesWithText(name).onLast().performClick()

    @Test fun walk() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppVm::class.java]
        rule.waitUntil(20_000) { vm.ui.value.ready }
        rule.waitForIdle()
        println("LIVE screen: ready, language ${vm.ui.value.lang}, owned ${vm.ui.value.garage.owned.size}")
        rule.onRoot().printToLog("walk")
        vm.settings { it.copy(lang = Lang.EN) }
        rule.onNodeWithText("Your garage is empty").assertExists()
        shot("home-en")
        rule.onNodeWithText("SK").performClick()
        rule.onNodeWithText("Tvoja garáž je prázdna").assertExists()

        tab("Autá")
        rule.onNode(hasSetTextAction()).performTextInput("JJM17")
        rule.waitForIdle()
        rule.onNodeWithText("Ferrari F40 Competizione").assertExists()
        shot("database")
        rule.onNodeWithText("Ferrari F40 Competizione").performClick()
        shot("detail")
        rule.onNodeWithText("Mám ho").performClick()
        rule.onNodeWithText("Nákupná cena za kus").performTextInput("2,50")
        shot("dialog")
        rule.onNodeWithText("Uložiť").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("V tvojej garáži").fetchSemanticsNodes().isNotEmpty() }

        tab("Garáž"); shot("garage")
        tab("Lov"); shot("hunt")
        rule.onNodeWithText("Najcennejšie").performClick(); shot("hunt-value")
        rule.onNodeWithText("Je to Super?").performClick()
        rule.onAllNodesWithText("Áno").let { y -> repeat(4) { i -> y[i].performClick() } }
        rule.onNodeWithText("Vyzerá to na Super Treasure Hunt").assertExists(); shot("check")
        tab("Sken"); shot("scan")
        tab("Domov"); shot("home")
        rule.runOnUiThread { vm.open(Screen.Guide) }; shot("guide")
        rule.runOnUiThread { vm.open(Screen.News) }; shot("news")
        tab("Domov")
        rule.onNodeWithContentDescription("Nastavenia").performClick(); shot("settings")
        rule.onNodeWithText("Tmavý").performClick(); tab("Domov"); shot("home-dark")
        rule.runOnUiThread { rule.activity.recreate() }
        rule.waitForIdle()
    }

    @Test fun everyScreenOpensInBothLanguages() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppVm::class.java]
        rule.waitUntil(20_000) { vm.ui.value.ready }
        for (l in Lang.entries) for (s in listOf(Screen.Home, Screen.Database, Screen.Scan, Screen.Garage, Screen.Hunt, Screen.News, Screen.Guide, Screen.Settings) +
            Rarity.entries.mapNotNull { r -> vm.ui.value.cars.firstOrNull { it.rarity == r } }.map { Screen.Detail(it.id) }) {
            vm.settings { it.copy(lang = l) }
            vm.open(s)
            rule.waitForIdle()
            if (s != Screen.Home) { shot("all/${l.name}-${s.toString().filter { it.isLetterOrDigit() }.take(40)}") }
        }
        assertEquals(Lang.SK, vm.ui.value.lang)
    }
}
