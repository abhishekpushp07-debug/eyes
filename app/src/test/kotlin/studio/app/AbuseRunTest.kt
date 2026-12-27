package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.director.DirectorMode
import studio.engine.director.Receipt
import studio.engine.query.mediaOrigin
import studio.engine.session.SessionStatus
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber

private const val SEED = 2505L
private const val FIRST_RECEIPT = 1
private const val POINTS = 40
private const val SETTLE = 28
private const val QUERY = "probe"
private const val TRANSPARENT = 0f

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w412dp-h915dp-mdpi",
    shadows = [SliceAudio::class],
)
internal class AbuseRunTest {
    @get:Rule val frames = ActivityFrames()

    @Test fun interruptionsAndRecreationPreserveTheBESTRoute() {
        lateinit var trip: InterruptedRun
        SlicePlayer(frames) { stage, _ -> trip.surface(stage) }.use { player ->
            trip = InterruptedRun(player)
            player.boot()
            player.awaitOpeningLock()
            trip.play()
        }
        SliceAudio.verifyClosed()
    }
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
        SlicePlayer(frames).use { player ->
            with(player) {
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
                    settle(SETTLE)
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
        }
        SliceAudio.verifyClosed()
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

private class InterruptedRun(
    private val player: SlicePlayer,
) {
    private val reference = player.episode.simulate(SliceRoute.BEST)
    private val count = reference.inputs.size
    private val slots = List<Breakpoint?>(count) { null } + Breakpoint.entries
    private val plan = disturbancePlan(SEED, slots.indices.associateWith { slots[it] })
    private lateinit var photo: String
    private val checked = mutableSetOf<Int>()
    private val declined = mutableSetOf<String>()
    private var checkedAnchor = false
    private val twin = SliceTwin(player.episode.title, reference.pack)

    fun play() =
        with(player) {
            progress = ::inFlight
            reference.inputs.forEachIndexed { index, input ->
                reachDecision()
                settle(SETTLE)
                check(state.committedInputs == index)
                if (nodes().any(SemanticsNode::isVisibleSheet)) checkpoint(Breakpoint.SHEET)
                if (input == Input.Send && !visited(Breakpoint.VIEWER)) tryPhoto()
                if (index !in checked) interrupt(index)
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
            checkDeliveries(reference, complete = true)
            check(checked == plan.keys && checked.size == POINTS) { "Missed points ${plan.keys - checked}" }
            check(checkedAnchor) { "No scrolled chat was restored, skipped inputs $declined" }
            check(plan.values.toSet() == Disturbance.entries.toSet())
            System.out.appendLine("seed=$SEED interruptions=${plan.values.groupingBy { it }.eachCount()}")
            finishEpisode()
        }

    private fun inFlight() {
        val live = player.state.director
        val sent = twin.step.emits.firstNotNullOfOrNull { (it as? Emit.ItemAdded)?.item?.seq }
        val fresh = twin.inputs.lastOrNull() == Input.Send && sent != null && live.receipts[sent] == Receipt.SENT
        when {
            fresh && !visited(Breakpoint.SEND_RECEIPT) -> checkpoint(Breakpoint.SEND_RECEIPT)
            live.typing.isNotEmpty() -> checkpoint(Breakpoint.TYPING)
            live.mode == DirectorMode.HOLDING -> checkpoint(Breakpoint.HOLD)
        }
        // A notification can leave a long chat for a short one without committing an input.
        val state = player.state
        if (checkedAnchor || state.director.mode != DirectorMode.WAITING_FOCUS) return
        val index = state.committedInputs
        if (plan.canRestoreBeforeNotice(index, twin.inputs.size, count, checked)) interrupt(index, beforeNotice = true)
    }

    fun surface(stage: String) {
        if (stage == "half") checkpoint(Breakpoint.PARTIAL_PAGE)
        if (stage == "picker" && !visited(Breakpoint.PICKER)) {
            player.editQuery(QUERY)
            checkpoint(Breakpoint.PICKER)
            player.editQuery("")
        }
    }

    private fun SlicePlayer.tryPhoto() {
        val focus = state.director.focus as? OpContext.InThread ?: return
        val visible = nodes().filter(SemanticsNode::visibleAtCheckpoint).filter { it.action() != null }
        val bubbles = state.view.items(focus).filterIsInstance<Item.Bubble>()
        val assets = reference.pack.header.assetRefs
        val images = assets.filter { it.kind == "image" }
        bubbles.forEach { item ->
            if ((item.body as? Body.Media)?.kind !in setOf("photo", "screenshot", "scan")) return@forEach
            val op = session.mediaOrigin(focus.id, item)?.operation ?: return@forEach
            val image = images.singleOrNull { it.op == op } ?: return@forEach
            val (fallback, byline) = photoLabels(item)
            photo = image.picture?.alt?.takeIf(String::isNotBlank) ?: fallback
            val tags = listOf("PHOTO", "PLACEHOLDER", byline)
            val tile = visible.firstOrNull { it.shows(photo) || (image.placeholder && it.labels().containsAll(tags)) }
            press("open photo", tile ?: return@forEach)
            settle(SETTLE)
            checkpoint(Breakpoint.VIEWER)
            tap("close photo", "Close")
            settle(SETTLE)
            check(ShadowDialog.getLatestDialog()?.isShowing != true)
            return
        }
    }

    private fun SlicePlayer.mountedPlace(checkpoint: Breakpoint?): List<String> {
        val visible = nodes().filter(SemanticsNode::visibleAtCheckpoint)
        check(visible.any { it.labels().isNotEmpty() }) { "No mounted content" }
        val panes = visible.mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) }
        if (checkpoint == Breakpoint.SHEET) check(visible.any(SemanticsNode::isVisibleSheet))
        if (checkpoint == Breakpoint.VIEWER) {
            check(ShadowDialog.getLatestDialog()?.isShowing == true && visible.hasAction("Close"))
            check(visible.any { it.shows(photo) }) { "Expected photo is missing" }
            return panes
        }
        if (panes.isEmpty()) checkMountedRoute(visible)
        if (checkpoint == Breakpoint.PICKER) {
            val text = searchField(visible).config[SemanticsProperties.EditableText].text
            check(panes.isNotEmpty() && text == QUERY)
        }
        return if (checkpoint == Breakpoint.PARTIAL_PAGE) panes + pageBlanks(visible) else panes
    }

    private fun visited(kind: Breakpoint) = count + kind.ordinal in checked

    private fun checkpoint(kind: Breakpoint) = if (visited(kind)) Unit else interrupt(count + kind.ordinal)

    private fun SlicePlayer.plannedTimeline(index: Int): InterruptedTimeline? {
        if (slots[index] != null || plan[index] != Disturbance.RECREATE || checkedAnchor) return null
        return prepareTimeline { declined += "${state.director.mode} $it" }
    }

    private fun interrupt(
        index: Int,
        beforeNotice: Boolean = false,
    ) = with(player) {
        val action = plan[index] ?: return@with
        val checkpoint = slots[index]
        val timeline = plannedTimeline(index)
        if (beforeNotice && timeline == null) return@with
        checkDeliveries(twin)
        val before = state
        if (beforeNotice) check(before.director.mode == DirectorMode.WAITING_FOCUS)
        val hash = session.debugHash()
        val mounted = mountedPlace(checkpoint)
        var previous = before
        disturb(action) {
            check(session.debugHash() == hash && state.committedInputs == before.committedInputs)
            val current = state
            check(current.director.revealed >= previous.director.revealed)
            check(current.view.revealed >= previous.view.revealed)
            checkDeliveries(twin)
            check(previous.readThrough.all { (id, mark) -> checkNotNull(current.readThrough[id]) >= mark })
            val receipts = current.director.receipts
            check(previous.director.receipts.all { (id, phase) -> checkNotNull(receipts[id]) >= phase })
            if (timeline != null) {
                check(before.viewState.scroll == current.viewState.scroll)
                timeline.verify()
            }
            previous = current
            check(current.viewState.route == before.viewState.route)
            check(current.viewState.openThread == before.viewState.openThread)
            check(current.viewState.draft == before.viewState.draft)
            check(current.director.focus == before.director.focus)
            check(current.director.locked == before.director.locked)
            check(mountedPlace(checkpoint) == mounted) { "Mounted view changed during $action" }
        }
        if (timeline != null) {
            timeline.latest()
            check(state.viewState.scroll[checkNotNull(before.viewState.openThread)] == null)
            checkedAnchor = true
            System.out.appendLine("restoredTimeline input=$index beforeNotice=$beforeNotice")
        }
        check(checked.add(index))
    }
}

private fun SlicePlayer.checkDeliveries(
    twin: SliceTwin,
    complete: Boolean = false,
) {
    val (view, director) = state
    check(director.receipts.keys.all { it in FIRST_RECEIPT..director.revealed }) { "Out-of-range receipt" }
    val threads = twin.step.world.threads
    for (thread in title.cast.threads) {
        val rows = threads[thread.id]?.items.orEmpty()
        val expected = if (complete) rows else rows.takeWhile { it.seq <= view.revealed }
        check(view.items(OpContext.InThread(thread.id)) == expected) { "Missing or duplicate delivery" }
    }
}

private fun SemanticsNode.shows(alt: String) = alt in config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

private fun SlicePlayer.photoLabels(item: Item.Bubble): Pair<String, String> {
    val thread = title.cast.threads.single { it.id == state.viewState.openThread }
    val contact = title.cast.contacts.single { it.id == item.from }
    val sender =
        when {
            contact.kind == ContactKind.ME -> contact.name
            thread.kind == ThreadKind.UNKNOWN_NUMBER -> maskedNumber(thread.title)
            contact.kind == ContactKind.UNKNOWN_NUMBER -> maskedNumber(contact.name)
            else -> contact.name
        }
    val clock = item.at?.clock
    val time = if (item.meta.dated) "" else clock?.format().orEmpty()
    val words = Lexicon.layered(Lexicons.defaults, Lexicon(title.lexicon))
    val byline = words.text(LexKeys.MEDIA_BY_TIME, "sender" to sender, "time" to time)
    val alt = words.text(LexKeys.MEDIA_PHOTO_ALT, "sender" to sender, "time" to time)
    return alt to if (time.isBlank()) sender else byline
}

private fun searchField(rows: List<SemanticsNode>) = rows.single { it.config.contains(SemanticsActions.SetText) }

private fun SlicePlayer.editQuery(value: String) {
    val action = searchField(nodes().filter { it.visibleAtCheckpoint() }).config[SemanticsActions.SetText].action
    check(action?.invoke(AnnotatedString(value)) == true)
    settle(SETTLE)
}

private fun SlicePlayer.pageBlanks(rows: List<SemanticsNode>): List<String> {
    val words = checkNotNull(state.viewState.draft).words
    val gaps = rows.filter { it.action() != null && it.config.contains(SemanticsProperties.Selected) }
    val labels = gaps.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }
    check(words.any { it == null } && words.any { it != null } && labels.size == words.size)
    words.forEachIndexed { index, word ->
        if (word != null) check(labels[index].any { word in it }) { "Missing draft word at $index" }
    }
    return labels.flatten()
}

