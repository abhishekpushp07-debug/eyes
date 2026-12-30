@file:Suppress("MagicNumber") // Pixels, and places counted by hand.

package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.NONE
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.testkit.ShotConfig
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the eye finds in the row of proofs, as text and as place. A picture lets a ring of a hundred pixels pass. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChainRowSeenTest {
    @Test
    fun theClaimAndEveryProofStandThereInWords() {
        val seen = mutableListOf<String>()
        row(TWO, seen = seen) {
            assertTrue(seen.containsAll(listOf(lines[CLAIM - ONE].words, words("hearing.chain.place"))), "$seen")
            seen.clear()
            proofs.forEach(chain::lay)
            val _ = screen.nodes()
            val written = proofs.flatMap { listOf(it.title, it.words) }
            assertEquals(written, seen.filter { it in written }.distinct())
        }
    }

    @Test
    fun theRingIsWholeUntilTwoOfThemAreOneVoice() =
        row(THREE) {
            (proofs + proofs.first()).forEach(chain::lay)
            val (first, second, third) = slips()
            assertTrue(joined(first, second) && joined(second, third))
            val gap = second.left - first.right
            chain.part(ONE, TWO)
            val parted = slips()
            assertEquals(listOf(gap - PART, gap + PART + PART), gaps(parted), "Only what is one voice comes apart")
            assertTrue(joined(parted[0], parted[1]) && !joined(parted[1], parted[2]))
            chain.takeOut(ONE)
            assertEquals(listOf(gap, gap), gaps(slips()))
            assertTrue(joined(first, second) && joined(second, third))
        }

    /** It opens before his eyes. Whoever wants nothing to move finds it open. */
    @Test
    fun aJoinOpensInItsTime() {
        for (still in listOf(false, true)) {
            row(TWO, still = still) {
                proofs.forEach(chain::lay)
                val gap = gaps(slips()).single()
                chain.part(NONE, ONE)
                val seen = List(FRAMES) { gaps(slips(FRAME)).single() - gap }
                assertEquals(PART + PART, seen.last())
                assertEquals(still, seen.filter { it > 0f }.all { it == PART + PART }, "$seen")
            }
        }
    }

    /** The voice sits in the first and the last. Both joins are open, and the one between steps back. */
    @Test
    fun theOneBetweenThemIsNotMeant() =
        row(THREE) {
            (proofs + proofs.first()).forEach(chain::lay)
            val gap = gaps(slips()).first()
            chain.part(NONE, TWO)
            val parted = slips()
            assertEquals(listOf(gap + PART, gap + PART), gaps(parted))
            val light = parted.map { screen.picture().bright(it.right.toInt() - INSIDE, it.bottom.toInt() - INSIDE) }
            assertTrue(light[NONE] == light[TWO] && light[ONE] < light[NONE] / 2, "$light")
        }

    /** Large letters need wide slips, so the last one lies beyond the edge. It can be pulled in. */
    @Test
    fun withLargeLettersEveryPlaceIsReached() =
        row(THREE, large = true) {
            fun last() = screen.nodes().single { it.description.startsWith("Proof 3 ") }
            assertTrue(last().cut())
            val pull =
                screen.nodes().single {
                    it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null &&
                        it.boundsInRoot.overlaps(last().boundsInRoot)
                }
            assertEquals(true, pull.config[SemanticsActions.ScrollBy].action?.invoke(FAR, 0f))
            screen.advance(SETTLE)
            assertTrue(!last().cut())
        }

    private class Row(
        val screen: SpokenScreen,
        val chain: Chain,
    ) {
        fun slips(ms: Long = SETTLE): List<Rect> {
            screen.advance(ms)
            return screen.initialNodes().filter { it.description.startsWith("Proof ") }.map { it.boundsInRoot }
        }

        fun gaps(slips: List<Rect>) = slips.zipWithNext { one, next -> next.left - one.right }

        /** Whether the metal goes through the middle between two slips. */
        fun joined(
            one: Rect,
            next: Rect,
        ): Boolean {
            val picture = screen.picture()
            val x = ((one.right + next.left) / 2).roundToInt()
            val wood = picture.bright(x, one.top.toInt() + 1)
            return (one.top.toInt() until one.bottom.toInt()).any { picture.bright(x, it) > wood + METAL }
        }
    }

    private fun row(
        places: Int,
        large: Boolean = false,
        still: Boolean = true,
        seen: MutableList<String> = mutableListOf(),
        play: Row.() -> Unit,
    ) {
        val row = Chain(places)
        val state =
            HearingState(lines.size).apply {
                table.has(papers)
                pen.stopped = true
                chain = row
            }
        val sheet = RecordSheet(TITLE, lines.toPersistentList(), asked = CLAIM)
        spokenScreen({
            StudioTheme(dark = false, reduceMotion = still) {
                hearingDesk {
                    CompositionLocalProvider(LocalTextLayoutAudit provides { seen += it.layoutInput.text.text }) {
                        smallPhone(if (large) ShotConfig.ACCESSIBLE_FONT else 1f) {
                            hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}))
                        }
                    }
                }
            }
        }) {
            val _ = nodes()
            Row(this, row).play()
        }
    }

    private companion object {
        const val TWO = 2
        const val THREE = 3
        const val CLAIM = 3
        const val PART = 4f
        const val INSIDE = 6
        const val METAL = 0.05f
        const val FAR = 600f
        const val SETTLE = 400L
        const val FRAME = 16L
        const val FRAMES = 16
        val proofs =
            listOf(
                ChainLink("Gate book, page forty", "21:12 · in, one van", "book", ONE),
                ChainLink("Weighbridge ticket", "One van, 21:12", "ticket"),
            )

        fun SemanticsNode.cut() = boundsInRoot.width < size.width

        fun Bitmap.bright(
            x: Int,
            y: Int,
        ): Float = Color(getPixel(x, y)).luminance()
    }
}
