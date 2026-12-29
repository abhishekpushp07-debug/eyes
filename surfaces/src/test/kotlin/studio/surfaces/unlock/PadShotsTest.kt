package studio.surfaces.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.LockPad
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Keys of a pad and dots of a grid.
class PadShotsTest {
    private val worn = PadFace(LockPad(LockPad.Kind.DIGITS, 6, listOf(1, 1, 4, 7, 0)), minutes = 10)
    private val drawn = PadFace(LockPad(LockPad.Kind.PATTERN, 5, listOf(1, 4, 7, 8, 9)), minutes = 10)
    private val clean = PadFace(LockPad(LockPad.Kind.DIGITS, 4, emptyList()), minutes = 1)

    private fun digits(
        length: Int,
        vararg keys: Int,
    ) = keys.fold(PadState(pattern = false, length = length), PadState::press)

    private fun pattern(vararg dots: Int) =
        dots.fold(PadState(pattern = true, length = LockPad.SHORTEST), PadState::press)

    @Test
    fun matrix() {
        val shots =
            mapOf(
                "worn" to (worn to digits(6, 1, 9)),
                "known" to
                    (
                        clean to
                            digits(
                                4,
                                1,
                                2,
                                3,
                                4,
                            ).refuse("1234").let { digits(4, 1, 2, 3, 4).copy(refused = it.refused).decided() }
                    ),
                "drawn" to (drawn to pattern(1, 4, 7, 8)),
                "short" to (drawn to pattern(1, 4).decided()),
            )
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) for ((name, shot) in shots) capture(name, look, shot.first, shot.second)
    }

    private fun capture(
        name: String,
        look: ShotConfig,
        face: PadFace,
        state: PadState,
    ) = Shot.capture("unlock-$name", look) {
        StudioTheme(dark = look.dark, reduceMotion = true) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    unlockPad(face, state, {}, {}, Modifier.fillMaxSize())
                }
            }
        }
    }
}
