package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.director.DirectorMode
import studio.engine.director.Receipt
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext

private const val SEED = 2505L
private const val POINTS = 40
private const val SETTLE = 28

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class AbuseRunTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun lostReaderRotationsAndInterruptionsPreserveTheJourney() {
        lateinit var trip: InterruptedRun
        SlicePlayer(frames) { stage, _ -> trip.surface(stage) }.use { player ->
            trip = InterruptedRun(player)
            player.boot()
            trip.play()
        }
        SliceAudio.verifyClosed()
    }
}

private class InterruptedRun(
    private val player: SlicePlayer,
) {
    private val reference = player.episode.simulate(SliceRoute.BEST)
    private val count = reference.inputs.size
    private val slots =
        buildMap<Int, Breakpoint?> {
            for (index in reference.inputs.indices) put(index, null)
            for (kind in Breakpoint.entries) put(count + kind.ordinal, kind)
        }
    private val plan = disturbancePlan(SEED, slots)
    private val checked = mutableSetOf<Int>()
    private val twin = SliceTwin(player.episode.title, reference.pack)

    fun play() =
        with(player) {
            progress = ::inFlight
            reference.inputs.forEachIndexed { index, input ->
                reachDecision()
                settle(SETTLE)
                check(state.committedInputs == index)
                if (hasSheet()) checkpoint(Breakpoint.SHEET)
                if (input == Input.Send && !visited(Breakpoint.VIEWER)) tryPhoto()
                interrupt(index)
                act(reference.pack, input)
                advanceUntil("commit $index") { state.committedInputs > index || state.lastRejection != null }
                check(state.committedInputs == index.inc() && state.lastRejection == null)
                twin.apply(input)
                check(session.debugHash() == twin.hash)
                inFlight()
                settle()
            }
            reachDecision()
            progress = null
            check(state.status == SessionStatus.EPISODE_ENDED)
            check(session.debugHash() == reference.hash)
            verifyDeliveries()
            check(checked == plan.keys && checked.size == POINTS) {
                "Unreached breakpoints: ${(plan.keys - checked).map{slots[it]}}"
            }
            check(plan.values.toSet() == Disturbance.entries.toSet())
            System.out.appendLine(
                "interruptions=${checked.size} seed=$SEED counts=${plan.values.groupingBy{it}.eachCount()}",
            )
            finishEpisode()
        }

    private fun verifyDeliveries() =
        with(player) {
            for ((id, thread) in reference.step.world.threads) {
                val actual = state.view.items(OpContext.InThread(id))
                check(actual == thread.items) { "Missing or duplicate delivery" }
            }
        }

    /** A later redraw can hide a lost or duplicate row. Check the published prefix at each interruption. */
    private fun SlicePlayer.checkDeliveryPrefix() {
        val view = state.view
        val threads = twin.step.world.threads
        for (thread in title.cast.threads) {
            val expected = threads[thread.id]?.items.orEmpty().takeWhile { it.seq <= view.revealed }
            check(view.items(OpContext.InThread(thread.id)) == expected) { "Delivery mismatch during interruption" }
        }
    }

    private fun inFlight() {
        val live = player.state.director
        when {
            live.receipts.containsValue(
                Receipt.SENT,
            ) && !visited(Breakpoint.SEND_RECEIPT) -> checkpoint(Breakpoint.SEND_RECEIPT)

            live.typing.isNotEmpty() -> checkpoint(Breakpoint.TYPING)

            live.mode == DirectorMode.HOLDING -> checkpoint(Breakpoint.HOLD)
        }
    }

    fun surface(stage: String) {
        when (stage) {
            "picker" -> {
                checkpoint(Breakpoint.PICKER)
            }

            "half" -> {
                val draft = checkNotNull(player.state.viewState.draft)
                check(draft.words.any { it == null } && draft.words.any { it != null })
                checkpoint(Breakpoint.PARTIAL_PAGE)
            }
        }
    }

    private fun SlicePlayer.tryPhoto() {
        val default = Lexicons.defaults.text(LexKeys.MEDIA_PHOTO_ALT, "sender" to "", "time" to "").substringBefore(',')
        val thumbnail =
            nodes().firstOrNull { row ->
                row.action() != null && row.labels().any { it == "PHOTO" || it.startsWith(default) }
            } ?: return
        press("open photo", thumbnail)
        settle(SETTLE)
        check(viewerOpen())
        checkpoint(Breakpoint.VIEWER)
        tap("close photo", "Close")
        settle(SETTLE)
        check(ShadowDialog.getLatestDialog()?.isShowing != true)
    }

    private fun SlicePlayer.viewerOpen() =
        ShadowDialog.getLatestDialog()?.isShowing == true &&
            nodes().any { it.action() != null && "Close" in it.labels() }

    private fun SlicePlayer.hasSheet() =
        nodes().any {
            it.config.contains(SemanticsActions.Dismiss) &&
                it.config.contains(SemanticsProperties.PaneTitle)
        }

    private fun visited(kind: Breakpoint) = count + kind.ordinal in checked

    private fun checkpoint(kind: Breakpoint) {
        if (!visited(kind)) interrupt(count + kind.ordinal)
    }

    private fun interrupt(index: Int) =
        with(player) {
            val action = plan[index] ?: return@with
            val checkpoint = slots[index]
            checkDeliveryPrefix()
            val before = state
            val hash = session.debugHash()
            val panes = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) }
            if (checkpoint == Breakpoint.PICKER) check(panes.isNotEmpty())
            var previous = before
            disturb(action) {
                check(session.debugHash() == hash && state.committedInputs == before.committedInputs)
                val current = state
                check(current.director.revealed >= previous.director.revealed)
                check(current.view.revealed >= previous.view.revealed)
                checkDeliveryPrefix()
                previous = current
                check(
                    state.viewState.route == before.viewState.route &&
                        state.viewState.openThread == before.viewState.openThread,
                )
                check(state.viewState.draft == before.viewState.draft)
                check(nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) } == panes)
                if (checkpoint == Breakpoint.VIEWER) check(viewerOpen())
            }
            check(checked.add(index))
            System.out.appendLine(
                "check=${checked.size} action=$action stage=${checkpoint ?: "input"} input=${before.committedInputs}",
            )
        }
}
