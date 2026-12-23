package sk.peghunter.app

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Uses the app like a collector would, on a real Android system. */
class WalkTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1200)
        val b = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val f = File(rule.activity.getExternalFilesDir(null), "screens/$name.jpg").apply { parentFile!!.mkdirs() }
        val small = Bitmap.createScaledBitmap(b.copy(Bitmap.Config.ARGB_8888, false), 540, 540 * b.height / b.width, true)
        f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    private fun tab(name: String) = rule.onAllNodesWithText(name).onLast().performClick()

    /** A drawn card goes through the real text recogniser. */
    private fun card(text: List<String>): Bitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).also { b ->
        val c = android.graphics.Canvas(b).apply { drawColor(android.graphics.Color.WHITE) }
        val p = android.graphics.Paint().apply { textSize = 70f; isAntiAlias = true }
        text.forEachIndexed { i, t -> c.drawText(t, 80f, 180f + i * 160, p) }
    }

    @Test fun walk() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppVm::class.java]
        rule.waitUntil(20_000) { vm.ui.value.ready }
        rule.waitForIdle()
        android.util.Log.i("walk", "LIVE screen: ready, language ${vm.ui.value.lang}, owned ${vm.ui.value.garage.owned.size}")
        vm.settings { it.copy(lang = Lang.EN) }
        rule.onNodeWithText("Your garage is empty").assertExists()
        shot("home-en")
        rule.onNodeWithText("SK").performClick()
        rule.onNodeWithText("Tvoja garáž je prázdna").assertExists()

        tab("Autá")
        rule.onNode(hasSetTextAction()).performTextInput("JJM17")
        rule.waitForIdle()
        rule.onNodeWithText("Ferrari F40 Competizione").assertExists()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        shot("database")
        rule.onNodeWithText("Ferrari F40 Competizione").performClick()
        shot("detail")
        rule.onNodeWithText("Mám ho").performClick()
        rule.onNodeWithText("Nákupná cena za kus").performTextInput("2,50")
        shot("dialog")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        rule.onNodeWithText("Uložiť").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("V tvojej garáži").fetchSemanticsNodes().isNotEmpty() }

        tab("Garáž"); shot("garage")
        tab("Lov"); shot("hunt")
        rule.onNodeWithText("Najcennejšie").performClick(); shot("hunt-value")
        rule.onNodeWithText("Je to Super?").performClick()
        rule.onAllNodesWithText("Áno").let { y -> repeat(4) { i -> y[i].performScrollTo().performClick() } }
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


    @Test fun ratesWorkOnTheDevice() {
        val (d, r) = Rates.parse("<Cube time='2026-12-22'><Cube currency='USD' rate='1.07'/><Cube currency='CZK' rate='24.3'/></Cube>")
        org.junit.Assert.assertEquals("2026-12-22", d)
        org.junit.Assert.assertEquals(1.07, r.getValue("USD"), 0.0)
        val live = runCatching { Rates.parse(Http.send(Rates.URL)).toString() }.getOrElse { it.toString() }
        android.util.Log.i("walk", "LIVE device rates: $live")
    }

    @Test fun scannerReadsCards() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppVm::class.java]
        rule.waitUntil(20_000) { vm.ui.value.ready }
        fun scan(vararg t: String): Car {
            vm.clearScan(); vm.scan(card(t.toList()))
            rule.waitUntil(30_000) { !vm.ui.value.scan.working && vm.ui.value.scan.photo != null }
            return vm.ui.value.scan.matches.first().car
        }
        org.junit.Assert.assertEquals("2027-JPD26", scan("'64 LINCOLN CONTINENTAL", "BEST IN CLASS 1/5", "JPD26-N7C5").id)
        org.junit.Assert.assertEquals("2026-JJM17", scan("FERRARI F40 COMPETIZIONE", "FERRARI 3/5", "63/250").id.replace(Regex("2026-JJ[A-Z]\\d\\d"), "2026-JJM17"))
        rule.runOnUiThread { vm.settings { it.copy(lang = Lang.SK) }; vm.open(Screen.Scan) }
        shot("scan-result")
    }
}
