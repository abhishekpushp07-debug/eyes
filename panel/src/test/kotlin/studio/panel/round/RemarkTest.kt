package studio.panel.round

import org.junit.Test
import studio.panel.BrokenHow
import studio.panel.GroupCounts
import studio.panel.PanelDay
import studio.panel.PanelFact
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.panel.PanelReply
import studio.panel.PanelWords
import studio.panel.ReplyAbout
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val EDITION = 77
private const val NONE = 0
private const val FIRST = 1
private const val SECOND = 2
private const val LAMP = 18
private const val PHOTO = 40
private const val DOOR = 52
private const val FEW = 4

private fun place(line: Int) = RemarkPlace(PanelLine(FIRST, FIRST, line, EDITION), line + FIRST, "23:50")

private fun players(
    all: Int,
    lost: Int,
) = GroupCounts.over(List(all) { if (it < lost) setOf<PanelFact>(PanelFact.Loss.ANY) else emptySet() })

private fun broken(
    all: Int,
    under: Int,
    how: BrokenHow,
) = GroupCounts.over(List(all) { if (it < under) setOf<PanelFact>(PanelFact.Broke(how)) else emptySet() })

class RemarkTest {
    private val phase = PhaseOf(LAMP, Hands.BOTH)
    private val counted = assertNotNull(RemarkGround.of(players(DOOR, LAMP)))
    private var file = ""
    private val remarks get() = Remarks.read(file)

    private fun make(
        line: Int,
        round: Int = FIRST,
    ): Int {
        file += assertNotNull(remarks.make(round, place(line), phase, counted))
        return remarks.all.last().number
    }

    private fun step(
        remark: Int,
        state: RemarkState,
        round: Int = FIRST,
        said: String? = "$state in round $round",
    ): Boolean {
        val line = remarks.step(remark, RemarkStep(state, round, said))
        file += line.orEmpty()
        return line != null
    }

    @Test
    fun everyOrderThatMakesSenseAndNoneThatDoesNot() {
        val allowed =
            RemarkState.entries.flatMap { from ->
                RemarkState.entries
                    .filter { to ->
                        file = ""
                        val remark = make(LAMP)
                        if (from != RemarkState.OPEN) assertTrue(step(remark, from))
                        step(remark, to).also { assertEquals(if (it) to else from, remarks.all.single().state) }
                    }.map { "$from $it" }
            }
        assertEquals(
            "OPEN CHANGED, OPEN KEPT, OPEN NOT_UNDERSTOOD, CHANGED OPEN, KEPT OPEN, NOT_UNDERSTOOD OPEN",
            allowed.joinToString(),
        )
    }

    @Test
    fun nothingIsClosedWithoutASentenceAndNoRoundIsGoneBackTo() {
        val remark = make(LAMP, SECOND)
        for (state in RemarkState.entries) {
            for (said in listOf(null, "", " ")) assertTrue(!step(remark, state, SECOND, said), "$state with '$said'")
        }
        assertTrue(!step(remark, RemarkState.KEPT, FIRST))
        assertTrue(!step(remark.inc(), RemarkState.KEPT, SECOND), "there is no such remark")
        assertNull(remarks.make(NONE, place(LAMP), phase, counted))
        assertTrue(step(remark, RemarkState.KEPT, SECOND))
        assertTrue(step(remark, RemarkState.OPEN, SECOND, said = null), "opened again it needs no sentence")
    }

    @Test
    fun aRemarkStandsOnFivePlayersOrOnATickedSentence() {
        assertNull(RemarkGround.of(players(FEW, FEW)))
        assertNull(RemarkGround.of(players(LAMP, lost = NONE)))
        val words = PanelWords(place(LAMP).at, PanelDay(LAMP), "Who is he?")
        assertNull(RemarkGround.of(words))
        assertNull(RemarkGround.of(words.copy(text = " ", ticked = true)))
        val ground = assertIs<RemarkGround.Words>(RemarkGround.of(words.copy(ticked = true)))
        file = assertNotNull(remarks.make(FIRST, place(LAMP), phase, ground))
        assertEquals(ground, remarks.all.single().ground)
        assertTrue("Who" !in file, "his sentence stays in his own file and goes with it")

        make(PHOTO)
        file = file.replace("\"lost\":$LAMP,\"players\":$DOOR", "\"lost\":$FIRST,\"players\":$FEW")
        assertEquals(listOf(place(LAMP)), remarks.all.map { it.place }, "a changed file makes none either")
        assertEquals(FIRST, remarks.unread.size)
        file = file.replace("\"lost\":$FIRST,\"players\":$FEW", "\"lost\":$DOOR,\"players\":$LAMP")
        assertEquals(FIRST, remarks.unread.size, "more were lost than came there")
        file = file.replace("\"lost\":$DOOR,\"players\":$LAMP", "\"lost\":$LAMP,\"players\":$DOOR")
        assertEquals(emptyList(), remarks.unread)
    }

    @Test
    fun theClosedOnesOfARoundAreExactlyTheRepliesOfTheNextBuild() {
        val (lamp, photo, door) = listOf(LAMP, PHOTO, DOOR).map { make(it) }
        assertEquals(emptyList(), remarks.replies(FIRST))
        step(lamp, RemarkState.CHANGED)
        step(photo, RemarkState.KEPT)
        step(photo, RemarkState.OPEN, SECOND)
        step(door, RemarkState.NOT_UNDERSTOOD, SECOND)
        make(LAMP, SECOND)

        val first = remarks.replies(FIRST)
        assertEquals(listOf(LAMP, PHOTO), first.map { it.at.line })
        assertEquals("KEPT in round 1", first.last().text)
        assertEquals("23:50", first.last().clock, "so that he knows which place is meant")
        val second = remarks.replies(SECOND)
        assertEquals(remarks.all.filter { it.state != RemarkState.OPEN }.map { it.place.at }, second.map { it.at })
        assertEquals(listOf("CHANGED in round 1", "NOT_UNDERSTOOD in round 2"), second.map { it.text })

        val lost = PanelRecord.Lost(place(LAMP).at.copy(line = place(LAMP).until), PanelDay(LAMP))
        assertEquals(first.take(FIRST), PanelReply.read(PanelReply.write(first)).filter { it.answers(lost) })
    }

