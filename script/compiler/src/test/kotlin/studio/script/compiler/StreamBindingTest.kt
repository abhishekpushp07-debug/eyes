package studio.script.compiler

import studio.kernel.AppId
import studio.kernel.Outcome
import studio.script.compiler.bind.StreamBinding
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.streamKeys
import studio.script.model.StreamDef
import studio.script.model.ir.Op
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind
import studio.script.model.ir.StreamEffect
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
internal class StreamBindingTest {
    private val lines = FeedFixture(ROOM).first

    private fun read(
        toml: String,
        words: StreamWords = StreamWords(),
    ): Outcome<List<StreamDef>> = StreamBinding(lines, words).read(FeedFixture.blocks(toml, streamKeys))

    private fun block(vararg more: String) = "\n[[stream]]\napp = \"beam\"\n$OPEN\n${more.joinToString("\n")}"

    private fun kinds(
        toml: String,
        words: StreamWords = StreamWords(),
    ): List<StreamCueKind> {
        val result = read(toml, words)
        return assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString()).single().cues.map { it.kind }
    }

    private fun refused(toml: String): String {
        val problem = read(toml).problemsOrEmpty().single()
        assertEquals("e1.bind.toml" to 2, assertNotNull(problem.ref).let { it.file to it.line })
        return problem.message
    }

    private fun line(text: String): Int = lines.pack.ops.indexOfFirst { it !is Op.Enter && text in it.toString() }

    @Test
    fun theExampleOfTheGuideOpensCountsShowsAndEnds() {
        val guide = Fixtures.read("docs/bindings.md").substringAfter("## Broadcast").substringAfter("```toml\n")
        val stream = assertNotNull(read(guide.substringBefore("```")).getOrNull()).single()
        val caption = line("holds up a key")
        val expected =
            listOf(
                StreamCue(line("is live"), StreamCueKind.Open),
                StreamCue(line("is live"), StreamCueKind.Count),
                StreamCue(caption, StreamCueKind.Caption),
                StreamCue(caption, StreamCueKind.Reaction),
                StreamCue(line("The lamp goes out"), StreamCueKind.Effect, StreamEffect.LightsDown),
                StreamCue(line("has ended"), StreamCueKind.End),
            )
        assertEquals(StreamDef("beam/e1-3", AppId("beam"), expected), stream)
        assertEquals(emptyList(), stream.problems(lines.pack.ops))
    }

    @Test
    fun aNumberCountsOnlyInFrontOfTheTitlesWordForViewers() {
        val open = listOf(StreamCueKind.Open)
        assertEquals(
            open + StreamCueKind.Caption,
            kinds(block("captions = ['event(\"Room 12 is watched\")']")).minus(COUNT),
        )
        assertEquals(open, kinds(block(), StreamWords(viewers = "zuschauer")))
        val both = kinds(block("captions = ['event(\"Now 1,02,400 watching\")']"))
        assertEquals(2, both.count { it == COUNT })
    }

    @Test
    fun symbolsAreAReactionOnlyWhenTheChatSaysThem() {
        val sign = "captions = ['event(\"A sign over\")']"
        assertEquals(listOf(StreamCueKind.Open, COUNT, StreamCueKind.Caption), kinds(block(sign)))
        val words = "captions = ['event(\"The chat reads\")']"
        assertEquals(listOf(StreamCueKind.Open, COUNT, StreamCueKind.Caption), kinds(block(words)))
        assertEquals(0, kinds(block(KEY), StreamWords(chat = "room")).count { it == StreamCueKind.Reaction })
    }

    @Test
    fun aMessageIsNoCaption() {
        val message = refused(block("captions = ['message(bruno, \"Is that\")']"))
        assertContains(message, "Line 8 cannot be a caption")
        assertContains(message, "What people write in the room are messages")
    }

    @Test
    fun onlyThreeThingsHappenToThePicture() {
        val message = refused(block("effects = [{ at = 'event(\"The lamp goes out\")', show = \"strobe\" }]"))
        assertContains(message, "'strobe' is nothing a broadcast can do. Choose one of lights-down, white-out, cut")
    }

    @Test
    fun aBroadcastOpensWithANoticeOfItsAppAndKeepsItsLinesInside() {
        val bell = refused("\n[[stream]]\napp = \"beam\"\nopen = 'event(\"A bell\")'")
        assertContains(bell, "Line 2 is not a notice of Beam")
        assertContains(refused("\n[[stream]]\napp = \"board\"\n$OPEN"), "no app 'board' with kind = \"stream\"")
        val early = refused(block("captions = ['event(\"A bell\")']"))
        assertContains(early, "Line 2 is outside the broadcast, which opens on line 3")
        val late = refused(block("captions = ['event(\"Now 1\")']", "end = 'event(\"The lamp goes out\")'"))
        assertContains(late, "ends on line 9")
    }

    private companion object {
        val COUNT = StreamCueKind.Count
        const val OPEN = "open = 'event(\"23:10 · Beam · Ines is live\")'"
        const val KEY = "captions = ['event(\"Ines holds up a key\")']"
        const val ROOM = """
            * A bell rings below.
            * 23:10 · Beam · Ines is live · 61,204 watching
            * Ines holds up a key. The chat fills with "🔑🔑 🔥". She smiles.
            * A sign over the door reads "★★★".
            * The chat reads "Open it".
            @ Bruno
            23:12 Bruno: Is that yours?
            * The lamp goes out.
            * Now 1,02,400 watching.
            * Room 12 is watched by 40 cameras.
            * Beam · The broadcast has ended.
        """
    }
}
