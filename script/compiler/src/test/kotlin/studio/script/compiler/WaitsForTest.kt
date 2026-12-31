package studio.script.compiler

import org.junit.Test
import studio.kernel.SourceRef
import studio.script.compiler.check.open
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What the writer says in the evening about things nobody has built, and what a release waits for. The story has three of
 * them, two of one kind.
 */
@Suppress("MagicNumber") // One row leaves one thing open.
internal class WaitsForTest : WaitsForSample() {
    @Test
    fun whatNobodyBuiltIsNamedOnceTonightAndStopsARelease() {
        val way = "a paper to sign or to refuse. It plays as plain text"
        val van = "prompt RADAR. It plays as plain text"
        val quiet = "Only a release waits for it. Quiet until then: met = \"later\" in book/needs.toml"
        assertEquals(
            listOf(
                "e1.story:4: Phase 70 brings this: $way, at 1 more place too. $quiet",
                "e1.story:13: Nobody builds this yet: $van. $quiet",
            ),
            told(null),
        )
        assertEquals(
            listOf(
                "STOP e1.story:4: Phase 70 brings this: $way. $FOR_GOOD",
                "STOP e1.story:10: Phase 70 brings this: $way. $FOR_GOOD",
                "STOP e1.story:13: Nobody builds this yet: $van. $FOR_GOOD",
            ),
            told(null, true),
        )
    }

    /** The phase is here and nobody has bound the question, so the player reads a list where he should search. */
    @Test
    fun aBeatThatNobodyBoundStopsAReleaseAtItsLine() {
        val list = "Nothing says yet how this plays: search the phone. It plays as plain text"
        val tonight = "e1.story:4: $list. Only a release waits for it. Write its binding."
        assertEquals(listOf(tonight), told(null, story = search()))
        val stop = "$list. Write its binding. $FOR_GOOD"
        assertEquals(listOf("STOP e1.story:4: $stop"), told(null, true, search()))
        assertEquals(emptyList(), told(null, true, search(bind = WHERE)))
        // A note says more than the question it stands above, and one binding mends both. So only the note is named.
        val note = "# HOW: search \"key\"\n"
        val how =
            stop
                .replace("search the phone", "an answer by searching")
                .replace("Write its binding.", "Write its binding: tool = \"search\" in its [[choice]], with targets.")
        assertEquals(listOf("STOP e1.story:4: $how"), told(null, true, search(note)))
        assertEquals(emptyList(), told(null, true, search(note, WHERE)))
        // A block that names the tool alone is not enough: there is nothing to find.
        val begun = stop.replace("Write its binding.", NO_TARGETS)
        assertEquals(listOf("STOP e1.story:5: $begun"), told(null, true, search(note, FIND)))
        // One row without `what` speaks of everything on its line.
        val all = "[[need]]\nat = \"e1 FIND\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(all, true, search(note)))
        assertEquals(emptyList(), told(all, true, search()))
        val done = "book/needs.toml:1: This plays by now, and nothing is missing. Take the row out"
        val word = "what = \"a question on a card\"\nmet = \"text\"\n$SIGNED"
        assertEquals(listOf(done), told("[[need]]\n$word", true).filterNot { "e1.story" in it })
    }

    /** Nothing on the phone answers to it, and ActionCheck says so. Two rules must not tell the writer of one thing. */
    @Test
    fun anActionWithNothingToTouchIsLeftToItsOwnRule() {
        val story = SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$DESK").bind(FIRST, ACT)
        for (release in listOf(false, true)) assertEquals(emptyList(), told(null, release, story))
    }

    /** The question is bound and well. Only the notes above it wait, and the row for the line is about them. */
    @Test
    fun aRowForAWholeLineLeavesAloneWhatPlays() {
        val notes = "# DRAFT: D01\n# TICKS: one\n"
        val later = "[[need]]\nat = \"e1 FIND\"\nmet = \"later\"\n"
        assertEquals(emptyList(), told(later, story = search(notes, WHERE)))
        val stops = told(later, true, search(notes, WHERE)).map { it.substringBefore(": Phase") }
        assertEquals(listOf("STOP e1.story:4", "STOP e1.story:5"), stops)
        // The other way round the first row takes one thing of the line, and the second one the rest.
        val one = "[[need]]\nat = \"e1 FIND\"\nwhat = \"a draft kept on one phone\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(one + later, story = search(notes, WHERE)))
        assertEquals(1, told(one + later, true, search(notes, WHERE)).size)
    }

