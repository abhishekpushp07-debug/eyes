package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.a11y.usingScreenReader
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.phone.call.LocalCallPlace
import studio.ui.phone.examine.LocalShutPhone
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

private val PhoneUiState<*>.showsPhoneStatus: Boolean
    get() = !locked && scene == null

/** The glass of a shut phone has a clock of its own, like every lock. */
@Composable
private fun PhoneUiState<*>.ifOpen(status: @Composable () -> Unit) {
    if (showsPhoneStatus && LocalShutPhone.current == null) status()
}

/** The question belongs to this playback. Opening a file or putting the phone to sleep does not answer it. */
@Composable
internal fun installedQuestion(
    installation: PhoneInstallation,
    surfaces: InstalledSurfaces,
    seen: MutableState<Set<Int>>,
    status: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = surfaces.mount.controller.state
    // What he has put aside keeps its own line at the top: one line for one question.
    val aside = state.overlay?.pinned == true
    val prompt = installation.askedAtTheBar(state)
    val kind = prompt?.tool.orEmpty()
    val bar = QuestionBar.visible(prompt?.prompt, kind, state.locked)
    val shut = LocalShutPhone.current != null
    val tool = installation.toolLabel(kind, prompt?.prompt.orEmpty())
    val dismiss = { if (prompt != null) seen.value += prompt.index }
    val open = { selected: String ->
        if (prompt != null) {
            dismiss()
            surfaces.present(PluginRequest(selected, prompt))
        }
    }
    // The glass has asked for the code. No card asks for it again on the phone that it opened.
    if (shut) SideEffect(dismiss)
    seen.keeps(prompt, state)
    val fresh = prompt?.takeIf { it.index !in seen.value && state.modal == null && installation.mayRise(it) }
    val intro = toIntroduce(fresh, state.current, open)?.let { introSheet(it.prompt, tool) { open(kind) } }
    val offer = installation.hasOptions(prompt)
    val pulse = rememberOptionPulse(prompt?.index, offer, state.modal == null && intro == null)
    reportPhoneFrame(surfaces, intro != null, bar != null)
    PhoneOverlayHost(intro, dismiss) {
        Column {
            CompositionLocalProvider(LocalQuestion provides (bar != null)) { state.ifOpen(status) }
            CompositionLocalProvider(LocalToolAside provides aside) {
                questionFrame(
                    bar?.takeIf { state.modal == null },
                    initiallyExpanded = offer && pulse.earned,
                    opened = dismiss,
                    actions = {
                        questionActions(tool.takeIf { kind.isNotBlank() }, offer, pulse) { open(it ?: kind) }
                    },
                    content = content,
                )
            }
        }
    }
}

/**
 * What needs no introduction any more. However he came to a tool, from the bar or from the chat, he has had it in his hand;
 * and whoever leaves the chat that asks goes his own way: the bar goes along, no sheet rises over what he looks at there.
 */
@Composable
private fun MutableState<Set<Int>>.keeps(
    prompt: InteractionView?,
    state: PhoneUiState<AppRoute>,
) {
    val open = state.overlay?.key?.toIntOrNull()
    LaunchedEffect(open) { if (open != null) value += open }
    if (prompt == null) return
    val chat = (state.current as? PhoneRoute.App)?.route?.thread
    val asked = chat != null && prompt.context == OpContext.InThread(chat)
    var was by remember(prompt.index) { mutableStateOf(false) }
    LaunchedEffect(prompt.index, asked) {
        if (was && !asked) value += prompt.index
        was = was || asked
    }
}

/** Not in a scene, not under a lock, not while he has put it aside, and not where the composer asks it already. */
@Composable
private fun PhoneInstallation.askedAtTheBar(state: PhoneUiState<AppRoute>): InteractionView? =
    currentTool(state)?.takeIf { !state.away && state.overlay?.pinned != true }

/** [open] is given the card of all answers, or nothing for the tool itself. */
@Composable
private fun questionActions(
    tool: String?,
    offer: Boolean,
    pulse: OptionPulse,
    open: (String?) -> Unit,
) {
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
        if (tool != null) QuietButton(tool, { open(null) }, Modifier.weight(ACTION_WIDTH))
        if (offer) {
            val options = Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS)
            QuietButton(options, { open(CARD) }, Modifier.weight(ACTION_WIDTH).then(pulse.layer))
        }
    }
}

/** Whoever had his introduction gets no second one over what he holds, also when the settings or the library were in between. */
@Composable
internal fun PhoneInstallation.withSeenIntros(content: @Composable (MutableState<Set<Int>>) -> Unit) {
    val activity = LocalSaveableStateRegistry.current
    val kept: @Composable () -> Unit = {
        val seen = rememberSeenIntros(this)
        CompositionLocalProvider(LocalSaveableStateRegistry provides activity) { content(seen) }
    }
    LocalToolMemory.current?.Page(owner.state.value, "intros", kept) ?: kept()
}

