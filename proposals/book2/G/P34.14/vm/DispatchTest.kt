package studio.engine.vm

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.director.StageSleep
import studio.engine.director.schedule
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ProofRules
import studio.script.model.ir.*

internal val me = ContactId("me")
internal val header = PackHeader(TitleId("sample"), SeasonId("s"), 1, "test", StoryDate(2020, 1, 1), "")
internal val start = World(
    EpisodeKey(header.title, header.season, 1), Cast(listOf(Contact(me, "me", kind = ContactKind.ME))),
    me, ProofRules(), persistentMapOf(), false, persistentMapOf(), persistentSetOf(), persistentMapOf(),
    Inventory(), persistentMapOf(), persistentMapOf(), persistentSetOf(), Stats(), Rng(0L),
)

internal fun episode(outcome: List<Op>, vararg suffix: Op): EpisodePack {
    val option = OptionDef("a", outcome = outcome)
    val choice = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "select", null, listOf(option))
    return EpisodePack(header, listOf(Op.Ask(0), *suffix), listOf(choice))
}

internal fun choose(pack: EpisodePack): Step {
    val opened = Vm.run(pack, start)
    assertEquals(Block.NeedsChoice(0), opened.block)
    assertTrue(opened.deliveries.isEmpty())
    return (Vm.apply(pack, opened.world, Input.Choose(0, 0)) as Outcome.Ok).value
}

class DispatchTest {
    private val card = Op.Sys(SysEvent("card", mapOf("series" to "a", "n" to "1")))
    private val absent = Op.Say(ContactId("missing"), Body.Text("x"))

    @Test fun cardCompletesAfterBothItemsBeforeSuffixAndSend() {
        val send = Op.Say(me, Body.Text("send"))
        val pack = episode(listOf(Op.Hold(1), card), Op.Hold(9), send, Op.Lock("", true))
        val step = choose(pack)
        val point = OutcomePoint(0, 0, 1, 1)
        assertEquals(Block.NeedsSend, step.block)
        assertEquals(listOf(OutcomeDelivery(4, point)), step.deliveries)
        assertEquals(5, step.emits.size)
        val sleep = StageSleep(mapOf(point to 125L))
        val queue = ArrayDeque<() -> Unit>()
        val seen = mutableListOf<Emit>()
        lateinit var token: StageSleep.Opening
        var input = false
        sleep.schedule(step.emits, step.deliveries,
            { event -> queue.add { seen.add(event) } },
            { begin -> queue.add { token = begin() } },
            { queue.add { input = true } },
        )
        fun drain() {
            while (queue.isNotEmpty() && sleep.canReveal) queue.removeFirst()()
        }
        drain()
        assertEquals(step.emits.take(4), seen)
        assertTrue(!input && sleep.dark(token, 200) && !sleep.wake(token, 324))
        drain()
        assertTrue(!input && seen.size == 4 && sleep.wake(token, 325))
        drain()
        assertTrue(input && seen == step.emits && !sleep.wake(token, 326))
        val sent = (Vm.apply(pack, step.world, Input.Send) as Outcome.Ok).value
        assertTrue(sent.deliveries.isEmpty() && sent.block == Block.Ended)
    }

    @Test fun absentSpeakerDoesNotCompleteFinalInstruction() {
        val step = choose(episode(listOf(Op.Hold(1), absent), Op.Lock("", true)))
        assertEquals(Block.Faulted, step.block)
        assertEquals(Cursor(1, OutcomeFrame(0, 0, 1)), step.world.cursor)
        assertTrue(step.deliveries.isEmpty())
    }

    @Test fun laterFaultDoesNotEraseEarlierBoundary() {
        val step = choose(episode(listOf(Op.Hold(1)), absent))
        assertEquals(Block.Faulted, step.block)
        assertEquals(listOf(OutcomeDelivery(2, OutcomePoint(0, 0, 0, 1))), step.deliveries)
        assertTrue(step.emits.last() is Emit.Faulted)
    }

    @Test fun privateReplayDoesNotPublish() {
        val pack = episode(listOf(card), Op.Lock("", true))
        val opened = Vm.run(pack, start)
        for (mode in listOf(Execution.Mode.REPLAY_PREFIX, Execution.Mode.HISTORY)) {
            val replay = Execution(pack, opened.world, mode)
            assertEquals(null, replay.runRecorded(Input.Choose(0, 0)))
            assertEquals(Block.Ended, replay.block)
            assertTrue(replay.deliveries.isEmpty())
        }
    }
}
