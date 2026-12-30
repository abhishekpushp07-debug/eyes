package studio.engine.casefile

import studio.engine.query.CaseFile.MomentKind
import studio.engine.query.Cases
import studio.engine.query.SealWalk
import studio.engine.session.History
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class EnvelopesTest {
    private val looks = SealWalk(drawer(), mapOf(FourDays.DRAWER to THAT, FourDays.ONCE to THAT)).files
    private val waiting =
        looks.filter {
            it.frame.interaction?.tool == Cases.ENVELOPE &&
                it.frame.decisionContext != null
        }

    @Test
    fun theOneInHisHandsHasHisWordsInIt() {
        val (tuesday, wednesday) = waiting.map { assertNotNull(it.envelope) }
        assertEquals(listOf(TUESDAY, FourDays.SECOND, "Wick"), listOf(tuesday.id, tuesday.day, tuesday.said))
        assertTrue(tuesday.exhibits.isEmpty())
        val sentence = FourDays.sentence("He took it for another")
        assertEquals(listOf(WEDNESDAY, FourDays.THIRD, sentence), listOf(wednesday.id, wednesday.day, wednesday.said))
        assertTrue(wednesday.exhibits.isNotEmpty())
    }

    @Test
    fun theCaseFileKeepsItClosedInTheSameFrame() {
        for (look in looks.filter { it.envelope != null }) {
            val filed = look.file.sealed.single { it.id == look.envelope?.id }
            assertNull(filed.said)
            assertTrue(filed.exhibits.isEmpty())
            assertEquals(filed, look.envelope?.copy(said = null, exhibits = filed.exhibits))
        }
    }

    @Test
    fun theOneHeHasJustClosedIsAtHandUntilSomethingStandsBelowIt() {
        for (seal in listOf(TUESDAY, WEDNESDAY)) {
            val from = looks.indexOfFirst { it.has(StoryEvents.SEAL_CLOSED, seal) }
            val hands = looks.drop(from).takeWhile { it.envelope != null }
            assertTrue(hands.isNotEmpty())
            assertEquals(setOf(seal), hands.mapNotNull { it.envelope?.id }.toSet())
            val standing = hands.map { it.rows }.toSet().single()
            assertEquals(standing.inc(), looks[from + hands.size].rows)
        }
    }

    /** The page of that evening still had the day before on it, and he wrote after midnight. */
    @Test
    fun theDayIsTheOneOnWhichHeWroteIt() {
        val monday =
            FourDays.packs
                .first()
                .header.date
        val packs = FourDays.packs.map { if (it.header.episode == FourDays.SECOND) it.on(monday) else it }
        val days = FourDays(days = packs)
        val season = days.play(through = FourDays.SECOND)
        val history = History(days.title) { packs[it.episode.dec()] }
        val file = season.book(season.evenings.last().frame(), history).caseFile()
        assertEquals(listOf(FourDays.SECOND), file.sealed.map { it.day })
    }

    @Test
    fun atAnyOtherTimeThereIsNone() {
        val held = looks.filter { it.envelope != null }.map { it.frame.episode.episode to it.envelope?.id }.distinct()
        val closing = listOf(FourDays.SECOND to TUESDAY, FourDays.THIRD to WEDNESDAY)
        assertEquals(closing + closing.map { FourDays.LAST to it.second }, held)
    }

    @Test
    fun behindTheLockScreenHisFingerCannotReachIt() {
        val frame = waiting.first().frame
        assertEquals(TUESDAY, frame.sealAtHand())
        assertNull(frame.copy(director = frame.director.copy(locked = true)).sealAtHand())
    }

    @Test
    fun anotherQuestionHoldsNoEnvelope() {
        val road = mapOf(FourDays.DRAWER to THAT, FourDays.ONCE to THAT)
        val last = SealWalk(drawer(tool = "film"), road).files.filter { it.frame.episode.episode == FourDays.LAST }
        assertTrue(last.any { it.frame.interaction?.tool == "film" })
        assertTrue(last.all { it.envelope == null })
    }

    @Test
    fun toOpenItIsNoAnswer() {
        val file = looks.last().file
        val last = file.days.last()
        assertEquals(setOf(MomentKind.FOUND, MomentKind.OPENED), last.moments.map { it.kind }.toSet())
        assertTrue(file.proved.none { it.answer.episode == FourDays.LAST })
        assertEquals(listOf(TUESDAY, WEDNESDAY), file.sealed.map { it.id })
        assertTrue(file.sealed.all { it.said != null })
    }

    /** How many rows he has seen. */
    private val SealWalk.Look.rows: Int
        get() = frame.view.revealed - StoryEvents.silent.sumOf { frame.view.pills(it).size }

    private fun SealWalk.Look.has(
        kind: String,
        seal: String,
    ) = frame.view.pills(kind).any { it.event.fields["id"] == seal }

    private companion object {
        const val TUESDAY = "tuesday"
        const val WEDNESDAY = "wednesday"
    }
}
