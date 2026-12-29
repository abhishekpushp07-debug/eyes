package studio.surfaces.field

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.story.FieldBrief
import studio.script.model.story.RadioCall
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.ColorTokens

/** A dark frame, the place in it, the clock of the story in the corner. Most of the time nothing happens. */
@Composable
internal fun watchScene(
    watch: Watch,
    prompt: String,
    stills: Stills,
    calls: List<RadioCall> = emptyList(),
    feel: (Roll.Reply) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Text(prompt, Modifier.padding(Studio.dimens.space16), Studio.type.body)
        Box(Modifier.weight(FULL).fillMaxWidth().background(ColorTokens.Dark.surface0)) {
            finder(watch, stills)
        }
        rollStrip(watch, stills)
        when {
            watch.given != null -> Box(Modifier.padding(Studio.dimens.space16)) { callStrip(calls) }
            watch.asking -> enough(watch)
            else -> controls(watch, feel)
        }
    }
}

/** What the camera sees. A kept picture may lie over it, then the watch goes on in the corner. */
@Composable
private fun BoxScope.finder(
    watch: Watch,
    stills: Stills,
) {
    val live = liveStill(watch, stills)
    val opened = watch.opened
    if (opened == null) {
        view(watch.sight, live)
    } else {
        val close = Studio.lexicon.text(P65Words.CLOSE)
        Pressable(watch::close, Modifier.fillMaxSize(), description = close) {
            view(opened, opened.still?.let { stills(it) })
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(Studio.dimens.space12)
                .fillMaxWidth(CORNER)
                .aspectRatio(SHAPE)
                .background(ColorTokens.Dark.surface0)
                .border(Studio.dimens.outline, ColorTokens.Dark.onSurfaceMedium),
        ) { view(watch.sight, live) }
    }
    Column(
        Modifier.align(Alignment.TopEnd).padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
        horizontalAlignment = Alignment.End,
    ) {
        stamp(watch.time)
        if (opened != null) stamp(Studio.lexicon.text(P65Words.KEPT, "time" to watch.line.clock(opened)))
    }
}

/** The next picture is loaded while this one stands: the change is a cut and never a black moment. */
@Composable
private fun liveStill(
    watch: Watch,
    stills: Stills,
): ImageBitmap? {
    val sight = watch.sight ?: return null
    var live: ImageBitmap? = null
    for (id in listOfNotNull(sight.still, watch.line.after(sight)?.still).distinct()) {
        val picture = key(id) { stills(id) }
        if (id == sight.still) live = picture
    }
    return live
}

/** Where a title has no still, its line says the same second in words. */
@Composable
private fun view(
    sight: FieldBrief.Sight?,
    picture: ImageBitmap?,
) {
    if (sight == null) return
    if (picture != null) {
        Image(picture, sight.line, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        return
    }
    var waited by remember { mutableStateOf(sight.still == null) }
    LaunchedEffect(Unit) {
        delay(PATIENCE)
        waited = true
    }
    if (waited) {
        Box(Modifier.fillMaxSize().padding(Studio.dimens.space32), Alignment.Center) {
            val type = Studio.type.narration
            Text(
                sight.line,
                style = remember(type) { type.copy(textAlign = TextAlign.Center) },
                color = ColorTokens.Dark.onSurfaceHigh,
            )
        }
    }
}

@Composable
private fun stamp(text: String) {
    Text(
        text,
        Modifier
            .background(ColorTokens.Dark.surface0.copy(alpha = SHADE), Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space8, vertical = Studio.dimens.space2),
        Studio.type.mono,
        ColorTokens.Dark.onSurfaceHigh,
    )
}

@Composable
private fun controls(
    watch: Watch,
    feel: (Roll.Reply) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(Studio.dimens.space12), horizontalAlignment = Alignment.CenterHorizontally) {
        val type = Studio.type.label
        Text(
            reply(watch),
            Modifier.liveRegion(polite = true),
            remember(type) { type.copy(textAlign = TextAlign.Center) },
            Studio.colors.onSurfaceMedium,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = Studio.dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(FULL))
            shutter(watch.roll.left > NONE) {
                watch.press()?.let(feel)
            }
            Box(Modifier.weight(FULL).padding(start = Studio.dimens.space8), Alignment.Center) { layDown(watch) }
        }
    }
}

/** With a full roll, or when nothing more comes, this is the one step that is left. Then it looks like it. */
@Composable
private fun layDown(watch: Watch) {
    val label = Studio.lexicon.text(P65Words.DOWN)
    val ask = { watch.ask(open = true) }
    if (watch.over || watch.roll.left <= NONE) PrimaryButton(label, ask) else QuietButton(label, ask)
}

@Composable
private fun reply(watch: Watch): String {
    val words = Studio.lexicon
    val left = watch.roll.left
    return when {
        watch.twice -> words.text(P65Words.TWICE)
        left <= NONE -> words.text(P65Words.FULL)
        watch.over -> words.text(P65Words.OVER)
        left == ONE -> words.text(P65Words.LEFT_ONE)
        else -> words.text(P65Words.LEFT, "count" to left.toString())
    }
}

/** It works when the finger comes down and not when it goes up: the picture he saw is the picture he gets. */
@Composable
private fun shutter(
    ready: Boolean,
    press: () -> Unit,
) {
    val label = Studio.lexicon.text(P65Words.KEEP)
    val latest by rememberUpdatedState(press)
    var held by remember { mutableStateOf(false) }
    val ink = if (ready) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceLow
    Spacer(
        Modifier
            .size(SHUTTER.dp)
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick {
                    latest()
                    true
                }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    held = true
                    latest()
                    waitForUpOrCancellation()
                    held = false
                }
            }.drawBehind { button(ink, held) },
    )
}

private fun DrawScope.button(
    ink: Color,
    held: Boolean,
) {
    val ring = RING.dp.toPx()
    val radius = size.minDimension / HALF - ring
    drawCircle(ink, radius, style = Stroke(ring))
    drawCircle(ink, (radius - ring * HALF) * if (held) PRESSED else FULL)
}

/** The one question before the roll counts. */
@Composable
private fun enough(watch: Watch) {
    val words = Studio.lexicon
    val question = words.text(if (watch.roll.kept.isEmpty()) P65Words.NOTHING else P65Words.ENOUGH)
    Column(
        Modifier.fillMaxWidth().padding(Studio.dimens.space16),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        Text(question, Modifier.liveRegion(polite = true), Studio.type.body)
        PrimaryButton(words.text(P65Words.YES), watch::give, Modifier.fillMaxWidth())
        QuietButton(words.text(P65Words.WATCH), { watch.ask(open = false) }, Modifier.fillMaxWidth())
    }
}

private const val FULL = 1f
private const val NONE = 0
private const val ONE = 1
private const val HALF = 2f
private const val CORNER = 0.36f
private const val SHAPE = 1.5f
private const val SHADE = 0.72f
private const val PATIENCE = 1_200L
private const val SHUTTER = 76
private const val RING = 3
private const val PRESSED = 0.86f
