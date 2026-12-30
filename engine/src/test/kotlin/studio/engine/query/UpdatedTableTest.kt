package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.query.CaseFixture.Companion.BILL
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.LONG
import studio.engine.query.CaseFixture.Companion.OTHER_LINE
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.save.AtomicStore
import studio.engine.session.PackSource
import studio.engine.session.SessionNotice
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He laid a table and has not said it yet. Then the writer sends a new edition of the evening, and perhaps one more. */
class UpdatedTableTest {
    @Test
    fun wordsThatTheWriterChangesTwiceCostHimNoTryEither() {
        val store = laidAt(NINE)
        for (words in listOf(NOON, NIGHT)) {
            edition(words).played(store) { rig ->
                assertEquals(listOf(words), read())
                repeat(TWICE) { assertNotNull(say(rig)) }
                assertEquals(NONE, tries(FIRST), words)
            }
        }
        edition(NINE).played(store) { rig ->
            assertEquals(listOf(NINE), read(), "the words that he laid are back")
            assertNotNull(say(rig))
            assertEquals(ONCE, tries(FIRST), "and it is his own table again")
        }
    }

    /** One table reads other words now and is free. The one beside it says what he laid, and costs what it always did. */
    @Test
    fun onlyTheTableWithTheChangedWordsIsFree() {
        for ((first, second) in listOf(LINE to OTHER_LINE, OTHER_LINE to LINE)) {
            val store = AtomicStore(MemoryFileSpace())
            two(NINE).played(store) {
                keep(FIRST, first, PHOTO)
                keep(SECOND, second, PHOTO)
            }
            two(NOON).played(store) { rig ->
                assertEquals(SECOND, state.value.interaction?.index)
                assertNotNull(say(rig))
                assertEquals(if (second == LINE) NONE else ONCE, tries(SECOND), "$second on the second table")
                assertTrue(Cases.lay(this, state.value, null, listOf(RECEIPT)) {})
                rig.time.advance(LONG)
                assertEquals(FIRST, state.value.interaction?.index)
                assertNotNull(say(rig))
                assertEquals(if (first == LINE) NONE else ONCE, tries(FIRST), "$first on the first table")
            }
        }
    }

