package studio.surfaces.grounds

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import studio.engine.query.OptionView
import studio.script.model.Contact
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.kit.layout.toEdges
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures

/** One of those he may name. Without a [face] it is the way to name nobody. */
@Immutable
internal data class NightChoice(
    val index: Int,
    val label: String,
    val face: Contact?,
)

/**
 * The last question of an evening: whom does he suspect tonight? The writer's question and names come as an ordinary
 * question. Its last option names nobody, and it is as large as any face.
 */
public class NightPlugin(
    private val pictures: TitlePictures,
) : SurfacePlugin {
    override val kind: String = KIND

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val asked = request.interaction
        val choices = remember(asked) { pictures.suspects(asked.options) }
        val night = remember(asked.index) { Animatable(OPEN) }
        val falls = Studio.moves(DUSK_MS)
        LaunchedEffect(night) { night.animateTo(CLOSED, falls) }
        // It comes by itself, so a touch that was meant for the conversation must not name a face that he has not seen.
        val seen = remember(asked.index) { mutableStateOf(false) }
        LaunchedEffect(seen) {
            // The first picture is the heavy one. Until it is drawn he still looks at the conversation.
            withFrameNanos {}
            delay(SEEN_MS)
            seen.value = true
        }
        Nightly(asked.prompt, choices, pictures, night::value, host::choose.takeIf { seen.value })
    }

    private companion object {
        const val KIND = "night"
        const val DUSK_MS = 900
        const val SEEN_MS = 400L
    }
}

/** Everybody he may name has a face, and the last way out has none. */
internal fun TitlePictures.suspects(options: List<OptionView>): PersistentList<NightChoice> {
    val last = options.lastOrNull()
    return options
        .map { NightChoice(it.index, it.label, named(it.label).takeIf { _ -> it != last }) }
        .toPersistentList()
}

/**
 * The screen is dark in every title and at every hour. All faces are there at once, so nobody stands behind the edge of
 * the screen. One tap is all it takes, and before there is somebody to [choose] it does nothing.
 */
@Composable
internal fun Nightly(
    ask: String,
    choices: PersistentList<NightChoice>,
    pictures: TitlePictures,
    night: () -> Float = { CLOSED },
    choose: ((Int) -> Unit)? = {},
) {
    val dark = ColorTokens.Dark
    // Large letters need the width more than the faces do.
    val wide = if (choices.size > FEW && LocalDensity.current.fontScale < LARGE) MANY_WIDE else FEW_WIDE
    // The phone's own ground lies behind the bars too, and by day it is white.
    Box(Modifier.toEdges().fillMaxSize().drawBehind { drawRect(Color.Black, alpha = night()) })
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(Int.MAX_VALUE))
            .padding(horizontal = Studio.dimens.space8, vertical = Studio.dimens.space24)
            .graphicsLayer { alpha = night() },
        Arrangement.spacedBy(Studio.dimens.space12, Alignment.Bottom),
    ) {
        choices.chunked(wide).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space4)) {
                // Every place is as wide as the next, however long a name is. A short row stands in the middle.
                val beside = (wide - row.size) * HALF
                if (beside > OPEN) Spacer(Modifier.weight(beside))
                row.forEach { choice ->
                    key(choice.index) {
                        val say = choose?.let { tell -> { tell(choice.index) } }
                        Suspect(choice, dark, pictures, Modifier.weight(PLACE), say)
                    }
                }
                if (beside > OPEN) Spacer(Modifier.weight(beside))
            }
        }
        Text(
            ask,
            Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space8).semantics {
                heading()
                traversalIndex = FIRST
            },
            style = Studio.type.header.copy(textAlign = TextAlign.Center),
            color = dark.onSurfaceHigh,
        )
    }
}

@Composable
private fun Suspect(
    choice: NightChoice,
    dark: ColorTokens,
    pictures: TitlePictures,
    place: Modifier,
    choose: (() -> Unit)?,
) {
    // A finger that came down before he saw the faces finds nothing under it when it is lifted.
    val touch = if (choose == null) Modifier else Modifier.clickable(role = Role.Button, onClick = choose)
    Column(
        place
            .clip(Studio.shapes.card)
            .then(touch)
            .padding(vertical = Studio.dimens.space8)
            .clearAndSetSemantics {
                contentDescription = choice.label
                role = Role.Button
                // Before he sees the faces nothing happens, and the screen reader says so.
                onClick { choose?.invoke() != null }
            },
        Arrangement.spacedBy(Studio.dimens.space8),
        Alignment.CenterHorizontally,
    ) {
        if (choice.face == null) {
            Box(Modifier.size(FACE.dp).border(Studio.dimens.space2, dark.onSurfaceMedium, CircleShape))
        } else {
            // By day the grey behind somebody without a name would be the only bright spot.
            StudioTheme(dark = true, reduceMotion = Studio.reduceMotion) { pictures.Face(choice.face, FACE.dp) }
        }
        Text(choice.label, style = Studio.type.label.copy(textAlign = TextAlign.Center), color = dark.onSurfaceHigh)
    }
}

private const val FIRST = -1f
private const val FEW = 6
private const val FEW_WIDE = 3
private const val MANY_WIDE = 4
private const val LARGE = 1.3f
private const val PLACE = 1f
private const val HALF = 0.5f
private const val FACE = 72
