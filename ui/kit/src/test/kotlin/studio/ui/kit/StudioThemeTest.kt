package studio.ui.kit

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.sp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StudioThemeTest {
    @Test
    fun profileAndHostLexiconAreScopedToTheActivePhone() {
        val profile = PhoneProfile(tokens = mapOf("accent" to "#6EC5BC", "bubbleOut" to "#155358"))
        val lexicon = Lexicon(mapOf("send" to "Send"))
        val custom = ColorTokens.Light.copy(accent = Color(ACCENT), bubbleOut = Color(OUTGOING))
        var observed = false
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val view = ComposeView(activity)
            activity.setContentView(view)
            view.setContent {
                assertSame(ColorTokens.Dark, Studio.colors)
                CompositionLocalProvider(LocalStudioLexicon provides lexicon) {
                    StudioTheme(profile, dark = false, textScale = LARGE, reduceMotion = true) {
                        assertEquals(custom, Studio.colors)
                        assertSame(profile, Studio.profile)
                        assertSame(lexicon, Studio.lexicon)
                        assertTrue(Studio.reduceMotion && !Studio.dark)
                        assertEquals(BODY.sp, Studio.type.body.fontSize)
                        observed = true
                    }
                }
                assertSame(ColorTokens.Dark, Studio.colors)
                val outside = Studio.lexicon.snapshot()
                assertEquals(Words.of(null).snapshot(), outside, "a page outside a title has the words of every phase")
                assertTrue(outside.entries.containsAll(Lexicons.defaults.snapshot().entries))
                assertTrue(!Studio.reduceMotion && Studio.dark)
            }
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertTrue(observed)
    }

    private companion object {
        const val ACCENT = 0xFF6EC5BCL
        const val OUTGOING = 0xFF155358L
        const val BODY = 24
        const val LARGE = 1.5f
    }
}