@Composable
private fun rememberSeenIntros(installation: PhoneInstallation): MutableState<Set<Int>> {
    val registry = LocalSaveableStateRegistry.current
    val key =
        remember(installation) {
            val frame = installation.owner.state.value
            val episode = frame.episode
            "tool-intro:${episode.title.value}:${episode.season.value}:${episode.episode}:${frame.playback}"
        }
    // An outstanding optional question can return after another tool question takes priority.
    val seen =
        remember(installation, registry, key) {
            mutableStateOf((registry?.consumeRestored(key) as? IntArray)?.toSet().orEmpty())
        }
    DisposableEffect(registry, key, seen) {
        val entry = registry?.registerProvider(key) { seen.value.takeIf { it.isNotEmpty() }?.toIntArray() }
        onDispose { entry?.unregister() }
    }
    return seen
}

@Composable
private fun PhoneInstallation.currentTool(state: PhoneUiState<AppRoute>): InteractionView? {
    val questions = remember(owner) { owner.state.map { it.visibleTool() }.distinctUntilChanged() }
    val current by questions.collectAsState(owner.state.value.visibleTool())
    return current?.takeIf { state.showsPhoneStatus && !inComposer(it, state) }
}

/** Under an open call nobody would see the sheet, and it would take the first Back away from the call. */
@Composable
private fun PhoneInstallation.mayRise(prompt: InteractionView): Boolean {
    val covered = LocalShutPhone.current != null || LocalCallPlace.current?.open == true
    return !covered && hasReadOn(prompt)
}

/** The sheet lies over the line that asks. It comes when he can have read it, and never under a reading finger. */
@Composable
private fun PhoneInstallation.hasReadOn(prompt: InteractionView): Boolean {
    var ready by remember(owner, prompt.index) { mutableStateOf(owner.state.value.hasRead) }
    val aloud = usingScreenReader()
    LaunchedEffect(owner, prompt.index) {
        owner.state.first { it.hasRead }
        ready = true
    }
    return ready && !aloud
}

private val SessionState.hasRead get() = director.readUntilMs == NO_TIME

@Composable
private fun rememberOptionPulse(
    index: Int?,
    offer: Boolean,
    visible: Boolean,
): OptionPulse {
    val pulse = remember(index) { OptionPulse(offer) }
    pulse.update(offer, visible)
    return pulse
}

/** A newly earned list entry pulses once, when the question bar is actually visible. */
@Stable
private class OptionPulse(
    initiallyOffered: Boolean,
) {
    private val opacity = Animatable(OPAQUE)
    private var announced = initiallyOffered

    /** What came while he was inside the tool lies open when he is back. Folded away, nobody would find it. */
    val earned = !initiallyOffered
    val layer = Modifier.graphicsLayer { alpha = opacity.value }

    @Composable
    fun update(
        offered: Boolean,
        visible: Boolean,
    ) {
        val motion = Studio.motion
        LaunchedEffect(motion, offered, visible) {
            opacity.snapTo(OPAQUE)
            if (offered && visible && !announced) {
                announced = true
                if (!motion.reduced) {
                    opacity.snapTo(PULSE_ALPHA)
                    opacity.animateTo(OPAQUE, motion.pillIn.spec)
                }
            }
        }
    }
}

@Composable
private fun PhoneInstallation.hasOptions(prompt: InteractionView?): Boolean {
    val choices = tools.choices
    LaunchedEffect(owner, choices) { choices?.observeDelays(owner.state) }
    if (prompt == null) return false
    if (prompt.options.isNotEmpty()) return true
    val frame = owner.state.value
    return prompt == frame.interaction && choices?.options(frame)?.isNotEmpty() == true
}

@Composable
private fun PhoneInstallation.toolLabel(
    kind: String,
    question: String,
): String =
    wordFor(kind, question) ?: ownToolName(kind)
        ?: kind.ifBlank { Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS) }

internal fun PhoneInstallation.wordFor(
    kind: String,
    question: String,
): String? =
    title.manifest.vocab.tools
        .wordFor(kind, question)

/** The question without the word of its tool in front, which stands on the button. */
internal fun String.without(tool: String): String =
    substringAfter('·').trim().takeIf { substringBefore('·').trim() == tool && it.isNotEmpty() } ?: this

/** A writer may have several words for one tool. The one that begins the question is meant, else the first of them. */
internal fun Map<String, String>.wordFor(
    kind: String,
    question: String,
): String? {
    val words = filterValues { it == kind }.keys
    return words.firstOrNull { question.substringBefore('·').trim() == it } ?: words.firstOrNull()
}

private fun introSheet(
    question: String,
    tool: String,
    open: () -> Unit,
): BottomSheet =
    BottomSheet(question.without(tool)) {
        PrimaryButton(tool, open, Modifier.fillMaxWidth().padding(Studio.dimens.space16))
    }

private const val CARD = "card"
private const val NO_TIME = 0L
private const val ACTION_WIDTH = 1f
private const val OPAQUE = 1f
private const val PULSE_ALPHA = 0.72f
