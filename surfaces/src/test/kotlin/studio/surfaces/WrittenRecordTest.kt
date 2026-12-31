@file:Suppress("MagicNumber") // Lines counted by hand, and pixels of the smallest phone.

package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.WrittenPaper
import studio.engine.paper.WrittenPapers
import studio.script.model.ir.Target
import studio.surfaces.hearing.printed
import studio.surfaces.hearing.writtenRecord
import studio.ui.kit.components.LocalTextLayoutAudit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The record in his files: the page of the room, and he only reads it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WrittenRecordTest {
    private val talk =
        List(40) { line ->
            val who = listOf("Kit", "Theo").elementAt(line % 2)
            spoken(
                "$who: \"Van ${line + 1} stood at the weighbridge and nobody signed for it.\"",
                "10:%02d".format(line),
            )
        }

    private fun record(play: (WrittenPaper, HearingSession) -> Unit) =
        HearingSession(talk).use { play(WrittenPapers(it.session).now(it.state).single(), it) }

    /** What he sees of it. What is only read aloud when it comes stands on no line. */
    private fun SpokenScreen.lines() =
        nodes()
            .filter { it.layoutInfo.isPlaced && it.sight().height > 0f }
            .map { it.description }
            .filter { it.startsWith("Line ") }

    private fun SpokenScreen.scroll(by: Float) {
        val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
        assertTrue(scroll(0f, by))
        advance(2_000)
    }

    @Test
    fun anOldRecordBeginsWithItsFirstLineAndNoneOfThemIsAnswered() =
        record { paper, hearing ->
            spokenScreen({ hearingDesk { smallestPhone(1f) { writtenRecord(paper, hearing.cast, open = false) } } }) {
                assertEquals("Line 1. Kit: ${paper.lines.first().text}", lines().first())
                assertTrue(nodes().none { it.clickable }, "a page to be read")
                assertTrue(nodes().none { SemanticsProperties.LiveRegion in it.config }, "it says nothing by itself")
                assertTrue(nodes().any { it.label == paper.title && SemanticsProperties.Heading in it.config })
                val read = linkedSetOf<String>()
                repeat(60) {
                    read += lines()
                    if (read.size < paper.lines.size) scroll(200f)
                }
                assertEquals(paper.lines.map { it.text }, read.map { it.substringAfter(": ") })
            }
        }

    /** The room goes on. Whoever is at the end sees the next line, and whoever has gone back is left where he reads. */
    @Test
    fun anOpenRecordGrowsUnderHisEyes() =
        HearingSession(talk, List(3) { HearingQuestion(plainQuestion()) }).use { hearing ->
            val papers = WrittenPapers(hearing.session)
            var paper by mutableStateOf(papers.now(hearing.state).single())
            spokenScreen({ hearingDesk { smallestPhone(1f) { writtenRecord(paper, hearing.cast, open = true) } } }) {
                assertTrue(lines().last().startsWith("Line 40. "), "${lines()}")
                assertTrue(nodes().none { SemanticsProperties.LiveRegion in it.config }, "nor does it speak here")
                hearing.choose(0)
                paper = papers.now(hearing.state).single()
                advance(2_000)
                assertEquals("Go on.", paper.lines.last().text)
                assertTrue(lines().last().startsWith("Line ${paper.lines.size}. "), "${lines()}")
                scroll(-900f)
                val here = lines()
                hearing.choose(0)
                paper = papers.now(hearing.state).single()
                advance(2_000)
                assertEquals(here, lines())
                assertTrue(nodes().any { it.label == LATEST })
            }
        }

    /** He has looked for a word. Only tonight's page has a way to its end, and none is shown to whoever sees it. */
    @Test
    fun theLineHeHasLookedForIsTheFirstHeSees() =
        record { paper, hearing ->
            for (open in listOf(true, false)) {
                for ((found, first, way) in listOf(Triple(5, 5, open), Triple(40, 32, false))) {
                    spokenScreen({
                        hearingDesk {
                            smallestPhone(1f) { writtenRecord(paper, hearing.cast, open = open, found = found) }
                        }
                    }) {
                        assertTrue(lines().first().startsWith("Line $first. "), "$found $open: ${lines()}")
                        assertEquals(way, nodes().any { it.label == LATEST }, "$found $open")
                    }
                }
            }
        }

    /** The same line stands there with a mark and without. */
    @Test
    fun theLineHeHasLookedForIsMarked() =
        HearingSession(talk.take(2)).use { hearing ->
            val paper = WrittenPapers(hearing.session).now(hearing.state).single()
            val pictures =
                listOf(null, 2, 2).map { found ->
                    var seen: Bitmap? = null
                    spokenScreen({
                        hearingDesk {
                            smallestPhone(1f) { writtenRecord(paper, hearing.cast, open = false, found = found) }
                        }
                    }) { seen = drawn() }
                    assertNotNull(seen)
                }
            assertTrue(pictures[1].sameAs(pictures[2]))
            assertFalse(pictures[0].sameAs(pictures[1]))
        }

    /** What he can look for is everything that stands on a line. */
    @Test
    fun whoSpokeAndTheStampStandOnTheLineAsWell() =
        HearingSession(
            talk.take(2) + spoken("Nell: \"$AT_HOME\"", "10:41"),
            listOf(paperQuestion(vanLine), paperQuestion(vanLine)),
        ).use { hearing ->
            hearing.play(Target.Against(atHome, vanLine))
            val lines = WrittenPapers(hearing.session).now(hearing.state).single().printed(hearing.cast)
            assertTrue(lines.first().startsWith("Kit Van 1 stood"), "$lines")
            assertTrue(lines.any { it.endsWith(" D-1") }, "$lines")
        }

    /** The phone is turned while he reads something further up. */
    @Test
    fun whoeverHasGoneBackFindsHisLineAgain() =
        record { paper, hearing ->
            var saved = SaveableStateRegistry(null) { true }
            val show: (SpokenScreen.() -> Unit) -> Unit = { play ->
                spokenScreen({
                    CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                        hearingDesk { smallestPhone(1f) { writtenRecord(paper, hearing.cast, open = true) } }
                    }
                }, play)
            }
            var here = emptyList<String>()
            var kept = emptyMap<String, List<Any?>>()
            show {
                scroll(-900f)
                here = lines()
                kept = saved.performSave()
            }
            assertFalse(here.last().startsWith("Line 40. "))
            saved = SaveableStateRegistry(kept) { true }
            show { assertEquals(here, lines()) }
        }

    @Test
    fun noWordIsCutOnTheSmallestPhone() {
        val questions = listOf(paperQuestion(vanLine), paperQuestion(vanLine))
        for (letters in everyLetters) {
            HearingSession(talk.take(2) + spoken("Nell: \"$AT_HOME\"", "10:41"), questions).use { hearing ->
                hearing.play(Target.Against(atHome, vanLine))
                val paper = WrittenPapers(hearing.session).now(hearing.state).single()
                val laid = mutableListOf<TextLayoutResult>()
                spokenScreen({
                    hearingDesk {
                        CompositionLocalProvider(LocalTextLayoutAudit provides { laid += it }) {
                            smallestPhone(letters) {
                                Column { writtenRecord(paper, hearing.cast, open = false, Modifier.fillMaxWidth()) }
                            }
                        }
                    }
                }) {
                    repeat(8) { scroll(300f) }
                    assertTrue(lines().any { "D-1" in it }, "${lines()}")
                    assertEquals(emptyList(), laid.maimed(), "at $letters")
                }
            }
        }
    }

    private companion object {
        val LATEST = HearingWords.ENGLISH.lexicon.text("hearing.record.latest")
    }
}
