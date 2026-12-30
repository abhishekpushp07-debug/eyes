package studio.ui.phone.envelope

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EnvelopeShotsTest {
    @Test
    fun hisSentenceLiesOverIt() = look("open", Seal.OPEN)

    @Test
    fun foldedOnceAfterATurn() = look("turning", TURNING)

    @Test
    fun after200Milliseconds() = look("folded", FOLDED)

    @Test
    fun after400Milliseconds() = look("shut", SHUT)

    @Test
    fun after600Milliseconds() = look("closed", Seal.CLOSED)

    @Test
    fun withReducedMotionOnlyTheStillsAreShown() {
        val seen = List(Seal.MS.inc()) { Seal.still(it.toFloat() / Seal.MS) }.distinct()
        assertEquals(listOf(Seal.OPEN, FOLDED, SHUT, Seal.CLOSED), seen)
    }

    private fun look(
        name: String,
        at: Float,
    ) {
        Shot.matrix(
            "envelope-$name",
            scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT),
            devices = listOf(ShotConfig.PhoneSmall),
        ) {
            val page = Modifier.fillMaxSize().background(Studio.colors.surface0)
            Box(page.padding(Studio.dimens.space24), Alignment.BottomCenter) {
                Envelope("Day 4", { at }, words = "It was Tarn, and he had the second key all along.")
            }
        }
    }

    private companion object {
        const val NORMAL = 1f
        const val TURNING = 0.22f
        const val THIRDS = 3
        const val FOLDED = NORMAL / THIRDS
        const val SHUT = FOLDED + FOLDED
    }
}
