package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import studio.engine.director.Pace
import studio.engine.query.Ledgers
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.localToolOptions
import studio.engine.query.revealedPages
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.recordIn
import studio.sim.PaperTitle.FILES
import studio.sim.PaperTitle.LETTER
import studio.sim.PaperTitle.RECEIPT
import studio.sim.PaperTitle.compile
import studio.sim.PaperTitle.threeEvenings
import studio.sim.PaperTitle.withANote
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A paper of one evening on the next: its lines, and somebody who asks about them. Compiled and played as on the phone. */
@Suppress("MagicNumber") // Hours of a made-up label.
internal class LastWeeksPaperTest {
    private val title by lazy {
        val (title, faults) = compile(FILES)
        assertNotNull(title, "$faults")
    }

    @Test
    fun theNextEveningHasTheSameLinesAndTakesTheHour() {
        var written: Ledgers.Page? = null
        val carry = title.evening(title.episodes.first(), Carry(), 1) { _, frame -> written = label(frame) }
        assertEquals(listOf("07:00", "08:00", "11:00"), written?.lines?.map { it.at.clock.format() })
        play(title.episodes[1], carry) {
            val frame = state.value
            assertNotNull(revealedFiles(frame)?.files?.single { it.id == LABEL }, "he has it still")
            assertEquals(written, label(frame))
            val gaps = assertNotNull(Ledgers.gaps(this, frame))
            assertEquals(LABEL, gaps.paper)
            assertEquals(listOf(stretch(7, 8), EMPTY), gaps.between.toList())
            assertTrue(Ledgers.name(this, frame, EMPTY) { error("It is an answer") })
        }
    }

    /** The bag of `p61` hangs on the board from the second evening on. */
    @Test
    fun theLabelOfTheFixtureGoesOnAndNoEveningHasItBefore() {
        val fixture = checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p61")).getOrNull())
        val bag = checkNotNull(fixture.title.files).files.single { it.id == AssetId("bag-31") }
        var carry = Carry()
        val pages =
            fixture.episodes.map { pack ->
                val seen = mutableSetOf<Ledgers.Page?>()
                carry = fixture.evening(pack, carry, 1) { _, frame -> seen += Ledgers.page(frame, bag) }
                seen
            }
        val (first, second, third) = pages
        assertEquals(setOf(null), first.toSet())
        assertEquals(5, assertNotNull(second.last()).lines.size)
        assertEquals(second.last(), third.last())
    }

    /** The ledger says who had the key. Whose hands the label itself is in does not depend on it. */
    @Test
    fun aPaperThatNoLedgerNamesGoesOnTooAndCanBeAskedAbout() {
        val (plain, faults) = compile(FILES - "book/ledger.toml")
        assertEquals(emptyList(), faults)
        val rows = listOf(title, assertNotNull(plain)).map { it.rows(it.episodes[1]) }
        assertEquals(title.rows(title.episodes.first()), assertNotNull(rows.first()))
        assertEquals(rows.first(), rows.last())
    }

    /** A letter is asked about like a register. Every line that he may point at is taken. */
    @Test
    fun aLetterOfTheEveningBeforeCanBeAskedAboutToo() {
        val (title, faults) = compile(LETTER)
        val paper = assertNotNull(title, "$faults")
        val letter = AssetId("letter")
        play(paper.episodes[1], Carry(), paper) {
            val frame = state.value
            assertNotNull(revealedFiles(frame)?.files?.single { it.id == letter }, "he has it still")
            val asked = assertNotNull(frame.interaction).index
            intent(Intent.Play(Input.Submit(asked, Target.Line(letter, 2))))
        }
    }

    /** Whoever has pointed at too many wrong lines takes the answer from a list, and that list is never empty. */
    private fun TitleSession.answersFromTheList() {
        val frame = state.value
        val rows = localToolOptions(frame, MISSES, NO_TIME)
        assertEquals(listOf("Before eight", "Before eleven"), rows.map { it.label })
        assertTrue(confirmLocalToolOption(frame, rows.last(), MISSES, NO_TIME) { assertTrue(it) })
    }

