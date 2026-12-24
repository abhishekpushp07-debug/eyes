package studio.ui.phone

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.AttemptState
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.Unlock
import studio.ui.phone.notify.Announcement
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerGesture
import studio.ui.phone.notify.BannerHost
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test

/** Controlled legal instructions exercise the cross-thread stop that existing authored fixtures do not isolate. */
internal class ProofNoticeProbeTest {
    private val episode = AttemptEpisode(1)
    private val title = episode.title
    private val player =
        title.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val chats =
        title.cast.threads.filter {
            it.kind == ThreadKind.CHAT &&
                it.members.any { id ->
                    id != player
                }
        }
    private val from = chats.first().id
    private val other = chats.last().id
    private val sender = chats.first().members.first { it != player }
    private val pins = episode.pack.pins
    private val wrong = pins.drop(1).take(title.manifest.proof.patience)
    private val right = OptionDef("Answer", pins = listOf(pins.first().id))
    private val proof =
        InteractionDef(
            Presentation.PROOF,
            null,
            Resolution.PATIENCE,
            "Check",
            Anchor.LastFromContact(from),
            listOf(right),
        )
    private val ops =
        listOf(Op.Enter(OpContext.InThread(from))) + wrong.map { Op.Grant(it.id) } +
            listOf(
                Op.Say(sender, Body.Text("Anchor"), studio.kernel.StoryInstant(1L)),
                Op.Ask(0),
                Op.Enter(OpContext.InThread(other)),
                Op.Say(player, Body.Text("Waiting")),
                Op.Lock("End", true),
            )
    private val pack = EpisodePack(episode.pack.header, ops, listOf(proof), pins = pins)

    private fun setAside(): Step {
        check(other != from && wrong.size == title.manifest.proof.patience)
        val opened = Vm.run(pack, World.start(title, pack))
        check(opened.block == Block.NeedsChoice(0))
        check(opened.emits.any { it is Emit.PinGranted })
        check(opened.selectedText(opened.world.seq).size == 1)
        val aside = pack.accept(opened, Input.Dismiss(0))
        check(aside.block == Block.NeedsSend && aside.world.context == OpContext.InThread(other))
        aside.checkSilent()
        return aside
    }

    @Test
    fun replayKeepsBothSequentialRepliesAddressableWithoutRestartingDeadlines() {
        val original = wrong.fold(setAside()) { step, pin -> pack.accept(step, Input.Present(0, pin.id)) }
        val journal =
            wrong.fold(
                Journal().append(Input.Dismiss(0)),
            ) { log, pin -> log.append(Input.Present(0, pin.id)) }
        val replay = Replayer.replay(pack, World.start(title, pack), journal)
        check(replay is ReplayResult.Finished)
        val replies = original.selectedText(original.world.seq)
        val rows = replay.step.selectedText(replay.step.world.seq)
        check(replies == rows && rows.size == 2)
        val first = rows.first()
        val last = rows.last()
        val initial = original.surface(replies, other)
        val waiting = replay.step.surface(rows, other, initial, 1199L)
        check(waiting == initial && waiting.queue.deadlineMs() == 1200L)
        check(waiting.banner == first)
        check(BannerHost(first).gesture(first.seq, BannerGesture.TAP) == BannerAction.Open(from))
        val spoken = Announcement().announce(first)
        check(spoken.announce(first) === spoken)
        val later = replay.step.surface(rows, other, waiting, 1200L)
        check(later.banner == last && later.queue.deadlineMs() == 5200L)
        check(BannerHost(last).gesture(last.seq, BannerGesture.TAP) == BannerAction.Open(from))
        check(BannerHost(last).gesture(first.seq, BannerGesture.TAP) == null)
        val complete = spoken.announce(last)
        check(complete !== spoken && rows.fold(complete) { state, row -> state.announce(row) } === complete)
        val hidden = replay.step.surface(rows, other, later, 5200L)
        check(hidden.banner == null && hidden.queue.pending.isEmpty())
        check(replay.step.surface(rows, other, hidden, 9000L).banner == null)
        check(hidden.lockStack.single().count == 2 && hidden.badges.threads[from] == 2)
    }

