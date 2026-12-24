package studio.ui.phone

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.PreviewSource
import studio.ui.phone.notify.PreviewSurface
import studio.ui.phone.notify.Previews
import studio.ui.phone.notify.ThreadReadState

internal class AttemptEpisode(
    number: Int,
) {
    private val ref = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val root = "build/titles/$ref"
    private val name = number.toString().padStart(2, '0')
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e$name.pack")).getOrNull())

    fun open(select: (InteractionDef) -> Boolean): Pair<Int, Step> {
        val index = pack.interactions.indexOfFirst(select)
        check(index >= 0) { "interaction missing" }
        var step = Vm.run(pack, World.start(title, pack))
        repeat(300) {
            if (step.block == Block.NeedsChoice(index)) return index to step
            step = pack.accept(step, advance(step))
        }
        error("no interaction before limit")
    }

    fun firstReminder(): Pair<Emit.ItemAdded, Emit.ItemAdded> {
        val initial = World.start(title, pack)
        var step = Vm.run(pack, initial)
        var journal = Journal()

        fun reminder(at: Step) =
            at.emits
                .filterIsInstance<Emit.ItemAdded>()
                .firstOrNull { (it.item as? Item.Pill)?.event?.kind == "reminder" }
        repeat(300) {
            val event = reminder(step)
            if (event != null) {
                val replayed = Replayer.replay(pack, initial, journal)
                check(replayed is ReplayResult.Finished)
                return event to checkNotNull(reminder(replayed.step))
            }
            val input = advance(step)
            step = pack.accept(step, input)
            journal = journal.append(input)
        }
        error("no reminder before limit")
    }

    private fun advance(step: Step): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val choice = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        if (choice == null) {
            val page = (step.block as? Block.NeedsPage)?.page
            if (page == null) {
                check(step.block == Block.NeedsSend) { "unhandled checkpoint" }
                return Input.Send
            }
            val definition = pack.pages[page]
            val blanks = definition.lines.flatten().filterIsInstance<PagePart.Blank>()
            return Input.Fill(page, blanks.map { definition.bank.indexOf(it.answer) })
        }
        val options = pack.interactions[choice].options
        val available = options.indices.filterNot { it in pending.attempt(choice).tried }
        val answer =
            available.firstOrNull { options[it].result == ChoiceResult.RIGHT }
                ?: available.first { options[it].result == ChoiceResult.PARTIAL }
        return Input.Choose(choice, answer)
    }
}

internal fun EpisodePack.accept(
    before: Step,
    input: Input,
): Step {
    val next = checkNotNull(Vm.apply(this, before.world, input).getOrNull()) { "unexpected rejection" }
    check(next.block != Block.Faulted && Invariants.check(this, next.world).isEmpty()) { "invalid state" }
    return next
}

internal typealias NoticeRow = Arrival<ThreadId>

// Private probe input only. The test explicitly selects a revealed prefix and incoming text bubbles.
// No interaction, option or result text is used to construct a notice.
internal fun Step.selectedText(through: Int): List<NoticeRow> {
    if (block == Block.Faulted) return emptyList()
    return emits.filterIsInstance<Emit.ItemAdded>().mapNotNull { added ->
        val id = (added.context as? OpContext.InThread)?.id ?: return@mapNotNull null
        val line = added.item as? Item.Bubble ?: return@mapNotNull null
        if (line.seq > through || line.from == world.player) return@mapNotNull null
        val text = (line.body as? Body.Text)?.text ?: return@mapNotNull null
        val sender =
            world.cast.contacts
                .single { it.id == line.from }
                .name
        val preview = Previews.text(PreviewSource(text), PreviewSurface.BANNER)
        Arrival(line.seq.toLong(), id, sender, preview)
    }
}

internal fun Step.surface(
    rows: List<NoticeRow>,
    focused: ThreadId? = null,
    previous: NotificationCenter<ThreadId> = NotificationCenter(),
    nowMs: Long = 0L,
): NotificationCenter<ThreadId> {
    val hosts = world.cast.threads.associate { it.id to it.host }
    val states =
        rows.groupBy { it.context }.map { (id, notices) ->
            ThreadReadState(hosts.getValue(id), id, notices.map { it.seq })
        }
    val input = NoticeSelection(rows, Badges.counts(states), focused)
    return previous.advance(input, nowMs)
}

internal fun Step.checkSilent() {
    val display = surface(selectedText(world.seq))
    check(display.banner == null && display.lockStack.isEmpty() && display.badges.threads.isEmpty())
}
