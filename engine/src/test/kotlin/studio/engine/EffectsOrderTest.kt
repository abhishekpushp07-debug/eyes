package studio.engine

import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.Anchor
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.MeterChange
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

internal class EffectsOrderTest {
    private val fixture = sample()
    private val base = fixture.second
    private val start = World.start(fixture.first, base).copy(showActions = false)
    private val meter =
        fixture.first.manifest.meters
            .first()
    private val flags = listOf(FlagId("READ"), FlagId("UNDERSTOOD"))
    private val changes = flags.map { Emit.FlagSet(it) } + Emit.MeterChanged(meter.id, meter.start, meter.max)
    private val pause = Op.Hold(ONE)
    private val end = Op.Lock("End", true)

    @Test
    fun effectsPrecedeClosureAndCorrectionNeverCloses() {
        val options =
            listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG).map { result ->
                OptionDef(
                    result.name,
                    result = result,
                    flags = flags,
                    meters = listOf(MeterChange(meter.id, Int.MAX_VALUE)),
                    outcome = listOf(pause),
                )
            }
        val ask = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "Pick", null, options)
        val pack = EpisodePack(base.header, listOf(Op.Ask(FIRST), end), listOf(ask))
        val opened = CheckedVm.run(pack, start).world
        val resolved = validStep(pack, opened, Input.Choose(FIRST, FIRST))
        val closed = Emit.Closed(FIRST, CloseReason.CHOSEN)
        val expected =
            changes + closed + Emit.Held(ONE) + Emit.Locked(end.text, true) +
                Emit.Ended(checkNotNull(resolved.world.result))
        assertEquals(expected, resolved.emits.toList())
        val correction = validStep(pack, opened, Input.Choose(FIRST, ONE))
        assertEquals(changes + Emit.Held(ONE), correction.emits.toList())
    }

    @Test
    fun wrongProofSpendsPatienceBeforeItsReply() {
        val thread =
            start.cast.threads
                .first { it.members.any { id -> id != start.player } }
                .id
        val pin = base.pins.first().id
        val option = OptionDef("Try", result = ChoiceResult.WRONG, pins = listOf(pin), outcome = listOf(pause))
        val ask =
            InteractionDef(
                Presentation.PROOF,
                null,
                Resolution.PATIENCE,
                "Show",
                Anchor.LastFromContact(thread),
                listOf(option),
            )
        val ops = listOf(Op.Enter(OpContext.InThread(thread)), Op.Grant(pin), Op.Ask(FIRST), end)
        val pack = EpisodePack(base.header, ops, listOf(ask), pins = base.pins)
        val opened = CheckedVm.run(pack, start).world
        val contact = checkNotNull(opened.pending.attempt(FIRST).anchor).contact
        val wrong = validStep(pack, opened, Input.Present(FIRST, pin))
        val spent = Emit.PatienceChanged(contact, opened.patience.getValue(contact).dec())
        assertEquals(listOf<Emit>(spent, Emit.Held(ONE)), wrong.emits.toList())
        assertEquals(
            listOf(pin),
            wrong.world.pending
                .attempt(FIRST)
                .pins
                .toList(),
        )
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
    }
}
