package studio.surfaces.compare

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.query.ArgumentView
import studio.engine.query.ComparisonFeedback
import studio.engine.query.OptionView
import studio.engine.query.argumentFiles
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.surfaces.paper.paperForm
import studio.surfaces.paper.paperForms
import studio.surfaces.withVisibleRows
import studio.ui.kit.Studio
import studio.ui.phone.plugin.PaperSource
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** What a form needs from the playback: the session it belongs to, the card behind it, and the sources of its pictures. */
internal class CompareKit(
    val session: TitleSession,
    val fallback: SurfacePlugin,
    val feedback: ComparisonFeedback,
    val papers: PaperSource?,
    val image: @Composable (String) -> ImageBitmap?,
)

/** One open question. What he hands in goes to the story as it stands then, and to no other question. */
internal class CompareScene(
    val request: SurfaceRequest,
    val host: SurfaceHost<Target>,
    val state: SessionState,
    val view: ArgumentView,
) {
    val key: String = state.comparisonKey(request.interaction.index, view)

    fun submit(
        kit: CompareKit,
        target: Target,
    ) {
        if (now(kit) != null) host.submit(target)
    }

    /** The host closes the tool with whatever it is handed. What no option speaks of stays here, and so does all that lies on the table. */
    fun answer(
        kit: CompareKit,
        target: Target,
        miss: (SessionState) -> Unit,
    ) {
        val input = Input.Submit(request.interaction.index, target)
        val now = now(kit) ?: return
        kit.session.routeAnswer(now, input, miss) { host.submit(it.target) }
    }

    /** The newest frame, if it still asks this. The one on the screen may be older by a moment, and he cannot know that. */
    private fun now(kit: CompareKit): SessionState? =
        kit.session.state.value.takeIf {
            it.playback == state.playback && it.interaction?.index == request.interaction.index
        }
}

internal typealias CompareForm = @Composable CompareKit.(CompareScene) -> Unit

/** Every form the tool can draw, by the word in its binding. A word that is not here is answered on the card. */
internal val compareForms: Map<String, CompareForm> =
    mapOf<String, CompareForm>(
        "overlay" to { scene -> overlay(scene) },
        "pick" to { scene -> pickFile(scene) },
    ) + paperForms.associateWith<String, CompareForm> { { scene -> paperForm(scene) } }

@Composable
private fun CompareKit.overlay(scene: CompareScene) {
    val flags = LocalContext.current.applicationInfo.flags
    val debug = flags and ApplicationInfo.FLAG_DEBUGGABLE != ZERO
    val view = scene.view
    val mode = presentation(view.placeholders, view.development, debug)
    val first = picture(view, "earlier", mode)
    val last = picture(view, "later", mode)
    if (first == null || last == null) {
        missingImage(scene, debug)
        return
    }
    val fresh = remember(scene.key, first, last) { ComparisonFrame(view, first, last) }
    val frame = rememberSaveable(fresh, saver = fresh.spotSaver(scene.key)) { fresh }
    comparison(scene.state, feedback, frame) { scene.submit(this, it) }
}

@Composable
private fun CompareKit.pickFile(scene: CompareScene) {
    val words = Studio.lexicon
    val fresh =
        remember(scene.key, scene.state.view, papers, words) {
            scene.view.selection(session.argumentFiles(scene.state), papers, words)
        }
    val picker = rememberSaveable(fresh, saver = fresh.pickSaver(scene.key)) { fresh }
    if (picker.left == null) {
        fallback.Surface(scene.request, scene.host)
    } else {
        comparisonPicker(picker, scene.request.interaction.prompt, image) { scene.submit(this, it) }
    }
}

@Composable
private fun CompareKit.missingImage(
    scene: CompareScene,
    debug: Boolean,
) {
    val rows = remember(session, debug) { ComparisonFeedback.unavailableArt(session, debug) }
    if (rows == null ||
        scene.request.interaction.options
            .isNotEmpty() || rows.options(scene.state).isEmpty()
    ) {
        fallback.Surface(scene.request, scene.host)
        return
    }
    val card = remember(rows, fallback) { fallback.withVisibleRows(session, rows::options) }
    val answers = remember(rows, scene.host, scene.state) { rows.forMissingArt(scene.state, scene.host) }
    card.Surface(scene.request, answers)
}

@Composable
private fun CompareKit.picture(
    view: ArgumentView,
    side: String,
    mode: ComparePlaceholder,
): ImageBitmap? {
    val name = view.fields.label(side)
    val art = view.images[name] ?: return null
    return when (mode) {
        ComparePlaceholder.IMAGES -> {
            image(name)
        }

        ComparePlaceholder.OPTIONS -> {
            null
        }

        ComparePlaceholder.REVIEW -> {
            remember(art, name, view.fields) {
                val tapped = name == view.fields.label("tapOn")
                reviewImage(name, mode.reviewOutlines(tapped) { art.places() })
            }
        }
    }
}

@Composable
private fun comparison(
    publication: SessionState,
    feedback: ComparisonFeedback,
    frame: ComparisonFrame,
    submit: (Target) -> Unit,
) {
    val entries = feedback.options(publication)
    val colors = Studio.colors
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = colors.onSurfaceHigh)
    Column(
        Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp),
        verticalArrangement = Arrangement.spacedBy(SPACE.dp),
    ) {
        // On a small phone with large letters a finger brings the rest, and what he has to say yes to stays under it in sight.
        Column(
            Modifier.weight(FILL, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(SPACE.dp),
        ) {
            BasicText(
                publication.interaction?.prompt.orEmpty(),
                style = Studio.type.header.copy(color = colors.onSurfaceHigh),
            )
            if (entries.isNotEmpty()) {
                val key = if (frame.showList) LexKeys.CHAT_BACK else LexKeys.DECISION_SHOW_OPTIONS
                answerAction(lex.text(key), body) { frame.showList = !frame.showList }
            }
            shown(frame, entries, body) { feedback.confirm(publication, it, submit) }
        }
        if (frame.showList) return@Column
        frame.ring.value?.let { point ->
            answerBar(lex.text(LexKeys.COMPARE_CONFIRM), lex.text(LexKeys.DECISION_CONFIRM), body) {
                frame.confirm(point, { feedback.record(publication) }, submit)
            }
        }
        if (frame.miss > ZERO) {
            val missed = publication.toolMissLine ?: lex.text(LexKeys.TOOL_MISS_DEFAULT)
            BasicText(missed, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
            LaunchedEffect(frame, frame.miss) {
                delay(MISS_MS)
                frame.miss = ZERO
            }
        }
    }
}

/** The pictures, or the list of what can be said about them. */
@Composable
private fun shown(
    frame: ComparisonFrame,
    entries: List<OptionView>,
    style: TextStyle,
    choose: (OptionView) -> Unit,
) {
    if (frame.showList) {
        for (row in entries) if (!row.tried) answerAction(row.label, style) { choose(row) }
        return
    }
    frame.pictures(style)
    frame.narration?.let { BasicText(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style) }
}

private const val INSET = 16
private const val FILL = 1f
private const val SPACE = 12
private const val ZERO = 0
private const val MISS_MS = 2_000L