    /** He saw it on the first evening, nobody spoke of it on the second, and on the third somebody asks. */
    @Test
    fun aPaperIsAskedAboutOneAndTwoEveningsLater() {
        for (first in listOf(FILES, LETTER)) {
            for (files in listOf(first, first.threeEvenings(), first.threeEvenings().withANote())) {
                val (title, faults) = compile(files)
                val paper = assertNotNull(title, "$faults")
                play(paper.episodes.last(), Carry(), paper) { answersFromTheList() }
            }
        }
    }

    /** The third evening brings a paper of its own. Before it, no list, no page and no pack has a word of it. */
    @Test
    fun aPaperOfALaterEveningIsNowhereBeforeItsTime() {
        val (title, faults) = compile(FILES.threeEvenings())
        val paper = assertNotNull(title, "$faults")
        val names =
            paper.episodes.map { pack ->
                val seen = mutableSetOf<String>()
                paper.evening(pack, Carry(), 1, Pace.NORMAL) { session, frame ->
                    for (page in session.revealedPages(frame)) {
                        seen += page.file.details.name
                        assertTrue(page.passages.isNotEmpty(), "A name with nothing behind it")
                    }
                }
                val holds = pack.direction.values.any { RECEIPT in "$it" }
                assertEquals(pack.header.episode == 3, holds, "pack ${pack.header.episode}")
                seen
            }
        assertEquals(listOf(setOf("Label"), setOf("Label"), setOf("Label", "Receipt")), names)
    }

    @Test
    fun aQuestionAboutAPaperOfALaterEveningIsRefused() {
        fun Map<String, String>.evening(
            from: Int,
            to: Int,
        ) = listOf("bind.toml", "story").associate { kind ->
            val text = getValue("seasons/s1/e$from.$kind")
            "seasons/s1/e$to.$kind" to text.replace("EP $from", "EP $to").replace("$from Mar 2031", "$to Mar 2031")
        }
        for (files in listOf(FILES, LETTER)) {
            val turned = files + files.evening(1, 2) + files.evening(2, 1)
            assertEquals(listOf("e1.bind.toml 1"), compile(turned).second.map { (at) -> at })
            assertEquals(emptyList(), compile(files + files.evening(1, 1) + files.evening(2, 2)).second)
        }
    }

    private fun CompiledInputs.rows(evening: EpisodePack): JsonObject? {
        val paper =
            title.files
                ?.files
                ?.single { it.id == LABEL }
                ?.source as? FileContent.Log
        return evening.direction[assertNotNull(paper).recordIn(evening.header)]
    }

    private fun label(frame: SessionState): Ledgers.Page? {
        val file =
            title.title.files
                ?.files
                ?.single { it.id == LABEL }
        return Ledgers.page(frame, checkNotNull(file))
    }

    private fun play(
        pack: EpisodePack,
        carry: Carry,
        title: CompiledInputs = this.title,
        look: TitleSession.() -> Unit,
    ) = VirtualDirector<TitleSession, SessionState>(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val packs = { number: Int -> title.episodes.single { it.header.episode == number } }
            TitleSession(scope, title.title, pack, clock, carry = carry, dispatcher = dispatcher, episodes = packs)
        },
        { it.state },
    ).use { time ->
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.director.intent(Intent.Unlock())
        time.director.intent(Intent.Focus(OpContext.InThread(ThreadId("tove"))))
        time.advanceUntilIdle()
        time.director.look()
        time.advanceUntilIdle()
        assertEquals(SessionStatus.EPISODE_ENDED, time.director.state.value.status)
    }

    private companion object {
        val LABEL = AssetId("label")
        val EMPTY = stretch(8, 11)
        const val MISSES = 9
        const val NO_TIME = 0L

        fun stretch(
            from: Int,
            to: Int,
        ) = Target.Time(StoryClock(from * 60), StoryClock(to * 60))
    }
}
