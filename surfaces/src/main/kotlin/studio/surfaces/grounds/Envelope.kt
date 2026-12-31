package studio.surfaces.grounds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.engine.query.InteractionView
import studio.engine.session.TitleSession
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.envelope.Envelope
import studio.ui.phone.envelope.Seal
import studio.ui.phone.envelope.day
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PageBackHandler

/** He has opened an answer that he put away. The story waits until he puts it down again, and Back is that too. */
public class EnvelopePlugin(
    private val session: TitleSession,
) : SurfacePlugin {
    override val kind: String = Cases.ENVELOPE

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        // Two of them may follow each other in one conversation, and nothing of the first one stays for the second.
        key(request.interaction.index) { Opened(request.interaction, host) }
    }

    @Composable
    private fun Opened(
        asked: InteractionView,
        host: SurfaceHost<Target>,
    ) {
        val frame = session.state.collectAsState().value
        // The question is answered a moment before the phone takes its surface away. Until then his words stay.
        val envelope by produceState<CaseFile.Envelope?>(null, frame) {
            if (frame.interaction?.index == asked.index) value = Cases.envelope(session, frame) ?: value
        }
        val away = { asked.options.firstOrNull()?.let { host.choose(it.index) } ?: host.dismiss() }
        PageBackHandler(away)
        val opening = remember { Animatable(Seal.CLOSED) }
        val stills = Studio.reduceMotion
        val scope = rememberCoroutineScope()
        LaunchedEffect(opening, envelope?.id) {
            withContext(Steady) { opening.animateTo(Seal.OPEN, MotionTokens.timed(Seal.MS, LinearEasing)) }
        }
        val skip: () -> Unit = { scope.launch { opening.snapTo(Seal.OPEN) } }
        Box(Modifier.pointerInput(opening) { detectTapGestures { skip() } }) {
            OpenedEnvelope(
                asked.prompt,
                envelope,
                { if (stills) Seal.still(opening.value) else opening.value },
            ) {
                // The second of two quick taps on the closed one lands here, and he has not read a word yet.
                if (opening.value == Seal.OPEN) away() else skip()
            }
        }
    }
}

/** What he was asked that day, and what he said. Nothing here tells him whether it was right: the scene around it does. */
@Composable
internal fun OpenedEnvelope(
    ask: String,
    envelope: CaseFile.Envelope?,
    progress: () -> Float = { Seal.OPEN },
    away: () -> Unit = {},
) {
    val said = envelope?.said
    val edge = Studio.dimens.space24
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(FILL).verticalScroll(rememberScrollState()).padding(edge),
            Arrangement.spacedBy(edge, Alignment.Bottom),
            Alignment.CenterHorizontally,
        ) {
            Text(ask, Modifier.fillMaxWidth(), style = Studio.type.body.copy(textAlign = TextAlign.Center))
            Box(Modifier.semantics { if (said != null) text = AnnotatedString(said) }) {
                Envelope(envelope?.day(), if (said == null) SHUT else progress, words = said)
            }
        }
        // The way out keeps its place, however much he once said.
        PrimaryButton(
            Studio.lexicon.text(P72Words.AWAY),
            away,
            Modifier.padding(start = edge, end = edge, bottom = edge),
        )
    }
}

private const val FILL = 1f
private val SHUT = { Seal.CLOSED }
private const val AS_LONG = 1f

/** A phone without animations shows its stills for as long, or the second of two quick taps would close it at once. */
private object Steady : MotionDurationScale {
    override val scaleFactor: Float = AS_LONG
}
