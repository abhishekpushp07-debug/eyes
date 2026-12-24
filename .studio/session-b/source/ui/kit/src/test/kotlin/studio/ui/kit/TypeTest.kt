package studio.ui.kit

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import org.junit.Test
import studio.ui.kit.tokens.TypeTokens
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class TypeTest {
    @Test
    fun systemFamiliesHaveExplicitLineHeightsAtEverySize() {
        for (scale in listOf(STANDARD, LARGE, ACCESSIBLE)) {
            with(TypeTokens.atScale(scale)) {
                for (style in listOf(title, header, body, bodySmall, meta, label, mono, narration)) {
                    assertTrue(style.lineHeight.isSpecified && style.lineHeight > style.fontSize)
                }
                assertEquals(FontFamily.SansSerif, body.fontFamily)
                assertEquals(FontFamily.Monospace, mono.fontFamily)
                assertEquals(FontFamily.Serif, narration.fontFamily)
            }
        }
        assertSame(TypeTokens.Default, TypeTokens.atScale(STANDARD))
        assertEquals(BODY.sp, TypeTokens.Default.body.fontSize)
        assertEquals(META.sp, TypeTokens.Default.meta.fontSize)
        assertEquals(ENLARGED.sp, TypeTokens.atScale(ACCESSIBLE).body.fontSize)
    }

    private companion object {
        const val STANDARD = 1f
        const val LARGE = 1.3f
        const val ACCESSIBLE = 1.5f
        const val BODY = 16
        const val META = 11
        const val ENLARGED = 24
    }
}
