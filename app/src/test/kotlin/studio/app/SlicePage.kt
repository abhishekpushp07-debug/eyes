package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack

internal fun SlicePlayer.commitDay(
    pack: EpisodePack,
    action: Input.Fill,
) {
    val page = pack.pages[action.page]
    action.values.forEachIndexed { index, value ->
        if (index == action.values.size / HALF) mark("half")
        val gaps =
            nodes().filter { node ->
                node.action() != null && node.config.contains(SemanticsProperties.Selected) &&
                    node.config.contains(SemanticsProperties.ContentDescription)
            }
        check(gaps.size == action.values.size) { "Missing blanks at $index" }
        press("blank", gaps[index])
        val probe = afterBlank?.takeIf { index == action.values.size / HALF && index != action.values.indices.first }
        probe?.invoke(index)
        val restored = if (probe == null) null else state
        val word = page.bank[value]
        select("word", word)
        settle()
        if (restored != null) {
            val before = checkNotNull(restored.viewState.draft)
            val after = checkNotNull(state.viewState.draft)
            check(state.committedInputs == restored.committedInputs)
            check(after.page == before.page && after.selected == null)
            check(after.words == before.words.mapIndexed { slot, old -> if (slot == index) word else old })
        }
    }
    val sign = findRow { it.config.contains(SemanticsActions.OnLongClick) }
    mark("day")
    check(sign.config[SemanticsActions.OnLongClick].action?.invoke() == true)
}

internal fun SlicePlayer.pageBlanks(rows: List<SemanticsNode>): List<String> {
    val words = checkNotNull(state.viewState.draft).words
    val gaps = rows.filter { it.action() != null && it.config.contains(SemanticsProperties.Selected) }
    val labels = gaps.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }
    check(words.any { it == null } && words.any { it != null } && labels.size == words.size)
    words.forEachIndexed { index, word ->
        if (word != null) check(labels[index].any { word in it }) { "Missing draft word at $index" }
    }
    return labels.flatten()
}

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class SelectedBlankTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun selectedBlankSurvivesRecreationBeforeWordLookup() {
        SlicePlayer(frames).use { it.playToFirstPage() }
        SliceAudio.verifyClosed()
    }

    private fun SlicePlayer.playToFirstPage() {
        val reference = episode.simulate(SliceRoute.BEST)
        val twin = SliceTwin(episode.title, reference.pack)
        boot()
        awaitOpeningLock()
        var checked = false
        afterBlank = { slot ->
            check(!checked)
            checkDraftRecreation(slot, twin)
            checked = true
        }
        for ((index, input) in reference.inputs.withIndex()) {
            reachDecision()
            settle(CHECKPOINT_FRAMES)
            check(state.committedInputs == index)
            act(reference.pack, input)
            advanceUntil("page input") { state.committedInputs > index || state.lastRejection != null }
            check(state.committedInputs == index.inc() && state.lastRejection == null)
            twin.apply(input)
            check(session.debugHash() == twin.hash)
            if (checked) {
                checkDeliveries(twin)
                break
            }
            settle()
        }
        check(checked) { "No partial page reached" }
    }

    private fun SlicePlayer.checkDraftRecreation(
        slot: Int,
        twin: SliceTwin,
    ) {
        val before = state
        val saved = checkNotNull(before.viewState.draft)
        check(saved.selected == slot && saved.words[slot] == null)
        checkDeliveries(twin)
        val old = activity
        val hash = session.debugHash()
        val labels = selectedDraft(slot)
        disturb(Disturbance.RECREATE) {
            check(state.viewState.draft == saved)
            check(state.viewState.route == before.viewState.route && state.director.focus == before.director.focus)
            check(state.committedInputs == before.committedInputs && session.debugHash() == hash)
            checkDeliveries(twin)
            check(selectedDraft(slot) == labels)
        }
        check(activity !== old)
        check(selectedDraft(slot) == labels)
    }

    private fun SlicePlayer.selectedDraft(slot: Int): List<String> {
        val rows = nodes().filter(SemanticsNode::visibleAtCheckpoint)
        val gaps = rows.filter { it.action() != null && it.config.contains(SemanticsProperties.Selected) }
        check(gaps.indices.filter { gaps[it].config[SemanticsProperties.Selected] } == listOf(slot))
        return pageBlanks(rows)
    }
}

private const val HALF = 2
