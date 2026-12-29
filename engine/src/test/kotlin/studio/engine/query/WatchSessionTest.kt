package studio.engine.query

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.sample
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.FlagId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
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
    private val friend = chat.members.first { it != me }
    private val reader = cast.contacts.first { it.id !in chat.members && it.kind == ContactKind.PERSON }.id

    private val watched =
        pack.withTables(
            WatchTable(
                listOf(
                    WatchRule(
                        "lamp",
                        reader,
                        friend,
                        listOf(chat.id),
                        WatchWay.LINKED,
                        given = flags("-CUT"),
                        past = true,
                    ),
                    WatchRule("slate", me, me, emptyList(), WatchWay.LINKED),
                ),
            ).let { mapOf(WatchTable.TABLE.name to WatchTable.TABLE.encode(it)) },
            mapOf("watch.slate" to JsonObject(mapOf("name" to JsonPrimitive("Slate")))),
        )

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
        assertEquals(listOf("Slate"), Watch.devices(open.last { it.live() }).map { it.name })
    }

    @Test
    fun aTitleWithoutTheTableHasNoWatcher() {
        KeyStory().play(emptyMap()) {
            observe(director.state) { frame ->
                assertNull(Watch.sign(frame, chat.id))
                assertTrue(Watch.readersOf(frame, chat.id).isEmpty() && Watch.devices(frame).isEmpty())
            }
        }
    }

    private fun SessionState.live() = view.items(OpContext.InThread(chat.id)).isNotEmpty()

    private fun SessionState.reads() = Watch.readersOf(this, chat.id) == setOf(reader)

    private fun frames(answers: Map<Int, Int>): List<SessionState> =
        buildList { KeyStory(watched).play(answers) { observe(director.state, ::add) } }

    /** Options of the two questions: ask about her laptop, and then tell her to look or say nothing. */
    private companion object {
        const val YES = 1
        const val OUT = 0
        const val NO = 1
    }
}
