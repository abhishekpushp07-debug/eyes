package studio.apps.chat.info

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.titledPage
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost

private const val HIDDEN = 0f
private const val ROW_DP = 64
private const val NAME_EM = 6
private const val NONE = 0
private const val ONE = 1
private const val HALF = 2

/** Gives an answer of the question that stood there when the row was drawn, and says when the story took it. */
internal typealias Answering = (answer: Int, taken: () -> Unit) -> Unit

/** A calm list, as any messenger has it. It says neither who reads along nor whether that is good. */
@Composable
internal fun devicesScreen(
    host: AppPluginHost,
    playback: ChatPlayback,
    close: () -> Unit,
) {
    val owner = playback.session
    val pages =
        remember(playback, host) {
            owner.state
                .filter(playback::owns)
                .map { it.devicesPage(host.lex) }
                .distinctUntilChanged()
        }
    val first = remember(playback, host) { owner.state.value.devicesPage(host.lex) }
    val page by pages.collectAsStateWithLifecycle(initialValue = first)
    val ui = rememberCoroutineScope()
    val question = page.question
    val answering: Answering =
        remember(playback, question) {
            { answer, taken ->
                val frame = owner.state.value
                if (question != null && playback.owns(frame) && frame.interaction?.index == question) {
                    owner.playFrom(frame, Input.Choose(question, answer)) { yes, _ -> if (yes) ui.launch { taken() } }
                }
            }
        }
    devicesPage(page, host.lex, close, answering)
}

/** [asked] is what the story asks in the writer's words, when nothing else on the screen says it. */
@Composable
internal fun devicesPage(
    page: DevicesPage,
    words: Lexicon,
    close: () -> Unit,
    answering: Answering,
    asked: String? = null,
) {
    titledPage(words.text(P53Words.DEVICES), words.text(LexKeys.CHAT_BACK), close) {
        val scroll = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        Column(scroll.padding(vertical = Studio.dimens.space8)) {
            val line = Modifier.padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8)
            if (asked != null) Text(asked, line, style = Studio.type.body)
            devicesRows(page, answering, close)
        }
    }
}

@Composable
private fun devicesRows(
    page: DevicesPage,
    answering: Answering,
    close: () -> Unit,
) {
    var asked by remember(answering) { mutableStateOf<Int?>(null) }
    val side = Studio.dimens.space16
    for (row in page.rows) {
        besideOrBelow(Modifier.fillMaxWidth().heightIn(min = ROW_DP.dp).padding(start = side)) {
            words(row, Modifier.padding(vertical = Studio.dimens.space8).padding(end = Studio.dimens.space8))
            row.shutting?.let { way ->
                val sure = asked == way.answer
                twiceButton(way, sure) { if (sure) answering(way.answer) {} else asked = way.answer }
            }
        }
    }
    for (option in page.leave) QuietButton(option.label, { answering(option.index, close) })
}

/** The button stands beside the words while a name fits there in one piece. In large type it stands below them. */
@Composable
private fun besideOrBelow(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val side = Studio.dimens.space16
    val letter = Studio.type.body.fontSize
    Layout(content, modifier) { parts, bounds ->
        val loose = bounds.copy(minWidth = NONE, minHeight = NONE)
        val button = parts.drop(ONE).firstOrNull()?.measure(loose)
        val rest = bounds.maxWidth - (button?.width ?: NONE)
        val beside = rest >= letter.toPx() * NAME_EM
        val words = parts.first().measure(if (beside) loose.copy(maxWidth = rest) else loose)
        val below = if (beside || button == null) NONE else button.height
        val height = maxOf(words.height + below, button?.height ?: NONE, bounds.minHeight)
        layout(bounds.maxWidth, height) {
            words.placeRelative(NONE, Alignment.CenterVertically.align(words.height, height - below))
            // Below, its word begins where the words above it begin.
            val x = if (beside) rest else -side.roundToPx()
            button?.placeRelative(x, if (beside) (height - button.height) / HALF else height - below)
        }
    }
}

/** A row that was shut is paler and also says so. */
@Composable
private fun words(
    row: DeviceRow,
    modifier: Modifier,
) {
    val ink = Studio.colors
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(row.name, style = Studio.type.body, color = if (row.open) ink.onSurfaceHigh else ink.onSurfaceMedium)
        Text(row.detail, style = Studio.type.bodySmall, color = ink.onSurfaceMedium)
    }
}

/** The second tap falls on the same place: the button is as large as the longer of its two words from the start. */
@Composable
private fun twiceButton(
    way: Shutting,
    asked: Boolean,
    press: () -> Unit,
) {
    val shown = if (asked) way.again else way.first
    Box {
        Box(Modifier.graphicsLayer { alpha = HIDDEN }.clearAndSetSemantics {}) {
            for (press in listOf(way.first, way.again)) QuietButton(press.word, {}, enabled = false)
        }
        val spoken =
            Modifier.semantics {
                contentDescription = shown.voice
                liveRegion = LiveRegionMode.Polite
            }
        QuietButton(shown.word, press, Modifier.matchParentSize().then(spoken))
    }
}
