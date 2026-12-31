@file:Suppress("MagicNumber") // Papers, lines and pixels of the smallest phone.

package studio.surfaces

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Breath
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.TablePaper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The room with everything the writer can put into it, on the smallest phone and up to the largest letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingLargestTest {
    /** The way to everything he has not brought says where it leads, in every language. */
    @Test
    fun theFolderKeepsItsWholeName() {
        for (words in HearingWords.entries) {
            for (letters in everyLetters) {
                val state = HearingState(lines.size).apply { table.has(papers) }
                smallRoom(state, letters, words) {
                    val name = words.lexicon.text("hearing.table.all")
                    assertTrue(name !in laid.maimed(), "$words at $letters: ${laid.maimed()}")
                    val folder = nodes().single { it.label == name }
                    assertTrue(folder.sight().width >= 48f && folder.sight().right <= WIDE, "${folder.sight()}")
                    val paper = nodes().first { it.label == papers.first().title }
                    assertTrue(paper.sight().width >= 96f, "$words at $letters: his paper has ${paper.sight()}")
                }
            }
        }
    }

    /** The word that stops the breath, and the one that lets it pass. */
    @Test
    fun hisWordIsNeverCut() {
        for (words in HearingWords.entries) {
            for (letters in everyLetters) {
                val state = HearingState(lines.size).apply { table.has(papers) }
                val breath = Breath(BreathTime(1, untimed = true), { 0 }, {})
                smallRoom(state, letters, words, sheet = smallSheet.copy(breath = breath)) {
                    val said = listOf("hearing.breath.object", "hearing.breath.pass").map(words.lexicon::text)
                    assertEquals(emptyList(), laid.maimed().filter { it in said }, "$words at $letters")
                    for (word in said) {
                        val button = nodes().single { it.label == word }
                        assertTrue(button.sight().height >= 48f && button.sight().width >= 48f, "$word at $letters")
                    }
                }
            }
        }
    }

    /** What he can do with a paper, and where it will lie, in every language. */
    @Test
    fun noWordUnderHisThumbIsBroken() {
        for ((words, letters) in HearingWords.entries.flatMap { words -> everyLetters.map { words to it } }) {
            val said = listOf("hearing.paper.back", "hearing.paper.lay", "hearing.chain.place").map(words.lexicon::text)
            for (read in listOf(null, papers.first().id)) {
                val state = HearingState(lines.size)
                state.table.has(papers)
                state.chain = Chain(3)
                read?.let(state.table::pull)
                smallRoom(state, letters, words) {
                    assertEquals(emptyList(), laid.maimed().filter { it in said }, "$words at $letters")
                }
            }
        }
    }

    /** The paper is there to be read. A long heading and a long claim leave it its room, and both of his buttons theirs. */
    @Test
    fun everyLineOfAPaperIsReadAndMarked() {
        for ((title, claim) in listOf("Night register, page 40" to 3, LONG_TITLE to 11)) {
            for (letters in everyLetters) {
                val book =
                    TablePaper(
                        "long",
                        title,
                        lines = List(12) { "2$it:12 · in, one van, no name given" }.toPersistentList(),
                    )
                val state = HearingState(lines.size).apply { table.has(listOf(book)) }
                state.table.pull("long")
                smallRoom(state, letters, sheet = longSheet.copy(asked = claim)) {
                    for (button in listOf("hearing.paper.back", "hearing.paper.lay")) {
                        val place = nodes().single { it.label == words(button) }.sight()
                        assertTrue(place.height >= 48f && place.bottom <= TALL, "$letters, $title: $button $place")
                    }
                    for (line in listOf(0, 5, 11)) {
                        val node = seek(book.lines[line], upTo = 40, among = book.lines)
                        assertTrue(node.sight().height >= 48f, "$letters, $title: line $line has ${node.sight()}")
                        screen.touch(node.sight().center)
                        assertEquals(line, state.table.also { nodes() }.markOn("long"), "$letters, $title")
                    }
                }
            }
        }
    }

    /** What the bench says of a paper with a long name never takes away what he can say. */
    @Test
    fun aLongWordOfTheBenchLeavesHimHisAnswers() {
        for (letters in everyLetters) {
            val state =
                HearingState(lines.size).apply {
                    table.has(papers)
                    chain = Chain(2)
                    word = HearingWords.ENGLISH.lexicon.text("hearing.bench.paper", "name" to LONG_TITLE)
                }
            smallRoom(state, letters, answers = sixAnswers) {
                val answer = seek(sixAnswers.last(), upTo = 20, among = sixAnswers)
                assertTrue(answer.sight().height >= 48f, "Letters $letters: ${answer.sight()}")
                val record = nodes().filter { it.description.startsWith("Line ") }.map { it.sight() }
                assertTrue(record.any { it.height >= 20f }, "Letters $letters: no word of the record: $record")
            }
        }
    }

    private companion object {
        const val LONG_TITLE =
            "Register of the night counter, page forty, in the hand of the clerk who kept it for eleven years"
        const val LONG_CLAIM =
            "Nothing came in after nine, and if anything had come in after nine I would have stamped it, as I have " +
                "stamped everything that came over that counter in eleven years, whatever the drivers say."
        val longSheet = smallSheet.copy(rows = (lines + RecordRow(11, "Nell", LONG_CLAIM)).toPersistentList())
    }
}
