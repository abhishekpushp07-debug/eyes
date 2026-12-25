package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.InteractionView
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

private val PhoneUiState<*>.showsPhoneStatus: Boolean
    get() = !locked && scene == null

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
    val prompt = installation.currentTool()?.takeIf { state.showsPhoneStatus }
    val kind = prompt?.tool.orEmpty()
    val bar = QuestionBar.visible(prompt?.prompt, kind, state.locked)
    val options = Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS)
    val tool = installation.toolLabel(kind, options)
    val dismiss = { if (prompt != null) seen.value += prompt.index }
    val open = { selected: String ->
        if (prompt != null) {
            dismiss()
            surfaces.present(PluginRequest(selected, prompt))
        }
    }
    val offer = installation.hasOptions(prompt)
    val intro =
        prompt
            ?.takeIf { it.index !in seen.value && state.modal == null }
            ?.let { introSheet(it.prompt, tool, options.takeIf { offer }, { open("card") }) { open(kind) } }
    val pulse = rememberOptionPulse(prompt?.index, offer, state.modal == null && intro == null)
    reportPhoneFrame(surfaces, intro != null, bar != null)
    PhoneOverlayHost(intro, dismiss) {
        Column {
            CompositionLocalProvider(LocalQuestion provides (bar != null)) {
                if (state.showsPhoneStatus) status()
            }
            val words: @Composable (Modifier) -> Unit = { place ->
                if (offer) QuietButton(options, { open("card") }, place.then(pulse.layer))
            }
            questionFrame(
                bar?.takeIf { state.modal == null },
                actions = { questionActions(tool.takeIf { kind.isNotBlank() }, { open(kind) }, words) },
                answers = { words(Modifier.background(Studio.colors.surface2)) },
                content = content,
            )
        }
    }
}

@Composable
private fun questionActions(
    tool: String?,
    open: () -> Unit,
    words: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
        if (tool != null) QuietButton(tool, open, Modifier.weight(ACTION_WIDTH))
        words(Modifier.weight(ACTION_WIDTH))
    }
}

@Composable
internal fun rememberSeenIntros(installation: PhoneInstallation): MutableState<Set<Int>> {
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
private fun PhoneInstallation.currentTool(): InteractionView? {
    val questions = remember(owner) { owner.state.map { it.visibleTool() }.distinctUntilChanged() }
    val current by questions.collectAsState(owner.state.value.visibleTool())
    return current
}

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

private fun PhoneInstallation.toolLabel(
    kind: String,
    fallback: String,
): String =
    title.manifest.vocab.tools.entries
        .firstOrNull { it.value == kind }
        ?.key ?: kind.ifBlank { fallback }

private fun introSheet(
    question: String,
    tool: String,
    options: String?,
    answer: () -> Unit,
    open: () -> Unit,
): BottomSheet =
    BottomSheet(tool) {
        Column(Modifier.padding(Studio.dimens.space16)) {
            Text(question, style = Studio.type.header)
            PrimaryButton(tool, open, Modifier.fillMaxWidth())
            if (options != null) QuietButton(options, answer, Modifier.fillMaxWidth())
        }
    }

/** An open instrument can hold a question that is answered in words. The words stay one tap away. */
@Composable
internal fun PhoneInstallation.instrument(
    prompt: InteractionView,
    pulse: Modifier,
    present: (PluginRequest) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().then(pulse)) {
        Box(Modifier.weight(ACTION_WIDTH)) { content() }
        if (hasOptions(prompt)) {
            val options = Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS)
            val place = Modifier.fillMaxWidth().background(Studio.colors.surface2)
            QuietButton(options, { present(PluginRequest("card", prompt)) }, place)
        }
    }
}

private const val ACTION_WIDTH = 1f
private const val OPAQUE = 1f
private const val PULSE_ALPHA = 0.72f
