@file:Suppress("MagicNumber") // Places and lines counted by hand.

package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.SaverScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.surfaces.cross.CrossAttempt
import studio.surfaces.cross.CrossPlugin
import studio.surfaces.cross.CrossRetry
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.EvidenceRow
import studio.surfaces.cross.identified
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What lies on the board of cross-examination, taken off the screen and put back (kill-1 of AUDIT-6). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CrossKeptTest {
    @Test
    fun aNewBoardShowsTheSentenceAndBothPapersInTheirPlaces() =
        atTheBoard {
            shown {
                pick(numbered(TWO, NOON))
                put(ONE, last)
                put(TWO, first)
            }
            // Another instrument: the app was ended, and nothing of the old one is left.
            shown(CrossPlugin(phone.session, host)) {
                assertEquals(listOf(numbered(ONE, last), numbered(TWO, first)), places())
                pick(confirm)
            }
            val order = Target.Sequence(pins.reversed().map { Target.Pin(it.id) })
            assertEquals<List<Target>>(listOf(Target.Against(ClaimId("noon"), order)), host.sent)
        }

    /** The board is still his after he was wrong, and what he makes of it is what he finds again. */
    @Test
    fun whatHeLaysAfterAWrongAnswerIsNewerThanTheWrongAnswer() =
        atTheBoard {
            shown {
                pick(numbered(TWO, NOON))
                put(ONE, last)
                put(TWO, first)
                pick(confirm)
            }
            phone.play(Input.Submit(phone.index, host.sent.last()))
            val wrong = listOf(numbered(ONE, last), numbered(TWO, first))
            shown {
                assertEquals(wrong, places())
                custom(words.text(LexKeys.ORDER_EARLIER))
                pick(numbered(ONE, NINE))
            }
            shown { assertEquals(listOf(numbered(ONE, first), numbered(TWO, last)), places()) }
        }

    /** While the phone lies there the story shows no question. The board must not be thrown away for it. */
    @Test
    fun aPauseTakesNothingOffTheBoard() =
        atTheBoard {
            shown {
                put(TWO, first)
                val laid = places()
                phone.session.intent(Intent.Pause)
                phone.time.advanceUntilIdle()
                assertNull(phone.session.argumentView(phone.state, checkNotNull(asked)), "The story shows it no more")
                assertEquals(laid, places())
                phone.session.intent(Intent.Resume)
                phone.time.advanceUntilIdle()
                assertEquals(laid, places())
                // A picture that stands still would look the same. He goes on with the board he left.
                put(ONE, last)
                assertEquals(listOf(numbered(ONE, last), numbered(TWO, first)), places())
            }
        }

    /** A line above it was taken down in between. Its place in the chat has changed, its name has not. */
    @Test
    fun whatIsGoneLeavesItsOwnPlaceEmptyAndNothingElseSlipsIn() {
        val chat = ThreadId("nell")
        val lines = listOf("I left at nine.", "Ask the porter.", "The van stood there.")
        val rows = lines.mapIndexed { at, it -> Target.Message(chat, it, row = at + SEEDS) to it }.identified()
        val saved = names(rows, rows[1], rows[2])
        assertEquals(listOf(rows[1].target, rows[2].target), restored(saved, rows.map { it.target }))
        assertEquals(listOf(rows[1].target, rows[2].target), restored(saved, rows.drop(1).map { it.target }))
        assertEquals(listOf(rows[1].target, null), restored(saved, rows.dropLast(1).map { it.target }))
        assertEquals(listOf(null, rows[2].target), restored(saved, listOf(rows[0].target, rows[2].target)))
        assertTrue(lines.none { it in "$saved" }, "No words of a message in what the phone saves: $saved")
    }

    /** The board comes back from the drawer, and he still hears that it was wrong. Once. */
    @Test
    fun theMissIsToldOnceBesideTheBoardThatWasKept() {
        val rows = listOf(Target.Pin(PinId("P01")) to "One", Target.Pin(PinId("P02")) to "Two").identified()
        val saved = names(rows, rows[1], rows[0])
        val retry = CrossRetry().apply { sent(attempt, blank()) }
        val again = attempt.copy(misses = 1)
        for (first in listOf(true, false)) {
            val board = blank()
            val draft = CrossRetry.Draft.saver(again).restore(saved)
            assertEquals(first, retry.restore(again, board, rows, draft))
            assertEquals(listOf(rows[1].target, rows[0].target), board.order.filled, "The kept one, not the empty one")
            retry.reported(again)
        }
    }

    /** Two questions of one evening have the same papers. */
    @Test
    fun theBoardOfAnotherQuestionStaysEmpty() {
        val rows = listOf(Target.Pin(PinId("P01")) to "One", Target.Pin(PinId("P02")) to "Two").identified()
        val saved = names(rows, rows[0], rows[1])
        assertEquals(listOf(null, null), restored(saved, rows.map { it.target }, attempt.copy(index = 1)))
    }

    /** The board cannot know whose game it was: that is the library's part. Yet it never names what he has not read in this one. */
    @Test
    fun theBoardOfAnotherGameNamesNothingThatIsUnreadInThisOne() {
        var left: Map<String, List<Any?>>? = null
        atTheBoard {
            shown {
                pick(numbered(TWO, NOON))
                put(ONE, last)
                put(TWO, first)
            }
            left = drawer
        }
        atTheBoard(::early) {
            drawer = left
            shown {
                val texts = nodes().map { it.label }
                assertTrue(texts.none { last in it || NOON in it }, "$texts")
                assertTrue(texts.any { NINE in it } && numbered(TWO, first) in texts, "$texts")
                pick(confirm)
                assertEquals(emptyList(), host.sent, "Half a board is no answer")
            }
        }
    }

    private fun blank() = CrossState<ClaimId, Target>(emptyList(), setOf(2))

    private fun names(
        rows: List<EvidenceRow>,
        vararg laid: EvidenceRow,
    ): Any {
        val draft = CrossRetry.Draft(attempt)
        draft.rows = rows
        draft.current = blank().apply { laid.forEachIndexed { at, row -> check(order.set(at, row.target)) } }
        return with(CrossRetry.Draft.saver(attempt)) { checkNotNull(SaverScope { true }.save(draft)) }
    }

    private fun restored(
        saved: Any,
        seen: List<Target>,
        at: CrossAttempt = attempt,
    ): List<Target?> {
        val board = blank()
        val draft = CrossRetry.Draft.saver(at).restore(saved)
        val _ = CrossRetry().restore(at, board, seen.map { it to "" }.identified(), draft)
        return List(board.order.capacity, board.order::at)
    }

    /** One phone, and the drawer in which it keeps what a page leaves behind. */
    private class Desk(
        val phone: ToolSession,
    ) {
        val host = SpokenTarget()
        val plugin = CrossPlugin(phone.session, host)
        val pins = listOf(phone.pack.pins.first(), phone.pack.pins.last())
        val first: String = pins[0].title
        val last: String = pins[1].title
        val words = Lexicons.defaults
        val confirm = words.text(LexKeys.DECISION_CONFIRM)
        var drawer: Map<String, List<Any?>>? = null

        fun shown(
            board: CrossPlugin = plugin,
            play: SpokenScreen.() -> Unit,
        ) {
            val registry = SaveableStateRegistry(drawer) { true }
            val content = @Composable {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    board.Surface(SurfaceRequest(board.kind, checkNotNull(question())), host)
                }
            }
            spokenScreen(content) {
                val _ = nodes()
                play()
                drawer = registry.performSave()
            }
        }

        val asked = phone.state.interaction

        /** Paused, the story names no question. The phone still holds the one that it has opened. */
        private fun question() = phone.state.interaction ?: asked

        fun numbered(
            place: Int,
            text: String,
        ) = words.text(LexKeys.ARGUMENT_NUMBERED, "index" to "$place", "text" to text)

        fun SpokenScreen.places(): List<String> =
            nodes().map { it.label }.filter { it.firstOrNull()?.isDigit() == true && NOON !in it && NINE !in it }

        fun SpokenScreen.put(
            place: Int,
            paper: String,
        ) {
            nodes().first { it.clickable && it.label.startsWith("$place. ") && it.label in places() }.activate()
            pick(paper)
        }
    }

    private fun atTheBoard(
        story: (EpisodePack) -> EpisodePack = ::argued,
        play: Desk.() -> Unit,
    ) = ToolSession(story).use { Desk(it).play() }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val SEEDS = 4
        const val NINE = "She left at nine."
        const val NOON = "The van came at noon."
        val attempt = CrossAttempt(playback = 1, index = 0, misses = 0)

        fun argued(source: EpisodePack) = asked(source, TWO)

        /** The same question under the same number, but it comes before the second paper and knows only one sentence. */
        fun early(source: EpisodePack) = asked(source, ONE)

        private fun asked(
            source: EpisodePack,
            read: Int,
        ): EpisodePack {
            val pins = listOf(source.pins.first(), source.pins.last())
            val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
            val grants = pins.map { Op.Grant(it.id) }
            val ops = listOf(room) + grants.take(read) + Op.Ask(0) + grants.drop(read) + Op.Lock("End", true)
            val order = pins.map { Target.Pin(it.id) }
            val options =
                listOf(
                    OptionDef("Right", targets = listOf(Target.Against(ClaimId("nine"), Target.Sequence(order)))),
                    OptionDef(
                        "Wrong",
                        result = ChoiceResult.WRONG,
                        targets = listOf(Target.Against(ClaimId("noon"), Target.Sequence(order.reversed()))),
                    ),
                )
            val ask = InteractionDef(Presentation.TOOL, "cross", Resolution.RETRY, "Evidence", null, options)
            val claims =
                listOf("nine" to NINE, "noon" to NOON).take(read).map { (id, words) ->
                    JsonObject(
                        mapOf("id" to JsonPrimitive(id), "from" to JsonPrimitive("message(nell, 23:50, \"$words\")")),
                    )
                }
            val direction = mapOf("choice.${read + 1}" to JsonObject(mapOf("claim" to JsonArray(claims))))
            return EpisodePack(source.header, ops, listOf(ask), pins = pins, direction = direction).withHashes()
        }
    }
}
