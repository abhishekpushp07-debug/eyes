package studio.ui.phone

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.shell.HomeApp
import studio.ui.phone.shell.HomeLayout
import studio.ui.phone.shell.IconContent
import studio.ui.phone.shell.homeScreen
import studio.ui.phone.shell.tileTints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Badge counts are explicit visual state samples.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HomeShotsTest {
    @Test
    fun launcherGlyphsRemainDistinctInBothPalettes() {
        for (colors in listOf(ColorTokens.Light, ColorTokens.Dark)) {
            val tints = colors.tileTints()
            assertEquals(tints.size, tints.distinct().size)
            val glyph = colors.onAccent.luminance()
            for (ink in tints) {
                val tile = ink.luminance()
                val ratio = (maxOf(tile, glyph) + 0.05f) / (minOf(tile, glyph) + 0.05f)
                assertTrue(ratio >= 4.5f)
            }
        }
    }

    @Test
    fun onlyTheChangedBadgeRecomposes() {
        val app = HomeApp(AppId("alpha"), "One", null, dock = false)
        val missing = app.copy(id = AppId("missing"))
        val dock = app.copy(id = AppId("beta"), dock = true)
        val unread = mutableStateOf(3)
        val badgeDraws = mutableListOf<Int>()
        var iconDraws = 0
        val first = IconContent(unread, Color.Black) { SideEffect { iconDraws++ } }
        val second = IconContent(mutableStateOf(0), Color.Gray) { SideEffect { iconDraws++ } }
        val layout = HomeLayout(listOf(missing, app, dock), mapOf(app.id to first, dock.id to second))
        assertEquals(
            app,
            layout.grid
                .single()
                .single()
                .first,
        )
        assertEquals(
            dock,
            layout.dock
                .single()
                .single()
                .first,
        )
        withShell({
            homeScreen(layout, TextStyle.Default, {}, {}) { count -> SideEffect { badgeDraws.add(count) } }
        }) { view ->
            unread.value = 12
            view.settleShell()
            assertEquals(listOf(3, 12), badgeDraws)
            assertEquals(2, iconDraws)
        }
    }
}
