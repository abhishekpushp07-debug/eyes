package studio.script.model

import studio.kernel.AppId
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind
import studio.script.model.ir.StreamEffect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class StreamsModelTest {
    private val ops = List(7) { Op.Hold(1) }
    private val stream =
        StreamDef(
            "gala",
            AppId("pond"),
            StreamCueKind.entries.mapIndexed { index, kind ->
                StreamCue(index, kind, StreamEffect.LightsDown.takeIf { kind == StreamCueKind.Effect })
            },
        )

    @Test
    fun aBroadcastOfSixCuesComesBackEqual() {
        val table = StreamTable(listOf(stream))
        assertEquals(table, StreamTable.TABLE.decode(StreamTable.TABLE.encode(table)))
        assertTrue(stream.problems(ops).isEmpty())
    }

    @Test
    fun theFirstLineMayOpenAndOneLineMayBringTwoCues() {
        val both = listOf(StreamCue(0, StreamCueKind.Open), StreamCue(0, StreamCueKind.Caption))
        assertTrue(stream.copy(cues = both).problems(ops).isEmpty())
    }

    @Test
    fun aCueThatCannotStandIsRefused() {
        fun only(cues: List<StreamCue>) =
            stream
                .copy(cues = cues)
                .problems(ops)
                .single()
                .message
        assertTrue("outside the episode" in only(stream.cues + StreamCue(7, StreamCueKind.Caption)))
        assertTrue("open once" in only(stream.cues.drop(1)))
        assertTrue("open once" in only(stream.cues + StreamCue(6, StreamCueKind.Open)))
        assertTrue("runs backwards" in only(stream.cues + StreamCue(2, StreamCueKind.Caption)))
        assertTrue("an effect cue names" in only(stream.cues + StreamCue(6, StreamCueKind.Effect)))
    }
}