private fun SlicePlayer.checkMountedRoute(visible: List<SemanticsNode>) {
    if (state.director.locked) {
        check(visible.hasAction(openingLabel())) { "Lock control missing" }
        return
    }
    val focus = state.director.focus as? OpContext.InThread ?: return
    check(state.viewState.openThread == focus.id)
    val thread = title.cast.threads.single { it.id == focus.id }
    if (thread.kind == ThreadKind.APP) return
    if (state.director.ready != null) {
        val send = title.lexicon[LexKeys.LIVE_SEND] ?: Lexicons.defaults.text(LexKeys.LIVE_SEND)
        check(visible.hasAction(send)) { "Ready message lost its Send control" }
    }
    val numbers = title.cast.contacts.filter { it.kind == ContactKind.UNKNOWN_NUMBER }
    val unknown = numbers.map { it.id }.toSet()
    val name = if (thread.isAnonymousNumber(unknown)) maskedNumber(thread.title) else thread.title
    val headings = visible.filter { it.config.contains(SemanticsProperties.Heading) && it.action() != null }
    check(headings.any { it.labels().any { label -> label == name || label.startsWith("$name, ") } })
}

private fun List<SemanticsNode>.hasAction(label: String) = any { label in it.labels() && it.action() != null }

internal fun SemanticsNode.visibleAtCheckpoint() =
    layoutInfo.isPlaced && !boundsInRoot.isEmpty && !boundsInWindow.isEmpty && computeEffectiveAlpha() > TRANSPARENT

private fun SemanticsNode.isVisibleSheet() =
    SemanticsProperties.PaneTitle in config && SemanticsActions.Dismiss in config && visibleAtCheckpoint()
