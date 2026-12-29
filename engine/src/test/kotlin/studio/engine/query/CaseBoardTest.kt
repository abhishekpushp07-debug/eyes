package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.SessionClock
import studio.engine.query.CaseFixture.Companion.ANY
import studio.engine.query.CaseFixture.Companion.BILL
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.OTHER_LINE
import studio.engine.query.CaseFixture.Companion.PAPERS
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.SPARE
import studio.engine.query.CaseFixture.Companion.UNSEEN
import studio.engine.query.CaseFixture.Companion.WELL_LINE
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.query.CaseFixture.Companion.said
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.messageRow
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Grounds
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CaseBoardTest {
    private val two = Grounds(listOf(leg(KEY, SPARE), leg(RECEIPT)))
    private val four = Grounds(listOf(leg(KEY), leg(RECEIPT), leg(LINE), leg(PHOTO)))
    private val listener = ThreadId("nell")

    private fun SessionClock.lay(
        vararg papers: Target,
        sentence: ClaimId? = null,
        frame: SessionState = director.state.value,
    ): Boolean = Cases.lay(director, frame, sentence, papers.toList()) {}.also { advanceUntilIdle() }

    @Test
    fun theBoardHoldsWhatIsInHisHandsAndTheNameOnHisPhone() {
        CaseFixture(listOf(option("He came back", two))).open().use { time ->
            val frame = time.director.state.value
            val board = assertNotNull(Cases.board(frame))
            assertEquals("Nell", board.listener)
            assertEquals("So he came back.", board.asked)
            assertTrue(board.sentences.isEmpty())
            assertEquals<List<Target>>(PAPERS, board.papers.map { it.target })
            assertTrue(board.papers.none { UNSEEN.id.value in it.name })
            val number = PAPERS.size
            val exhibit = CaseFile.Exhibit(number, BILL.id, "A bill", "", null, episode = number, at = null)
            val first = assertNotNull(Cases.board(frame, persistentListOf(exhibit))).papers.first()
            assertEquals(Cases.Paper(BILL, "A bill", number), first)
        }
    }

    @Test
    fun anUnknownNumberKeepsItsMask() {
        for (thread in listOf("unknown", "sms-kit")) {
            CaseFixture(listOf(option("He came back", two)), thread = ThreadId(thread)).open().use { time ->
                assertEquals("••••", assertNotNull(Cases.board(time.director.state.value)).listener)
            }
        }
    }

    @Test
    fun theScreenCannotSeeHowManyPapersACaseTakes() {
        val seen =
            listOf(two, four).flatMap { grounds ->
                Resolution.entries.minus(Resolution.PATIENCE).map { resolve ->
                    val lacks = option("Something is missing", Grounds(grounds.legs, FIRST), ChoiceResult.WRONG)
                    CaseFixture(listOf(option("He came back", grounds), lacks), resolve = resolve).open().use { time ->
                        val frame = time.director.state.value
                        val prompt = assertNotNull(frame.interaction)
                        assertTrue(prompt.actTargets.isEmpty() && prompt.options.isEmpty())
                        resolve to
                            listOf(Cases.board(frame), prompt, frame.toolMissCost(FIRST), frame.recordedToolMisses())
                    }
                }
            }
        assertEquals(seen.size, seen.distinct().size * listOf(two, four).size)
    }

    @Test
    fun whatHeNeverSawOrLaidTwiceIsRefusedWithoutATrace() {
        CaseFixture(listOf(option("He came back", two))).open().use { time ->
            val session = time.director
            val old = session.state.value
            val later = Target.Message(listener, CaseFixture.LATER)
            val part = Target.Message(listener, LINE.fragment.substringBefore(' '))
            for (paper in listOf(UNSEEN, later, part, two, Target.Pick(FIRST), SetOf(setOf(KEY)))) {
                assertFalse(time.lay(KEY, paper), "$paper")
            }
            assertFalse(time.lay())
            assertFalse(time.lay(KEY, KEY))
            assertFalse(time.lay(KEY, RECEIPT, sentence = ClaimId("he-came")))
            assertFalse(time.lay(KEY, RECEIPT, frame = old.copy()))
            assertTrue(session.journal.inputs.isEmpty())
            assertTrue(session.state.value === old)
            assertTrue(time.lay(RECEIPT, SPARE))
            assertIs<Input.Submit>(session.journal.inputs.single())
            assertNull(session.state.value.interaction)
            assertFalse(time.lay(KEY, RECEIPT, frame = old))
            assertNull(Cases.board(session.state.value))
        }
    }

    @Test
    fun eightPapersFitOnTheTableAndNoNinth() {
        val all = PAPERS + LINE + OTHER_LINE + WELL_LINE
        assertEquals(Cases.MOST.inc(), all.size)
        CaseFixture(listOf(option("He came back", four))).open().use { time ->
            assertFalse(time.lay(*all.toTypedArray()))
            assertTrue(
                time.director.journal.inputs
                    .isEmpty(),
            )
            assertTrue(time.lay(*all.drop(ANY).toTypedArray()))
        }
    }

    @Test
    fun aFileIsAPaperOnceItIsOnHisPhone() {
        val origin = FileOrigin(SeasonId("s1"), ANY)
        val date = StoryDate(YEAR, ANY, ANY)
        val entries =
            listOf(FileVisibility.Always, FileVisibility.Granted(UNSEEN.id, origin.season)).mapIndexed { index, gate ->
                val id = AssetId("file$index")
                FileDef(id, FileDetails("a", id.value, date), FileContent.Document(id.value, origin, FIRST), gate)
            }
        val files = FileDirectory(listOf(FileFolder("a", "A")), entries)
        val (open, hidden) = entries.map { Target.File(it.id) }
        val case = listOf(option("He came back", Grounds(listOf(leg(hidden, open)))))
        CaseFixture(case, files = files).open().use { time ->
            assertFalse(time.lay(hidden))
            assertTrue(
                time.director.journal.inputs
                    .isEmpty(),
            )
            assertTrue(time.lay(open))
            assertNull(time.director.state.value.interaction)
        }
    }

    @Test
    fun aLabelTellsNothingBeforeTheThirdRefusal() {
        val label = OptionView(FIRST, "He came back", tried = false)
        CaseFixture(listOf(option(label.label, two))).open().use { time ->
            val session = time.director
            for (paper in listOf(BILL, PHOTO, LINE)) {
                val frame = session.state.value
                assertNull(Cases.papers(session, label))
                assertFalse(Cases.choose(session, frame, label))
                assertTrue(time.lay(KEY, paper))
            }
            assertEquals(listOf(label), Cases.labels(session, session.state.value))
            assertNull(Cases.papers(session, label.copy(label = "He never left")))
            val papers = assertNotNull(Cases.papers(session, label))
            assertEquals(setOf<Target>(KEY, RECEIPT), papers.toSet())
            assertTrue(time.lay(*papers.toTypedArray()))
            assertNull(session.state.value.interaction)
            assertNull(Cases.papers(session, label))
        }
    }

    @Test
    fun aSentenceIsSaidOnlyWhereThereIsAChoice() {
        val claims = mapOf("came" to "He came back", "left" to "He left early")
        val options = listOf(option("Came", said("came", two)), option("Left", said("left", four), ChoiceResult.WRONG))
        CaseFixture(options, claims).open().use { time ->
            val board = assertNotNull(Cases.board(time.director.state.value))
            assertEquals(claims, board.sentences.associate { it.id.value to it.words })
            assertFalse(time.lay(KEY, RECEIPT))
            assertFalse(time.lay(KEY, RECEIPT, sentence = ClaimId("slept")))
            assertTrue(time.lay(KEY, RECEIPT, sentence = ClaimId("came")))
            assertNull(time.director.state.value.interaction)
        }
    }

    @Test
    fun theListForTheScreenReaderLaysOnlyWhatHeHolds() {
        val legs = listOf(leg(KEY), leg(RECEIPT, LINE))
        val options =
            listOf(
                option("Out of reach", Grounds(listOf(leg(UNSEEN))), ChoiceResult.WRONG),
                option("No door", Grounds(legs, FIRST), ChoiceResult.WRONG),
                option("He came back", Grounds(legs)),
                option("No hour", Grounds(legs, FIRST.inc()), ChoiceResult.WRONG),
            )
        CaseFixture(options).open().use { time ->
            val session = time.director
            for (paper in listOf(KEY to BILL, KEY to PHOTO, KEY to SPARE)) {
                assertTrue(Cases.labels(session, session.state.value).isEmpty())
                assertTrue(time.lay(paper.first, paper.second, OTHER_LINE, RECEIPT))
            }
            val frame = session.state.value
            val labels = Cases.labels(session, frame)
            assertEquals(listOf("No door", "He came back", "No hour"), labels.map { it.label })
            assertFalse(Cases.choose(session, frame, OptionView(FIRST, "Out of reach", tried = false)))
            for (label in labels.sortedBy { it.label == "He came back" }) {
                val now = session.state.value
                assertTrue(Cases.choose(session, now, Cases.labels(session, now).first { it.label == label.label }))
                time.advanceUntilIdle()
                val laid = (session.journal.inputs.last() as Input.Submit).target.parts().filter { it !is Target.Pick }
                assertTrue(laid.isNotEmpty() && laid.all { it in PAPERS || it.messageRow() != null }, "$laid")
            }
            assertNull(session.state.value.interaction)
        }
    }

    private companion object {
        const val YEAR = 2031
    }
}
