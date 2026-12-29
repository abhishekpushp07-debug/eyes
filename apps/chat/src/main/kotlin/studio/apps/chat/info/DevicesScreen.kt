package studio.apps.chat.info

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import studio.script.model.LexKeys
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost

private const val REST = 1f
private const val HIDDEN = 0f
private const val ROW_DP = 64

/** Gives an answer of the question that stood there when the row was drawn, and says when the story took it. */
private typealias Answering = (answer: Int, taken: () -> Unit) -> Unit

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
    titledPage(host.lex.text(P53Words.DEVICES), host.lex.text(LexKeys.CHAT_BACK), close) {
        devicesRows(page, answering, close)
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = Studio.dimens.space8)) {
        for (row in page.rows) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = ROW_DP.dp).padding(start = side),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val end = if (row.shutting == null) side else Studio.dimens.space8
                words(row, Modifier.weight(REST).padding(vertical = Studio.dimens.space8).padding(end = end))
                row.shutting?.let { way ->
                    val sure = asked == way.answer
                    twiceButton(way, sure) { if (sure) answering(way.answer) {} else asked = way.answer }
                }
            }
        }
        for (option in page.leave) QuietButton(option.label, { answering(option.index, close) })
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
