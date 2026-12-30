package studio.engine.query

import kotlinx.serialization.json.JsonObject
import studio.engine.sample
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.FlagId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.WatchTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The road from the pack through the running session to the public queries, with the order of rows that it keeps itself. */
internal class WatchSessionTest {
    private val pack = sample("p53").second
    private val cast = sample("p53").first.cast
    private val me = cast.contacts.first { it.kind == ContactKind.ME }.id
    private val cut = asksFor("CUT")
    private val asked = asksFor("ASKED")

    /** The conversation in which she is told to look where her account is open. */
    private val chat =
        pack.ops
            .takeWhile { it != Op.Ask(cut) }
            .filterIsInstance<Op.Enter>()
            .last()
            .let { enter -> cast.threads.first { OpContext.InThread(it.id) == enter.context } }
    private val reader = cast.contacts.first { it.id !in chat.members && it.kind == ContactKind.PERSON }.id

    private fun asksFor(flag: String): Int =
        pack.interactions.indexOfFirst { question -> question.options.any { FlagId(flag) in it.flags } }

    @Test
    fun theSignsOfARealEveningGoWithTheCut() {
        val open = frames(mapOf(asked to YES, cut to NO))
        val shut = frames(mapOf(asked to YES, cut to OUT))
        assertTrue(open.last { it.live() }.reads(), "nobody shut him out")
        assertTrue(shut.first { it.live() }.reads())
        val after = shut.dropWhile { it.reads() || !it.live() }
        assertTrue(after.isNotEmpty() && after.none { it.reads() || Watch.sign(it, chat.id) != null })
        for (frame in open + shut) {
            val sign = Watch.sign(frame, chat.id) ?: continue
            val line =
                frame.view
                    .items(OpContext.InThread(chat.id))
                    .filterIsInstance<Item.Bubble>()
                    .last()
            assertEquals(me, line.from)
            val here = frame.director.presence[chat.id]?.online == true
            assertEquals(if (here) Watch.Sign.AGAIN else Watch.Sign.ALONE, sign)
        }
        assertEquals(setOf(Watch.Sign.AGAIN, Watch.Sign.ALONE), open.mapNotNull { Watch.sign(it, chat.id) }.toSet())
        val rows = Watch.devices(open.last { it.live() })
        assertEquals(listOf("SM-T510", "Halt"), rows.map { it.name })
        assertEquals(listOf(false, true), rows.map { it.app })
        val holder = cast.contacts.first { it.name == "Papa" }.id
        val written = cast.threads.flatMap { open.last().view.items(OpContext.InThread(it.id)) }
        val last = written.filterIsInstance<Item.Bubble>().last { it.from == holder }
        assertEquals(last.at, rows.first().active, "his own tablet does not look like somebody else's")
        assertEquals(
            "18:14",
            rows
                .first()
                .active
                ?.clock
                ?.format(),
        )
    }

    /** From 18:24 to nine her phone lies in the locker. All that time her account is online, and she is not. */
    @Test
    fun whileHerPhoneIsLockedAwayOnlyHerAccountIsOnline() {
        val evening = frames(mapOf(asked to YES, cut to NO)).filter { it.live() }
        val away = evening.filter { it.minute() in LEFT..<BACK }
        assertEquals(setOf(Watch.Sign.ALONE), away.mapNotNull { Watch.sign(it, chat.id) }.toSet())
        assertEquals(Watch.Sign.ALONE, Watch.sign(away.last(), chat.id), "it stands until she has her phone back")
        assertTrue(evening.any { it.minute() >= BACK && Watch.sign(it, chat.id) == Watch.Sign.AGAIN })
    }

    /** Minutes compare as they are written. */
    private fun SessionState.minute(): String =
        view.storyClock
            ?.clock
            ?.format()
            .orEmpty()

    @Test
    fun withoutTheTableTheSameEveningHasNoWatcher() {
        val nobody = mapOf(WatchTable.NAME to JsonObject(emptyMap()))
        KeyStory(pack.withTables(emptyMap(), nobody)).play(emptyMap()) {
            observe(director.state) { frame ->
                assertNull(Watch.sign(frame, chat.id))
                assertTrue(Watch.readersOf(frame, chat.id).isEmpty() && Watch.devices(frame).isEmpty())
            }
        }
    }

    private fun SessionState.live() = view.items(OpContext.InThread(chat.id)).isNotEmpty()

    private fun SessionState.reads() = Watch.readersOf(this, chat.id) == setOf(reader)

    private fun frames(answers: Map<Int, Int>): List<SessionState> =
        buildList { KeyStory().play(answers) { observe(director.state, ::add) } }

    /** Options of the two questions: ask about her laptop, and then tell her to look or say nothing. */
    private companion object {
        const val YES = 1
        const val OUT = 0
        const val NO = 1
        const val LEFT = "18:24"
        const val BACK = "21:02"
    }
}
