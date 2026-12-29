package studio.apps.calls

import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@Suppress("MagicNumber") // The lines by their number.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class KeptCallShotsTest {
    private val said =
        listOf(
            "Did you try the window?" to false,
            "It's shut. Everything is shut." to true,
            "Then it has to be Wim. He has my spare key since the flood." to false,
            "He never picks up." to true,
            "He does, for people he likes." to false,
            "Be nice to him. He counts how often it rings." to false,
        )
    private val lines = said.mapIndexed { index, (text, mine) -> KeptLine(index, text, mine, index * STEP_SEC) }
    private val marks = mapOf(0 to Mark.None, 1 to Mark.None, 2 to Mark.Mine, 3 to Mark.None, 4 to Mark.Story)

    @Test
    fun tonight() = shot("kept-call", ShotConfig.PhoneTall, marks + (LAST to Mark.None))

    @Test
    fun anotherNight() = shot("kept-call-old", ShotConfig.PhoneTall, emptyMap())

    @Test
    fun largeWordsOnASmallPhone() =
        shot("kept-call-large", ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT), marks, full = true)

    private fun shot(
        name: String,
        config: ShotConfig,
        marks: Map<Int, Mark>,
        full: Boolean = false,
    ) = Shot.capture(name, config) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            StudioTheme(dark = config.dark, reduceMotion = true) {
                val page = KeptPage("Orla", listOf("Recording · 0:52", "3 Nov 2030 · 00:54"), lines, marks, full)
                keptCall(page, at = 2, {}) {}
            }
        }
    }

    private companion object {
        const val STEP_SEC = 9
        const val LAST = 5
    }
}
