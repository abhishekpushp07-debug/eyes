package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import studio.kernel.AppId
import studio.script.compiler.bind.Stated
import studio.script.compiler.bind.StreamItem
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindStream
import studio.script.compiler.sem.EventKinds
import studio.script.model.AppDef
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCueKind
import studio.script.model.ir.SysEvent

class StreamQuotesTest {
    private val words = StreamWords("viewers", "chat")
    private val app = AppDef(AppId("a"), "stream", "Demo")
    private val notice = Op.Sys(SysEvent(EventKinds.APP_NOTICE, mapOf("app" to app.label, "text" to "1 viewers")))
    private val outside = "\"chat \"★\" other\""

    private fun bind(vararg beats: String) = bindStream(
        "s", app.id, listOf(app), listOf(notice, Op.Narrate(beats.toList())), words, 0, setOf(1), emptyMap()
    ).getOrThrow().cues.map { it.kind }

    @Test fun noReactionBetweenSeparateQuotes() {
        assertEquals(listOf(StreamCueKind.Open, StreamCueKind.Count, StreamCueKind.Caption), bind(outside))
    }

    @Test fun validPairAfterProseKeepsItsBeat() {
        val beats = listOf("First", "$outside chat: \"∞\"")
        assertEquals(Stated(1, "∞"), words.reaction(StreamItem.Narration(beats)))
        assertEquals(StreamCueKind.Reaction, bind(*beats.toTypedArray()).last())
    }

    @Test fun invalidPairCannotHideTheNextField() {
        val beat = "\"chat \"chat \"☆\""
        assertEquals(Stated(0, "☆"), words.reaction(StreamItem.Narration(listOf(beat))))
    }

    @Test fun twoGenuinePairsStillFail() {
        assertFailsWith<IllegalArgumentException> { bind("\"Aside\" chat \"★\" chat \"☆\"") }
    }
}
