package studio.apps.chat

import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.ForwardTarget
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoiceRate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ForwardCardTest {
    @Test
    fun titleAndWaveformSnapshotsRetainTheirOwnValues() {
        val names = mutableListOf("Original")
        val source = mutableListOf(PEAK)
        val forward = ForwardCard.Items(names)
        val note = VoiceNote(false, true, VoiceRate.NORMAL, source)
        names.clear()
        source.clear()
        assertEquals("Original", forward.titles.single())
        assertEquals(PEAK, note.bars.single())
    }

    private val target = ForwardTarget("example", FIRST)
    private val bundle = ForwardCard.Bundle("Group", TOTAL, target)

    @Test
    fun hiddenAndUnboundSourcesDoNotEvaluateOrNavigate() {
        val hidden = bundle.visible(false) { error("hidden text") }
        assertNull(hidden.target)
        assertTrue(hidden.lines.isEmpty())
        assertNull(bundle.copy(source = null).visible(true) { error("missing") }.target)
    }

    @Test
    fun readsOnlyTwoVisibleLinesAndPreservesTheRangeOrLatestTarget() {
        val visible =
            bundle.visible(true) {
                sequence {
                    yield("one\ntwo")
                    error("read beyond visible lines")
                }
            }
        assertEquals(listOf("one", "two"), visible.lines)
        assertEquals(target, visible.target)
        val latest = target.copy(firstSeq = null)
        assertEquals(latest, bundle.copy(source = latest).visible(true) { emptySequence() }.target)
    }

    private companion object {
        const val PEAK = 1f
        const val FIRST = 12L
        const val TOTAL = 14
    }
}
