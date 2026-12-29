package studio.surfaces.place

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.render.scene3d.api.PLACE_BACKDROP
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.camera.PlacePictures
import studio.render.scene3d.host.SceneSurface
import studio.render.scene3d.host.placeGestures
import studio.script.model.scene.StandingPoint
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.phone.plan.PlanDrawing
import studio.ui.phone.plan.PlanPins
import studio.ui.phone.plan.PlanShadow
import studio.ui.phone.plan.pins

private const val OPEN = 0f
private const val CLOSED = 1f
private const val FADE_MS = 180
private const val AT_ONCE = 0

/** As long as the camera needs to stand straight above the plan. */
private const val ABOVE_MS = 450

/** A model that was opened for this page, and whether its walls rise when it is first seen. */
internal class OpenModel(
    val viewer: PlaceViewer,
    val rises: Boolean,
)

/** The picture of a stand that has been read. */
private class ReadShot(
    val stand: StandingPoint,
    val shot: StandShot,
)

@Composable
internal fun OpenModel?.shows(): Boolean = this != null && viewer.state.collectAsState().value == ViewerState.Showing

/**
 * The model, the picture of a stand and the drawing lie over each other in the same frame and see through the same
 * camera. So whatever comes late or fails is replaced by the next one without a jump: the drawing stands for the model
 * from outside, the still for the model from inside.
 */
@Composable
internal fun PlacePicture(
    page: PlacePage,
    model: OpenModel?,
    waits: Boolean,
    modifier: Modifier = Modifier,
) {
    val at = page.hand.state.at
    val shot = rememberShot(page)
    val pictures = rememberPictures(page, turns = shot?.shot?.round != null)
    val ready = model.shows()
    val drawn = waits || at.showing == Showing.PLAN
    val plan = rememberCover(drawn, arrives = ready)
    val covered by remember(plan) { derivedStateOf { plan.value == CLOSED } }
    val gone by remember(plan) { derivedStateOf { plan.value == OPEN } }
    val from = rememberFrom(page)
    Moves(page, model, pictures, shot, waits)
    Box(modifier.clipToBounds()) {
        if (model != null) ModelView(page, model.viewer, ready, hidden = covered && ready)
        if (shot != null && !ready && !covered) StandView(page, shot, pictures)
        if (!gone || drawn) PlanView(page, drawn, from, Modifier.graphicsLayer { alpha = plan.value })
    }
}

/** Whatever may come into view stands ready where he is. A picture waits until the one of the new stand has been read. */
@Composable
private fun Moves(
    page: PlacePage,
    model: OpenModel?,
    pictures: PlacePictures,
    shot: ReadShot?,
    waits: Boolean,
) {
    val shows = model.shows()
    SideEffect { page.moves = model?.viewer.takeIf { shows } ?: pictures }
    Follow(page, pictures, held = shot != null && shot.stand.id != page.hand.state.at.stand)
    if (model != null) Follow(page, model.viewer, held = model.rises && waits)
}

/** The drawing over the model or the picture. From a room it comes at once, from the model when the camera is above it. */
@Composable
private fun rememberCover(
    drawn: Boolean,
    arrives: Boolean,
): Animatable<Float, *> {
    val cover = remember { Animatable(if (drawn) CLOSED else OPEN) }
    val calm = Studio.reduceMotion
    LaunchedEffect(drawn, calm) {
        val to = if (drawn) CLOSED else OPEN
        if (calm) cover.snapTo(to) else cover.animateTo(to, tween(FADE_MS, if (drawn && arrives) ABOVE_MS else AT_ONCE))
    }
    return cover
}

/** The stand he took last, or null as long as he has only looked in from outside: the state names one from the start. */
@Composable
private fun rememberFrom(page: PlacePage): String? {
    val at = page.hand.state.at
    var stood by rememberSaveable(page.place.id.value) { mutableStateOf(false) }
    if (at.showing == Showing.ROOM) SideEffect { stood = true }
    return at.stand.takeIf { stood }
}