    @Test
    fun whatBrokeStandsOnFivePlayersToo() {
        for (how in BrokenHow.entries) {
            assertNull(RemarkGround.of(broken(FEW, FEW, how), how))
            assertNull(RemarkGround.of(broken(LAMP, NONE, how), how))
            assertNull(RemarkGround.of(broken(LAMP, FEW, how)), "nobody was lost there")
            assertEquals("Broke(how=$how, under=4, players=18)", "${RemarkGround.of(broken(LAMP, FEW, how), how)}")
        }
        assertNull(RemarkGround.of(broken(LAMP, FEW, BrokenHow.BACKUP), BrokenHow.FELL))
        assertNull(RemarkGround.of(null, BrokenHow.FELL))

        val ground = assertNotNull(RemarkGround.of(broken(LAMP, FEW, BrokenHow.FELL), BrokenHow.FELL))
        file = assertNotNull(remarks.make(FIRST, place(LAMP), phase, ground))
        file = file.replace("\"players\":$LAMP", "\"players\":$FEW")
        assertEquals(FIRST to emptyList(), remarks.unread.size to remarks.all, "a changed file makes none either")
    }

    @Test
    fun whatBrokeIsClosedByAMendOrAReasonAndNobodyIsAskedWhatHeMeant() {
        val ground = assertNotNull(RemarkGround.of(broken(LAMP, FEW, BrokenHow.FELL), BrokenHow.FELL))
        file = assertNotNull(remarks.make(FIRST, place(LAMP), PhaseOf(LAMP, Hands.BUILDER), ground))
        assertEquals(ground, remarks.all.single().ground)
        assertTrue(!step(FIRST, RemarkState.NOT_UNDERSTOOD))
        assertTrue(!step(FIRST, RemarkState.KEPT, said = null))
        assertTrue(step(FIRST, RemarkState.KEPT))
        assertEquals(ReplyAbout.KEPT, remarks.replies(FIRST).single().about)
        assertTrue(step(FIRST, RemarkState.OPEN, SECOND) && step(FIRST, RemarkState.CHANGED, SECOND))

        val reply = PanelReply.read(PanelReply.write(remarks.replies(SECOND))).single()
        assertEquals(ReplyAbout.CHANGED to BrokenHow.FELL, reply.about to reply.broke)
        val (at, day) = place(LAMP).at to PanelDay(LAMP)
        for (how in BrokenHow.entries) {
            val his = how == BrokenHow.FELL
            assertEquals(
                his,
                reply.answers(PanelRecord.Broken(at, day, how)),
                "only for him under whom just this broke",
            )
        }
        assertTrue(!reply.answers(PanelRecord.Lost(at, day)), "the story lost him, and that is another thing")
        assertTrue(!reply.copy(broke = null).answers(PanelRecord.Broken(at, day, BrokenHow.FELL)))
    }

    /** Whoever was only lost there reads nothing of it: the answer may tell him what somebody else wrote. */
    @Test
    fun aSentenceIsAnsweredToWhoeverWroteItOnThatDay() {
        val his = PanelWords(place(LAMP).at, PanelDay(LAMP), "Who is he?", ticked = true)
        file = assertNotNull(remarks.make(FIRST, place(LAMP), phase, assertNotNull(RemarkGround.of(his))))
        assertTrue(step(FIRST, RemarkState.KEPT))
        val reply = PanelReply.read(PanelReply.write(remarks.replies(FIRST))).single()
        assertTrue(reply.answers(his))
        val others = listOf(his.copy(ticked = false), his.copy(day = PanelDay(PHOTO)), his.copy(at = place(DOOR).at))
        assertEquals(emptyList(), others.filter { reply.answers(it) })
        assertTrue(!reply.answers(PanelRecord.Lost(his.at, his.day)))
        assertTrue(!reply.copy(wrote = null).answers(his), "what is said to the lost is not for whoever only wrote")
    }

    @Test
    fun nobodyReadsThatSomethingChangedWhereNothingDid() {
        val states = RemarkState.entries - RemarkState.OPEN
        for (state in states) step(make(LAMP), state)
        val about = listOf(ReplyAbout.CHANGED, ReplyAbout.KEPT, ReplyAbout.ASKED)
        assertEquals(about, remarks.replies(FIRST).map { it.about })
    }

    @Test
    fun aDamagedLineCostsOnlyItselfAndIsNamed() {
        val lamp = make(LAMP)
        file += "\n{\"kind\":\"made\",\"remark\":2,\"rou"
        val photo = make(PHOTO)
        assertTrue(step(lamp, RemarkState.CHANGED) && step(photo, RemarkState.KEPT))
        assertEquals(listOf(RemarkState.CHANGED, RemarkState.KEPT), remarks.all.map { it.state })
        assertEquals("line 3", "line ${remarks.unread.single()}")
        file += "\n" + file.lines().first(String::isNotEmpty)
        assertEquals(SECOND, remarks.all.size, "one number is one remark")
    }
}
