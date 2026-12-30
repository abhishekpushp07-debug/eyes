package studio.script.compiler

import org.junit.Test
import studio.kernel.SourceRef
import studio.script.compiler.check.open
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Need
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import kotlin.test.assertEquals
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
        val how = stop.replace("search the phone", "an answer by searching")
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

    /** The question is bound and well. Only the note above it waits, and the row for the line is about that. */
    @Test
    fun aRowForAWholeLineLeavesAloneWhatPlays() {
        val fuse = "# FUSE: 8\n# IF NO ANSWER: 2\n"
        val later = "[[need]]\nat = \"e1 FIND\"\nmet = \"later\"\n"
        assertEquals(emptyList(), told(later, story = search(fuse, WHERE)))
        val stops = told(later, true, search(fuse, WHERE)).map { it.substringBefore(": Phase") }
        assertEquals(listOf("STOP e1.story:4", "STOP e1.story:5"), stops)
        // The other way round the first row takes one thing of the line, and the second one the rest.
        val one = "[[need]]\nat = \"e1 FIND\"\nwhat = \"what silence means\"\nmet = \"text\"\n$SIGNED"
        assertEquals(emptyList(), told(one + later, story = search(fuse, WHERE)))
        assertEquals(1, told(one + later, true, search(fuse, WHERE)).size)
    }

    /** What a crew sets to `ready` must be able to be ready: some notes have no binding that anybody could write. */
    @Test
    fun aNoteWaitsForABindingOnlyWhenThereIsOne() {
        fun open(
            name: String,
            state: NeedState = NeedState.Ready,
        ) = Need(NeedKind.NOTE, name, FIRST, SourceRef("e1.story", FIRST), state, false).open(emptySet())
        val alone = Abilities.rows.filter { it.kind == NeedKind.NOTE && !open(it.name) }.map { it.name }
        assertEquals(listOf("draft", "locked", "realtime", "seen", "ticks"), alone)
        assertTrue(alone.all { open(it, NeedState.Planned(LATER)) })
    }
}
