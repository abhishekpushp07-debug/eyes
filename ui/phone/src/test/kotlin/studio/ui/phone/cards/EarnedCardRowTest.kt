package studio.ui.phone.cards

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class EarnedCardRowTest {
    private val colors = ColorTokens.Light

    @Test
    fun aStaticRowDoesNotWaitForAController() {
        checkRow(null, reduced = false)
    }

    @Test
    fun onlyAnAnimatedAwardWaitsForItsClaimAndBothModesDeliverTheCuesOnce() {
        for (reduced in listOf(true, false)) {
            withPlayback { clock ->
                val actor = clock.director
                clock.advance(START_MS)
                val cues = mutableListOf<String>()
                val owner = CardReveals(actor, listOf(chat), cues::add)
                val notices = actor.state.value.director.notices
                actor.intent(Intent.Unlock(notices.first()))
                clock.advanceUntilIdle()
                checkRow(owner, reduced)
                assertEquals(listOf("ui.card", "confirm"), cues)
            }
        }
    }

    private fun checkRow(
        owner: CardReveals?,
        reduced: Boolean,
    ) {
        val mounted = mutableStateOf(false)
        withShell({
            StudioTheme(dark = false, reduceMotion = reduced) {
                Box(Modifier.fillMaxSize().background(colors.surface0)) {
                    CompositionLocalProvider(LocalCardReveals provides owner) {
                        if (mounted.value) EarnedCardRow(chat.id, series, AWARD, "A", "Reward")
                    }
                }
            }
        }) { view ->
            mounted.value = true
            view.settleShell(FIRST_FRAME)
            val first = if (owner == null || reduced) colors.paper else colors.surface0
            assertEquals(first.toArgb(), view.topInset())
            view.settleShell(AFTER_FLIP)
            assertEquals(colors.paper.toArgb(), view.topInset())
        }
    }

    private fun ComposeView.topInset(): Int {
        shellNodes()
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            draw(Canvas(frame))
            frame.getPixel(width / CENTER_DIVISOR, INSIDE_PADDING)
        } finally {
            frame.recycle()
        }
    }

    private companion object {
        const val FIRST_FRAME = 1
        const val AFTER_FLIP = 24
        const val CENTER_DIVISOR = 2
        const val INSIDE_PADDING = 4
    }
}