/** The model of this place while it carries the page. It is closed with the page and as soon as it has failed. */
@Composable
internal fun rememberModel(page: PlacePage): OpenModel? {
    if (page.hand.state.tier != PlaceTier.FULL) return null
    val calm = Studio.reduceMotion
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val model =
        remember(page) {
            page.media.scene?.openPlace(page.scene)?.let { viewer ->
                val at = page.hand.state.at
                val rises = !calm && page.enters && at.showing == Showing.MODEL
                viewer.level(at.level)
                viewer.go(if (rises) PlaceView.Above(at.level) else at.view())
                OpenModel(viewer, rises)
            }
        }
    DisposableEffect(model) { onDispose { model?.viewer?.close() } }
    LaunchedEffect(model, calm) { model?.viewer?.reduceMotion(calm) }
    LaunchedEffect(page, model, lifecycle) {
        if (model == null) return@LaunchedEffect page.fall()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.viewer.failing()
            page.fall(model.viewer.sight.value.look)
        }
    }
    return model
}

@Composable
private fun BoxScope.ModelView(
    page: PlacePage,
    viewer: PlaceViewer,
    ready: Boolean,
    hidden: Boolean,
) {
    val state = page.hand.state
    val sight = viewer.sight.collectAsState()
    DisposableEffect(viewer, state.at.level, state.tape == null) {
        viewer.level(state.at.level)
        viewer.tape(state.tape != null)
        onDispose {}
    }
    val hand =
        Modifier.placeGestures(viewer, Studio.reduceMotion) { x, y -> page.hand.touch(viewer.pick(x, y)) }
    // Its sky comes with it. Before that a light ground would flash in the dark theme.
    val ground = if (ready) Color(PLACE_BACKDROP) else Studio.colors.surface0
    Box(Modifier.matchParentSize().background(ground).say(page.place.label)) {
        SceneSurface({ viewer }, Modifier.matchParentSize().then(hand), visible = !hidden)
        Canvas(Modifier.matchParentSize()) { with(page.hand) { over(sight.value) } }
    }
}

@Composable
private fun BoxScope.StandView(
    page: PlacePage,
    read: ReadShot,
    pictures: PlacePictures,
) {
    RoundView(read.shot, pictures, page.hand::touch, Modifier.matchParentSize().say(read.stand.label)) { sight ->
        with(page.hand) { over(sight) }
    }
}

@Composable
private fun BoxScope.PlanView(
    page: PlacePage,
    drawn: Boolean,
    from: String?,
    modifier: Modifier,
) {
    val state = page.hand.state
    val floor = page.place.floors.find { it.id == state.at.level } ?: return
    val pins =
        remember(page, floor, state.thing, from) {
            PlanPins(page.place.pins(floor.id), setOfNotNull(state.thing), from)
        }
    val came = pins.all.find { it.id == from }?.let { Studio.lexicon.text(P68Words.CAME, "name" to it.label) }
    val under = remember(page, floor) { page.place.floors.filter { it.frame.base < floor.frame.base } }
    Box(modifier.matchParentSize().background(Studio.colors.surface0)) {
        PlanShadow(floor, under, Modifier.matchParentSize())
        PlanDrawing(
            floor,
            Modifier.matchParentSize().say(page.place.label).semantics { if (came != null) stateDescription = came },
            pins,
            onTouch = if (drawn) ({ page.hand.touch(it.names) }) else null,
        ) { layout -> with(page.hand) { over(layout) } }
    }
}

@Composable
private fun rememberPictures(
    page: PlacePage,
    turns: Boolean,
): PlacePictures =
    remember(page, turns) {
        val at = page.hand.state.at
        PlacePictures(page.scene, turns).apply {
            go(PlaceView.Inside(at.stand), page.look)
            if (at.showing != Showing.ROOM) go(at.view())
        }
    }

/**
 * The picture of the stand on which he is. It is read while the model still carries the page, so that it is there when the
 * model fails. The last one stays until the next has been read: nothing blinks, and there is nothing to wait for.
 */
@Composable
private fun rememberShot(page: PlacePage): ReadShot? {
    var shot by remember(page) { mutableStateOf<ReadShot?>(null) }
    val state = page.hand.state
    LaunchedEffect(page, state.at.stand, state.tier) {
        val stand = page.place.stands.first { it.id == state.at.stand }
        val pictures = stand.pictures ?: return@LaunchedEffect
        val round = pictures.round.takeIf { state.tier == PlaceTier.ROUND }
        val picture = round ?: pictures.still
        val image = page.media.picture(picture.asset)
        when {
            image != null -> {
                shot =
                    ReadShot(stand, StandShot(picture, image, round?.let { page.round(stand.id, image) }))
            }

            round != null -> {
                page.fall(page.look)
            }

            else -> {
                shot = null
            }
        }
    }
    return shot
}