    /** Whoever follows the advice hears no more of it tonight, and knows how to go out before the phase. */
    @Test
    fun aBindingThatComesTooEarlyIsToldHowToWaitAndHowToGo() {
        val question = "? SEND · How does the first word go out?\n- [ok] By phone => Yes.\n- [ok] To the face => Yes."
        val tool = "SEND=\"channel\"" to "SEND=\"plea\""

        fun plea(binding: String) =
            SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$question")
                .bind(FIRST, binding)
                .tools(tool.first, tool.second)
        val bound = "${QUESTION.trimIndent()}\n${WAYS.trimIndent()}"
        val row = "[[need]]\nwhat = \"a paper to sign or to refuse\"\nmet = "
        val tonight = told(null, story = plea(bound)).single()
        assertContains(tonight, "Quiet until then: met = \"binding\" in book/needs.toml")
        assertEquals(emptyList(), told("$row\"binding\"\n", story = plea(bound)))
        assertContains(told(null, true, plea(bound)).single(), "take it out and write met = \"text\"")
        assertEquals(emptyList(), told("$row\"text\"\n$SIGNED", true, plea("")))
    }

    /** The page of the intake counts places, and only those about which nobody has said anything yet. */
    @Test
    fun whatIsUnboundIsListedAtEveryPlaceThatNobodyHasDecided() {
        val again = "\n? FIND · Who has it?\n- [ok] Rask => Yes.\n- [x] Runa => No."
        val three = "$LOST$again${again.replace("Who has", "Where is")}\n# DRAFT: D01\n06:06 Tove: Later"
        val story =
            SmallTitle("@ Tove\n06:05 Tove: The key is gone\n$three")
                .tools("tools = { ", "tools = { FIND=\"search\", ")
        val row = "[[need]]\nat = \"e1 FIND · Who has\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(row, story = story).filter { it.startsWith("book/") })
        val source = assertNotNull(ManifestReader.read(story.source.titleDir).getOrNull())
        assertEquals(listOf(4, 10), assertNotNull(Emitter.look(source).getOrNull()).unbound.map { it.ref.line })
    }

    /** A call has the whole phone and plays. The app in which he looks it up afterwards is another thing. */
    @Test
    fun aCallOnTheLineWaitsForNothing() {
        val call = "* 06:06 · Incoming voice call · Tove\n@ CALL · Tove\n06:06 Tove: Come home.\n"
        val lines = "@ Tove\n06:05 Tove: The key is gone\n$call* Voice call ended · Tove · 0 min 20 sec"
        assertEquals(emptyList(), told(null, true, SmallTitle(lines)))
    }

    /** A question that runs out does so on the phone, so nobody may read that it plays as plain text (AUDIT-5, reach-4). */
    @Test
    fun whatIsBoundAndPlaysIsNotWarnedOf() {
        val notes = "# FUSE: 8\n# IF NO ANSWER: 2\n"
        val runs = WHERE.replace(FIND, "${FIND}resolve = \"commit\"\ndeadline = 8\n") + "onTimeout = true\n"
        val row = "[[need]]\nat = \"e1 FIND\"\nmet = \"binding\"\n"
        for (rows in listOf(null, row)) assertEquals(emptyList(), told(rows, true, search(notes, runs)), "$rows")
        // Only searched and never timed: then both notes are open, and each says what to type.
        val says = told(null, true, search(notes, WHERE))
        assertEquals(listOf(4, 5), says.map { it.substringAfter("e1.story:").substringBefore(':').toInt() })
        assertContains(says.first(), "Write its binding: deadline = 12 in its [[choice]], and onTimeout = true in the")
        assertContains(
            says.last(),
            "Write its binding: onTimeout = true in the [[choice.option]] that silence is, with a deadline",
        )
    }

    /** What a crew sets to `ready` must be able to be ready: some notes have no binding that anybody could write. */
    @Test
    fun aNoteWaitsForABindingOnlyWhenThereIsOne() {
        fun open(
            name: String,
            state: NeedState = NeedState.Ready,
        ) = Need(NeedKind.NOTE, name, FIRST, SourceRef("e1.story", FIRST), state, false).open(emptySet())
        val alone = Abilities.rows.filter { it.kind == NeedKind.NOTE && !open(it.name) }.map { it.name }
        assertEquals(listOf("draft", "seen", "ticks"), alone)
        assertTrue(alone.all { open(it, NeedState.Planned(LATER)) })
    }
}
