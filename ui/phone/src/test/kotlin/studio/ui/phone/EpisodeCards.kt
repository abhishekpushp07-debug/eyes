package studio.ui.phone

import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.NotebookReader
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.CardId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.cards.CardCollection
import studio.ui.phone.cards.CardReveals
import studio.ui.phone.cards.EarnedCard
import studio.ui.phone.cards.PrintedCard

/** The oracle reads the two authored events. The actor and shelf read only the live playback. */
internal class EpisodeCards : AutoCloseable {
    private val plan = OpeningPlan()
    private val slot = OpeningSlot(plan)
    private var session = slot.open()
    private val reader = NotebookReader(session, plan.title.manifest)
    private val threads =
        plan.title.cast.threads
            .map { OpContext.InThread(it.id) }
    private val state get() = session.state.value
    val cues = mutableListOf<String>()
    val shelf get() = CardCollection(plan.title, state)
    val expected =
        plan.pack.ops
            .filterIsInstance<Op.Sys>()
            .filter { it.event.kind == "card" }
            .map { row ->
                val fields = row.event.fields
                PrintedCard(fields.getValue("series"), fields.getValue("n").toInt(), fields.getValue("text"))
            }
    val award = expected.last().let { EarnedCard(CardId(it.series), it.number, it.text) }
    val label =
        plan.title.manifest.cardSeries
            .single { it.id == award.series }
            .label
    val thread get() = (state.director.focus as OpContext.InThread).id

    private fun reveals(): CardReveals {
        val owner = CardReveals(session, threads, cues::add)
        slot.timer.scope.launch { owner.observe() }
        return owner
    }

    fun earnSecond(): CardReveals {
        check(shelf.awards.isEmpty())
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        val owner = reveals()
        repeat(LIMIT) {
            slot.timer.advanceUntilIdle()
            check(state.lastRejection == null) { "Rejected at input ${state.committedInputs}" }
            if (shelf.awards.size == SECOND) return owner
            session.intent(next())
        }
        error("No second award by input ${state.committedInputs}")
    }

    private fun next(): Intent {
        val screen = state.director
        return when {
            screen.locked -> Intent.Unlock(screen.notices.lastOrNull())
            screen.mode == DirectorMode.WAITING_FOCUS -> Intent.Focus(screen.notices.last().context)
            reader.badged(state) -> sign()
            else -> Intent.Play(answer())
        }
    }

    private fun sign(): Intent {
        val app =
            plan.title.manifest.apps
                .single { it.kind == "ledger" }
        val page = reader.page(state) ?: return Intent.Focus(OpContext.InApp(app.id))
        val blanks =
            plan.pack.pages[page.number]
                .lines
                .flatten()
                .filterIsInstance<PagePart.Blank>()
        return Intent.Play(Input.Fill(page.number, blanks.map { page.bank.indexOf(it.answer) }))
    }

    private fun answer(): Input {
        state.view.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val prompt = state.interaction
        if (prompt?.present == Presentation.ACTION) {
            return Input.Act(prompt.actTargets.filterIsInstance<Target.Thread>().single())
        }
        if (state.director.ready != null) return Input.Send
        checkNotNull(prompt)
        val targets =
            plan.pack.interactions[prompt.index]
                .options
                .first()
                .targets
        return when {
            prompt.present == Presentation.PROOF -> {
                val pin = targets.filterIsInstance<Target.Pin>().first().id
                Input.Present(prompt.index, pin)
            }

            prompt.tool == "compare" -> {
                Input.Submit(prompt.index, targets.single())
            }

            else -> {
                Input.Choose(prompt.index, prompt.options.first { !it.tried }.index)
            }
        }
    }

    fun restore(): CardReveals {
        val focus = state.director.focus
        slot.flush(session)
        slot.release(session)
        session = slot.open()
        val restored = state.director
        check(!restored.locked && restored.focus == focus && restored.gate == null)
        return reveals()
    }

    override fun close() {
        slot.close()
    }

    private companion object {
        const val LIMIT = 128
        const val SECOND = 2
    }
}
