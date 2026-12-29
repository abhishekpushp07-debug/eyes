package studio.engine

import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.vm.given
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What was handed in is quoted later, so a restored and a finished episode must both still know it. */
internal class GivenAnswerTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val ticket = Target.Pin(PinId("ticket"))
    private val words = Target.Message(thread.id, "platform")
    private val whole = Target.Message(thread.id, "Platform ticket")
    private val start get() = Vm.run(pack, World.start(fixture.first, pack)).world
    private var pack = fixture.second

    @Test
    fun aComposedPaperKeepsEveryClauseAndItsOrder() {
        val terms = ClauseTerms(listOf(listOf("saw")))
        ask("statement", ClauseTarget(listOf("saw"), terms))
        val paper = ClauseTarget(listOf("~nine", "saw", "rain"))
        assertKept(paper, Input.Submit(FIRST, ClauseTarget(listOf("heard"))), Input.Submit(FIRST, paper))
    }

    @Test
    fun oneOfSeveralAcceptedThingsIsKeptByItsNumber() {
        val held = Target.Against(ClaimId("then"), words)
        ask("exhibit", SetOf(setOf(ticket)), held, words)
        assertKept(SetOf(setOf(ticket)), Input.Submit(FIRST, SetOf(setOf(ticket))))
        assertKept(held, Input.Submit(FIRST, Target.Against(ClaimId("then"), whole)))
        assertKept(words, Input.Submit(FIRST, whole))
        assertKept(words, Input.Submit(FIRST, Target.Pick(LAST)))
    }

    @Test
    fun whatTheOptionAlreadySaysIsNotWrittenTwice() {
        ask("search", words, Target.Thread(ThreadId("elsewhere")))
        assertKept(null, Input.Submit(FIRST, whole))
        ask("exhibit", words)
        assertKept(null, Input.Submit(FIRST, whole))
        assertKept(null, Input.Choose(FIRST, FIRST))
    }

    /** Several crews add a number of their own to the codes of a finished episode. Two of the same would read as each other. */
    @Test
    fun noTwoKindsOfInputShareANumber() {
        val other = setOf("ZERO", "ANY", "FILE")
        val numbers =
            ReplayCodes::class.java.declaredFields
                .filter { it.type == Int::class.java && Modifier.isStatic(it.modifiers) && it.name !in other }
                .associate { field ->
                    field.isAccessible = true
                    field.name to field.getInt(null)
                }
        assertTrue("LAID" in numbers && "ANSWER" in numbers)
        assertEquals(numbers.size, numbers.values.toSet().size, "$numbers")
        assertTrue(numbers.values.all { it < FIRST })
    }

    private fun assertKept(
        expected: Target?,
        vararg inputs: Input,
    ) {
        var world = start
        var journal = Journal()
        for (input in inputs) {
            val step = assertNotNull(Vm.apply(pack, world, input).getOrNull(), "$input")
            journal = journal.append(input, world, step)
            world = step.world
        }
        assertEquals(expected, world.given(pack, FIRST))
        assertEquals(world, replay(journal))
        val result = assertNotNull(world.result)
        val codes =
            ReplayCodes(
                fixture.first,
                pack,
                result,
            ).record(CurrentEpisode(world.episode, "", "", journal = journal))
        val again = replay(ReplayCodes(fixture.first, pack, result.copy(replay = codes)).journal())
        assertEquals(expected, again.given(pack, FIRST))
        assertNull(again.pending.interaction)
    }

    private fun replay(journal: Journal): World =
        journal.inputs.fold(start) { world, input ->
            assertNotNull(Vm.applyRecorded(pack, world, input).getOrNull(), "$input").world
        }

    private fun ask(
        kind: String,
        vararg accepted: Target,
    ) {
        val options = listOf(OptionDef("That", targets = accepted.toList()))
        val question = InteractionDef(Presentation.TOOL, kind, Resolution.COMMIT, "Which?", null, options)
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(thread.id)),
                Op.Say(thread.members.last(), Body.Text(whole.fragment)),
                Op.Grant(ticket.id, GrantMode.AUTO),
                Op.Ask(FIRST),
                Op.Lock("End", true),
            )
        pack =
            studio.script.model.ir
                .EpisodePack(
                    fixture.second.header,
                    ops,
                    listOf(question),
                    pins = listOf(PinDef(ticket.id, "Ticket", "")),
                ).withHashes()
    }

    private companion object {
        const val FIRST = 0
        const val LAST = 2
    }
}