    /** The message is gone from the script. Nobody can play his answers there, so the evening begins again and says so. */
    @Test
    fun aMessageThatIsTakenOutLeavesNoPaperBehind() {
        edition(NINE, ::withoutTheLine).played(laidAt(NINE)) {
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, state.value.notice)
            assertNull(Cases.refused(this, state.value), "a new evening, an empty table")
            val laid = state.value.viewState.player.laid
            assertEquals(emptyList(), laid.toList())
        }
    }

    /** As long as the phone still has the edition in which he began, he goes on in it, and it is judged as it always was. */
    @Test
    fun inTheEditionOfThatEveningTheMessageStillLiesThere() {
        val old = edition(NINE).pack
        val now = edition(NINE, ::withoutTheLine)
        val both =
            object : PackSource by SamplePacks({ _, _ -> now.title to now.pack }) {
                override suspend fun earlier(
                    key: EpisodeKey,
                    structure: String,
                ): EpisodePack? = old.takeIf { it.header.structureHash == structure }
            }
        now.played(SaveRig(laidAt(NINE), source = both)) { rig ->
            assertNull(state.value.notice)
            assertEquals(listOf(NINE), read())
            assertNotNull(say(rig))
            assertEquals(ONCE, tries(FIRST))
        }
    }

    /** One message goes and another comes in the same breath. The row he laid says something else, and never nothing. */
    @Test
    fun theLineThatMovesUpLiesThereInstead() {
        edition(NINE, ::withTheNextLineInstead).played(laidAt(NINE)) { rig ->
            assertNull(state.value.notice)
            assertEquals(listOf(OTHER_LINE.fragment), read())
            assertNotNull(say(rig))
            assertEquals(NONE, tries(FIRST))
        }
    }

    /** What is free is the table that lay there. Other papers are his own doing, however fast he says them. */
    @Test
    fun otherPapersThanThoseThatLayThereCostATry() {
        edition(NOON).played(laidAt(NINE)) { rig ->
            assertTrue(Cases.lay(this, state.value, null, listOf(BILL)) {})
            rig.time.advance(LONG)
            assertEquals(ONCE, tries(FIRST))
        }
    }

    private fun laidAt(words: String) =
        AtomicStore(MemoryFileSpace()).also { store -> edition(words).played(store) { keep(FIRST, LINE, PHOTO) } }

    private fun edition(
        words: String,
        change: (EpisodePack) -> EpisodePack = { it },
    ) = CaseFixture(listOf(came), sold = words) { change(it).withHashes() }

    private fun two(words: String) =
        CaseFixture(listOf(came), resolve = Resolution.OPTIONAL, sold = words) { withSecondCase(it).withHashes() }

    private fun CaseFixture.played(
        store: AtomicStore,
        evening: TitleSession.(SaveRig) -> Unit,
    ) = played(saved(store), evening)

    private fun CaseFixture.played(
        rig: SaveRig,
        evening: TitleSession.(SaveRig) -> Unit,
    ) = rig.use {
        val session = reopen(it)
        session.evening(it)
        it.time.advance(LONG)
        it.close(session)
    }

    private fun TitleSession.keep(
        ask: Int,
        vararg papers: Target,
    ) = Cases.keep(this, state.value.playback, ask, Cases.Table(null, persistentListOf(*papers)))

    /** The words of the messages on the table that is open. */
    private fun TitleSession.read(): List<String> =
        assertNotNull(Cases.refused(this, state.value))
            .papers
            .filterIsInstance<Target.Message>()
            .map { it.fragment }

    private fun TitleSession.tries(ask: Int): Int =
        state.value.view.raw.pending
            .attempt(ask)
            .misses

    /** Says the table that lies there, and what the listener answers when he is not satisfied. */
    private fun TitleSession.say(rig: SaveRig): Cases.Weak? {
        var weak: Cases.Weak? = null
        val table = assertNotNull(Cases.refused(this, state.value))
        assertTrue(Cases.lay(this, state.value, table.sentence, table.papers) { weak = it })
        rig.time.advance(LONG)
        return weak
    }

    private companion object {
        const val SECOND = 1
        const val NONE = 0
        const val ONCE = 1
        const val TWICE = 2

        // The line of the kiosk, and the one after it.
        const val SOLD = 1
        const val NOBODY = 2
        const val NINE = "The kiosk sold it at nine"
        const val NOON = "The kiosk sold it at noon"
        const val NIGHT = "The kiosk sold it at night"
        val came = option("He came back", Grounds(listOf(leg(KEY))))

        fun withSecondCase(pack: EpisodePack): EpisodePack {
            val answer = listOf(option("She paid", Grounds(listOf(leg(RECEIPT)))))
            val second = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "And who paid?", null, answer)
            val at = pack.ops.indexOf(Op.Ask(FIRST)).inc()
            val ops = pack.ops.take(at) + Op.Ask(SECOND) + pack.ops.drop(at)
            val direction = pack.direction + ("choice.$at" to pack.direction.values.single())
            return EpisodePack(pack.header, ops, pack.interactions + second, pins = pack.pins, direction = direction)
        }

        fun withoutTheLine(pack: EpisodePack): EpisodePack {
            val ops = pack.ops.filterIndexed { pc, _ -> pc != SOLD }
            val direction = mapOf("choice.${ops.indexOf(Op.Ask(FIRST))}" to pack.direction.values.single())
            return EpisodePack(pack.header, ops, pack.interactions, pins = pack.pins, direction = direction)
        }

        fun withTheNextLineInstead(pack: EpisodePack): EpisodePack {
            val ops = pack.ops.toMutableList()
            ops[SOLD] = ops[NOBODY]
            ops[NOBODY] = (ops[NOBODY] as Op.Say).copy(body = Body.Text("Not even her brother"))
            return EpisodePack(pack.header, ops, pack.interactions, pins = pack.pins, direction = pack.direction)
        }
    }
}