    @Test
    fun lockPressPreservesOlderHitTargetWhileShadeRetainsBothReplies() {
        val end = wrong.fold(setAside()) { step, pin -> pack.accept(step, Input.Present(0, pin.id)) }
        val replies = end.selectedText(end.world.seq)
        val first = replies.first()
        val second = replies.last()
        val short = end.surface(listOf(first))
        val both = end.surface(replies)
        val minute = checkNotNull(end.world.clock)
        val touched = LockScreen(minute, short.lockStack).press().copy(rows = both.lockStack)
        check(touched.visibleRows.single().newest == first)
        check(touched.tap(first.seq) == Unlock.Open(from))
        check(touched.release().tap(first.seq) == null)
        check(touched.release().tap(second.seq) == Unlock.Open(from))
        val selection = NoticeSelection(replies + replies, both.badges, locked = true)
        val stack = both.advance(selection, 1300L)
        check(stack.banner == null && stack.lockStack == both.lockStack)
        check(stack.advance(selection.copy(locked = false), 2600L).banner == null)
        val sorted = shadeGroups(selection.notices, selection.focus, { it.seq }, { it.context })
        check(sorted.single() == listOf(second, first))
    }

    @Test
    fun aSetAsideProofWithoutADeadlineRejectsTimeout() {
        val aside = setAside()
        check(Vm.apply(pack, aside.world, Input.Timeout(0)).getOrNull() == null)
        val prompt = checkNotNull(aside.world.interactionView(pack, 0))
        check(!prompt.dismissible && prompt.options.isEmpty())
        aside.checkSilent()
    }

    @Test
    fun timedDialogClosureDoesNotProduceAnArrival() {
        val dialog = InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Pick", null, listOf(OptionDef("OK")))
        val fields = JsonObject(mapOf("deadline" to JsonPrimitive(10)))
        val timed =
            EpisodePack(
                episode.pack.header,
                listOf(
                    Op.Ask(0),
                    Op.Enter(OpContext.InThread(other)),
                    Op.Say(player, Body.Text("Later")),
                    Op.Lock("End", true),
                ),
                listOf(dialog),
                direction = mapOf("choice.0" to fields),
            )
        val opened = Vm.run(timed, World.start(title, timed))
        val closed = timed.accept(opened, Input.Timeout(0))
        check(Emit.Closed(0, CloseReason.TIMED_OUT) in closed.emits)
        check(closed.world.interactionView(timed, 0) == null)
        check(closed.world.seq == opened.world.seq && closed.block == Block.NeedsSend)
        closed.checkSilent()
    }

    @Test
    fun exhaustionRepliesBelongToTheirOriginalChatEvenWhenAnotherChatIsAwaitingSend() {
        var step = setAside()
        for (pin in wrong) {
            val next = pack.accept(step, Input.Present(0, pin.id))
            check(next.block == Block.NeedsSend && next.world.context == OpContext.InThread(other))
            check(next.emits.any { it is Emit.PatienceChanged })
            check(next.selectedText(step.world.seq).isEmpty())
            check(next.selectedText(next.world.seq).all { it.context == from })
            step = next
        }
        check(
            step.world.pending
                .attempt(0)
                .state == AttemptState.EXHAUSTED,
        )
        check(Emit.Closed(0, CloseReason.EXHAUSTED) in step.emits)
        val replies = step.selectedText(step.world.seq)
        check(replies.size == 2 && replies.first().seq < replies.last().seq)
        val first = step.surface(replies.take(1), focused = other)
        val both = step.surface(replies, other, first, nowMs = 100L)
        check(both.badges.threads == mapOf(from to 2))
        check(both.lockStack.single().count == 2 && both.lockStack.single().newest == replies.last())
        check(both.banner == replies.first())
        val next = step.surface(replies, other, both, nowMs = 1200L)
        check(next.banner == replies.last())
        val focused = step.surface(replies, from, next, nowMs = 1300L)
        check(focused.banner == null && focused.lockStack.isEmpty())
        check(focused.badges == next.badges)
        check(Vm.apply(pack, step.world, Input.Present(0, wrong.last().id)).getOrNull() == null)
    }
}
