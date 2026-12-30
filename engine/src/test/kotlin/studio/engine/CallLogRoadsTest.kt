package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.line
import studio.engine.CallStory.Companion.maa
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.director.RevealedWorld
import studio.engine.query.CallLog.Way
import studio.engine.query.calls
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Two calls in a row on every road: all that he can do with a ring, and all that the story can write behind it. */
internal class CallLogRoadsTest {
    private enum class Does(
        val role: String?,
    ) {
        PicksUp("answer"),
        SaysNo("decline"),
        Writes("message"),
        LetsItRing("ringout"),
        LetsTimeRunOut("decline"),
        IsNotAsked(null),
    }

    private enum class Behind { Nothing, Length, Voice }

    private data class Call(
        val who: Contact,
        val does: Does,
        val behind: Behind,
    ) {
        private val taken =
            does == Does.PicksUp || behind == Behind.Voice || (does == Does.IsNotAsked && behind == Behind.Length)
        val way =
            when {
                taken -> Way.Answered
                does == Does.SaysNo || does == Does.Writes -> Way.Declined
                else -> Way.Missed
            }
        val told get() = who.name to way
    }

    private val hers =
        line.run { ThreadDef(ThreadId("call-maa"), "call-maa", kind, maa.name, host, listOf(maa.id)) }

    @Test
    fun aCallThatHeTookIsNeverOneThatHeMissed() {
        val firsts = calls(ravi)
        val seconds = firsts + calls(maa)
        for (first in firsts) {
            for (second in seconds) {
                val views = evening(listOf(first, second))
                val told = views.map { view -> view.calls().map { it.who to it.way } }
                assertEquals(listOf(first.told, second.told), told.last(), "$first, then $second")
                val taken = views.map { view -> view.calls().filter { it.way == Way.Answered }.map { it.rows.first } }
                assertTrue(taken.zipWithNext().all { (before, now) -> now.containsAll(before) }, "$first, then $second")
            }
        }
    }

    /** Behind a call that is told to its end the line speaks of another one, and the one that he took stays taken. */
    @Test
    fun onlyALineOfTheStoryTellsOfAMissedCallAfterOneThatHeTook() {
        for (call in calls(ravi)) {
            val log = evening(listOf(call), event("missed", more = arrayOf("n" to "1"))).last().calls()
            val over = call.way == Way.Answered || call.behind != Behind.Nothing
            val again = listOf(ravi.name to Way.Missed).filter { over }
            assertEquals(listOf(call.told) + again, log.map { it.who to it.way }, "$call")
        }
    }

    private fun calls(who: Contact): List<Call> =
        Does.entries.flatMap { does -> Behind.entries.map { Call(who, does, it) } }

    /** What he has seen after every row of the evening. */
    private fun evening(
        calls: List<Call>,
        vararg after: Op,
    ): List<RevealedWorld> {
        val ops = mutableListOf<Op>()
        val questions = mutableListOf<InteractionDef>()
        val inputs = mutableListOf<Input>()
        val roles = mutableMapOf<String, JsonObject>()
        for (call in calls) {
            ops += event("incoming", call.who)
            if (call.does.role != null) {
                roles["choice.${ops.size}"] = ring(call.does.role)
                ops += Op.Ask(questions.size)
                val late = call.does == Does.LetsTimeRunOut
                inputs += if (late) Input.Timeout(questions.size) else Input.Choose(questions.size, FIRST)
                questions += question
            }
            ops += call.written()
        }
        val sample = CallStory(emptyList())
        val title = sample.title.run { copy(cast = Cast(cast.contacts, cast.threads + hers)) }
        val pack = EpisodePack(sample.pack.header, ops + after + Op.Lock("", true), questions, direction = roles)
        val start = CheckedVm.run(pack, World.start(title, pack)).world
        val end = inputs.fold(start) { now, input -> checkNotNull(CheckedVm.apply(pack, now, input).getOrNull()).world }
        return (FIRST until end.nextSeq).map { RevealedWorld(end, it, pack) }
    }

    private fun Call.written(): List<Op> {
        val said = listOf(Op.Enter(OpContext.InThread(ThreadId("call-${who.id.value}"))), who.says("Zebra"))
        return when (behind) {
            Behind.Nothing -> emptyList()
            Behind.Length -> listOf(ended(who))
            Behind.Voice -> said + ended(who)
        }
    }

    private fun ring(role: String): JsonObject {
        val other = if (role == Does.PicksUp.role) Does.SaysNo.role else Does.PicksUp.role
        return JsonObject(
            mapOf(
                "call" to JsonArray(listOf(role, other).map(::JsonPrimitive)),
                "deadline" to JsonPrimitive(SECONDS),
            ),
        )
    }

    private companion object {
        const val FIRST = 0
        const val SECONDS = 8
        val options = listOf("One", "Other").map { OptionDef(it, null, ChoiceResult.RIGHT) }
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "It rings.", null, options)
    }
}
