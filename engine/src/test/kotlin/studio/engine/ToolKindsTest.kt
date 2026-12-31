package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.Pace
import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.localToolOptions
import studio.engine.query.submitAnswer
import studio.engine.query.visibleCrossSubmission
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.engine.vm.offerOptions
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What every reader of the table does for every kind, frozen before the readers shared one table. */
internal class ToolKindsTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val ticket = Target.Pin(PinId("ticket"))

    private enum class Reader {
        ARGUES,
        ROAMS,
        TAKES_MESSAGES,
        HANDS_IN_PIECES,
        MISSES_UNNAMED,
        LIST_BY_MISSES,
        LIST_BY_DELAY,
    }

    /** Each kind with its default miss limit and the readers that let it through. A counted kind has a list once it is visible. */
    @Test
    fun everyReaderKeepsItsAnswerForEveryKind() {
        val expected =
            mapOf(
                "bench" to (DEFAULT_LIMIT to emptySet()),
                "case" to (DEFAULT_LIMIT to Reader.entries.toSet()),
                "chain" to (DEFAULT_LIMIT to Reader.entries.toSet()),
                "channel" to (DEFAULT_LIMIT to emptySet()),
                "clock" to (null to setOf(Reader.LIST_BY_MISSES, Reader.LIST_BY_DELAY)),
                "compare" to (DEFAULT_LIMIT to setOf(Reader.ARGUES, Reader.LIST_BY_MISSES, Reader.LIST_BY_DELAY)),
                "cross" to (DEFAULT_LIMIT to Reader.entries.toSet()),
                "devices" to (null to emptySet()),
                "exhibit" to (DEFAULT_LIMIT to Reader.entries.toSet()),
                "field" to (null to emptySet()),
                "film" to (DEFAULT_LIMIT to emptySet()),
                "leak" to (DEFAULT_LIMIT to setOf(Reader.ROAMS)),
                "objection" to (null to emptySet()),
                "place" to (DEFAULT_LIMIT to emptySet()),
                "plea" to (null to emptySet()),
                "search" to (DEFAULT_LIMIT to emptySet()),
                "statement" to (null to setOf(Reader.ROAMS)),
                "timeline" to (DEFAULT_LIMIT to setOf(Reader.ROAMS)),
                "unlock" to (DEFAULT_LIMIT to emptySet()),
                "unknown" to (null to emptySet()),
            )
        val seen =
            expected.mapValues { (kind, _) ->
                val pack = ask(kind)
                val limit = (NONE..LONG_PATIENCE).firstOrNull { pack.offerOptions(FIRST, it) }
                limit to Reader.entries.filter { it.lets(kind) }.toSet()
            }
        assertEquals(expected, seen)
    }

    private fun Reader.lets(kind: String): Boolean =
        when (this) {
            Reader.ARGUES -> play(ask(kind)) { director.argumentView(it, prompt(it)) != null }
            Reader.ROAMS -> play(ask(kind)) { prompt(it).roams }
            Reader.TAKES_MESSAGES -> play(ask(kind)) { director.argumentMessage(it, thread.id, lastRow(it)) != null }
            Reader.HANDS_IN_PIECES -> play(ask(kind)) { director.visibleCrossSubmission(it, answer(ticket)) }
            Reader.MISSES_UNNAMED -> play(ask(kind)) { director.submitAnswer(it, answer(Target.Thread(thread.id))) {} }
            Reader.LIST_BY_MISSES -> play(ask(kind, "missLimit" to LIMIT)) { opens(it, LIMIT, NO_TIME) }
            Reader.LIST_BY_DELAY -> play(ask(kind, "optionDelayMs" to DELAY_MS)) { opens(it, NONE, DELAY_MS) }
        }

    private fun SessionClock.opens(
        frame: SessionState,
        misses: Int,
        elapsedMs: Long,
    ): Boolean {
        assertTrue(director.localToolOptions(frame, NONE, NO_TIME).isEmpty())
        return director.localToolOptions(frame, misses, elapsedMs).isNotEmpty()
    }

    private fun answer(target: Target) = Input.Submit(FIRST, target)

    private fun prompt(frame: SessionState) = assertNotNull(frame.interaction)

    private fun lastRow(frame: SessionState): Int {
        val rows = frame.view.items(chat)
        return rows.last { it is Item.Bubble }.seq
    }

    private fun ask(
        kind: String,
        vararg rule: Pair<String, Number>,
    ): EpisodePack {
        val me =
            fixture.first.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        val sender = thread.members.first { it != me }
        val options = listOf(OptionDef("Ticket", targets = listOf(ticket)))
        val question = InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Which?", null, options)
        val before =
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("Platform ticket")),
                Op.Grant(ticket.id, GrantMode.AUTO),
            )
        val shape = mapOf("form" to JsonPrimitive("pick"), "artifact" to JsonPrimitive("pins(ticket)"))
        val rules = rule.associate { (name, value) -> name to JsonPrimitive(value) }
        return EpisodePack(
            fixture.second.header,
            before + Op.Ask(FIRST) + Op.Lock("End", true),
            listOf(question),
            pins = listOf(PinDef(ticket.id, "Ticket", "")),
            direction = mapOf("choice.${before.size}" to JsonObject(shape + rules)),
        )
    }

    private fun play(
        episode: EpisodePack,
        look: SessionClock.(SessionState) -> Boolean,
    ): Boolean =
        (fixture.first to episode).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            time.look(time.director.state.value)
        }

    private companion object {
        const val FIRST = 0
        const val NONE = 0
        const val LIMIT = 2
        const val DEFAULT_LIMIT = 3
        const val LONG_PATIENCE = 9
        const val NO_TIME = 0L
        const val DELAY_MS = 900L
    }
}
