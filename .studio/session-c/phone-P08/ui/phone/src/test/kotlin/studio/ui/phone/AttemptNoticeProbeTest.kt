package studio.ui.phone

import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.phone.notify.Announcement
import studio.ui.phone.notify.PreviewSource
import studio.ui.phone.notify.PreviewSurface
import studio.ui.phone.notify.Previews
import kotlin.test.Test

internal class AttemptNoticeProbeTest {
    @Test
    fun missingToolTargetExposesNoAnswerOrBadge() {
        val episode = AttemptEpisode(1)
        val (index, open) = episode.open { it.present == Presentation.TOOL && it.tool == "search" }
        val submit = Input.Submit(index, Target.Text("probe miss"))
        val missed = episode.pack.accept(open, submit)
        check(missed.emits.single() is Emit.ToolMiss)
        check(missed.world.threads == open.world.threads && missed.block == open.block)
        check(
            missed.world.pending
                .attempt(index)
                .misses == open.world.pending
                .attempt(index)
                .misses + 1,
        )
        missed.checkSilent()
    }

    @Test
    fun aPlayerOnlyRetryAndAnInvalidResubmissionStaySilent() {
        val episode = AttemptEpisode(1)
        val (index, open) =
            episode.open { def ->
                def.resolve == Resolution.RETRY &&
                    def.options.any { it.result == ChoiceResult.WRONG && it.outcome.any { op -> op is Op.Say } }
            }
        val pick =
            episode.pack.interactions[index].options.indexOfFirst {
                it.result == ChoiceResult.WRONG && it.outcome.any { op -> op is Op.Say }
            }
        val input = Input.Choose(index, pick)
        val wrong = episode.pack.accept(open, input)
        check(wrong.block == open.block && wrong.emits.none { it is Emit.Closed })
        check(
            wrong.emits.filterIsInstance<Emit.ItemAdded>().any {
                (it.item as? Item.Bubble)?.from == wrong.world.player
            },
        )
        check(Vm.apply(episode.pack, wrong.world, input).getOrNull() == null)
        wrong.checkSilent()
    }

    @Test
    fun onlyTheRevealedRetryReplyCanAnnounceAndFocusSuppressesIt() {
        val episode = AttemptEpisode(3)
        val (index, open) = episode.open { it.resolve == Resolution.RETRY }
        val choices = episode.pack.interactions[index].options
        val wrong = choices.indexOfFirst { it.result == ChoiceResult.WRONG }
        val retry = episode.pack.accept(open, Input.Choose(index, wrong))
        check(
            retry.world.pending
                .attempt(index)
                .state == AttemptState.OPEN,
        )
        check(retry.block == open.block && retry.emits.none { it is Emit.Closed })
        val prompt = checkNotNull(retry.world.interactionView(episode.pack, index))
        check(prompt.options.single { it.index == wrong }.tried)
        val message = retry.selectedText(retry.world.seq).single()
        val say = choices[wrong].outcome.filterIsInstance<Op.Say>().single { it.from != retry.world.player }
        val expected = (say.body as Body.Text).text
        check(message.preview == Previews.text(PreviewSource(expected), PreviewSurface.BANNER))
        val unseen = retry.surface(retry.selectedText(message.seq.toInt() - 1))
        check(unseen.banner == null && unseen.badges.threads.isEmpty())
        val exposed = retry.surface(listOf(message), previous = unseen)
        check(exposed.banner == message && exposed.lockStack.single().count == 1)
        check(exposed.badges.threads[message.context] == 1)
        val announced = Announcement().announce(message)
        val focused = retry.surface(listOf(message), message.context, exposed)
        check(focused.lockStack.isEmpty() && focused.banner == null)
        val left = retry.surface(listOf(message), previous = focused)
        check(left.banner == null && announced.announce(message) === announced)
        val right = choices.indexOfFirst { it.result == ChoiceResult.RIGHT }
        val accepted = episode.pack.accept(retry, Input.Choose(index, right))
        check(Emit.Closed(index, CloseReason.CHOSEN) in accepted.emits)
        check(accepted.world.interactionView(episode.pack, index) == null)
        check(accepted.selectedText(retry.world.seq).isEmpty())
        check(accepted.selectedText(accepted.world.seq).all { it.seq > message.seq })
    }

    @Test
    fun proofHintsNeverBecomeMessagePreviewsOrRevealAnAnswer() {
        val episode = AttemptEpisode(1)
        val (index, open) = episode.open { it.present == Presentation.PROOF }
        val before = checkNotNull(open.world.interactionView(episode.pack, index))
        val next = episode.pack.accept(open, Input.Hint(index))
        val after = checkNotNull(next.world.interactionView(episode.pack, index))
        check(next.emits.single() is Emit.HintRevealed)
        check(after.options.isEmpty() && after.hints == before.hints + 1)
        check(after.anchor == before.anchor && next.world.seq == open.world.seq)
        next.checkSilent()
    }

    @Test
    fun settingProofAsideReportsNoClosureOrNoticeUntilTheScriptAdvances() {
        val episode = AttemptEpisode(1)
        val (index, open) = episode.open { it.present == Presentation.PROOF }
        val dismissed = episode.pack.accept(open, Input.Dismiss(index))
        check(dismissed.block == Block.NeedsSend && dismissed.emits.isEmpty())
        check(
            index in dismissed.world.pending.optional &&
                dismissed.world.pending
                    .attempt(index)
                    .dismissed,
        )
        dismissed.checkSilent()
        val advanced = episode.pack.accept(dismissed, Input.Send)
        check(Emit.Closed(index, CloseReason.EXPIRED) in advanced.emits)
        check(
            advanced.world.pending
                .attempt(index)
                .state == AttemptState.EXPIRED,
        )
        check(advanced.selectedText(dismissed.world.seq).isEmpty())
        check(Vm.apply(episode.pack, advanced.world, Input.Dismiss(index)).getOrNull() == null)
    }
}
