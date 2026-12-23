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

/** Opens every screen in both languages and keeps a picture of each. */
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
