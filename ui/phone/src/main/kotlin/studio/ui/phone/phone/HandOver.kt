package studio.ui.phone.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.kernel.StoryInstant
import studio.ui.kit.layout.fromEdges
import studio.ui.kit.layout.toEdges
import studio.ui.phone.lock.LOCK_TOP
import studio.ui.phone.lock.blockEndingTouches
import studio.ui.phone.lock.darkness
import studio.ui.phone.shell.PhoneLook
import kotlin.math.roundToInt

private const val WHOLE = 1f
private const val NOTHING = 0f
private const val NONE = 0

/** Where a lock screen says how it is unlocked and where its clock stands, so that the hour in the dark waits at that very place. */
internal val LocalLockPlace = staticCompositionLocalOf<LockPlace?> { null }

@Stable
internal class LockPlace {
    private var page: LayoutCoordinates? = null
    var top by mutableStateOf<Float?>(null)
        private set

    /** The lock screen that stands there now. */
    var lock by mutableStateOf<Lock?>(null)
        private set

    fun page(coordinates: LayoutCoordinates) {
        page = coordinates
    }

    fun clock(coordinates: LayoutCoordinates) {
        top = page?.takeIf { it.isAttached }?.localPositionOf(coordinates, Offset.Zero)?.y
    }

    fun stands(lock: Lock) {
        this.lock = lock
    }

    /** The next one may already stand there. */
    fun leaves(lock: Lock) {
        if (this.lock === lock) this.lock = null
    }

    @Immutable
    class Lock(
        val label: String,
        val unlock: () -> Boolean,
    )
}

/** The change on the screen, as long as the installation lives. A new process starts with the phone in hand. */
@Stable
internal class HandOverPlay(
    first: PhoneTurn,
) {
    var state by mutableStateOf(HandOverState(first))
    val moving by derivedStateOf { state.moving }
    val old by derivedStateOf { state.from?.look ?: PhoneLook(Color.Black) }
    val frame by derivedStateOf { HandOverFrame(state.atMs) }
    val place = LockPlace()

    /** What the last change says, from its first moment until the phone is unlocked. */
    var line by mutableStateOf<String?>(null)
        private set

    /** What a phone says that he finds open in his hand. It is told once, as the name of the page. */
    var found by mutableStateOf<String?>(null)
        private set
    private var changes = NONE

    fun follow(
        turn: PhoneTurn,
        reduced: Boolean,
        say: (before: StoryInstant?) -> String,
    ) {
        // Called while composing: the caller must not come again with every frame of the picture.
        val now = Snapshot.withoutReadObservation { state }
        val next = now.follow(turn, handOverMs(changes, reduced))
        if (next.turn.row != now.turn.row) {
            changes++
            line = say(next.from?.hour)
            found = null
        }
        state = next
    }

    fun taken() {
        line = null
    }

    /** He came back, or he begins, and nothing has changed hands. Behind a lock the words wait where it is unlocked. */
    fun finds(
        open: Boolean,
        say: (now: StoryInstant?) -> String?,
    ) {
        if (changes > NONE) return
        val words = say(state.turn.hour)
        if (open) found = words else line = words
    }

    suspend fun run() {
        var prior = withFrameMillis { it }
        while (moving) {
            withFrameMillis { now ->
                state = state.seen(now - prior)
                prior = now
            }
        }
    }
}

/**
 * [phone] is the real page of the phone in hand and already shows the new one, locked. It stays composed in one place, dark
 * and out of reach until it is raised. So there is one lock screen, and unlocking it is taking it.
 */
@Composable
internal fun HandOver(
    play: HandOverPlay,
    clock: TextStyle,
    phone: @Composable () -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(play, play.moving, lifecycle) {
        if (play.moving) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { play.run() }
    }
    handOverPicture(play, clock, phone)
    if (play.moving) BackHandler { }
}

@Composable
internal fun handOverPicture(
    play: HandOverPlay,
    clock: TextStyle,
    phone: @Composable () -> Unit,
) {
    // Below STARTED the waiting page takes no Back, starts nothing and counts nothing as read.
    val waiting = rememberLifecycleOwner(if (play.moving) Lifecycle.State.CREATED else Lifecycle.State.RESUMED)
    val page = play.found?.let { Modifier.semantics { paneTitle = it } } ?: Modifier
    Box(page.fillMaxSize().onPreviewKeyEvent { play.moving }) {
        // Below the page: a place that covers it would hide it from a reader.
        handOverVoice(play)
        if (play.moving) laidDown(play)
        raised(play, if (play.moving) Modifier.clearAndSetSemantics { } else Modifier) {
            CompositionLocalProvider(
                LocalLifecycleOwner provides waiting,
                LocalLockPlace provides play.place,
            ) { phone() }
            if (play.moving) darkness { play.frame[HandOverPart.LIT] }
        }
        if (play.moving) {
            hour(play, clock)
            blockEndingTouches()
        }
    }
}

@Composable
private fun laidDown(play: HandOverPlay) {
    Box(
        Modifier
            .toEdges()
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black) }
            .graphicsLayer {
                val frame = play.frame
                hold(frame[HandOverPart.AWAY])
                fall(frame[HandOverPart.FALLEN], side = -WHOLE)
            }.drawBehind {
                val away = play.frame[HandOverPart.AWAY]
                val light = HandOverTokens.AFTERGLOW * (WHOLE - play.frame[HandOverPart.ASLEEP])
                body(play.old.case, HandOverTokens.corner * away, lerp(Color.Black, play.old.glow, light))
            },
    )
}

@Composable
private fun raised(
    play: HandOverPlay,
    silent: Modifier,
    page: @Composable () -> Unit,
) {
    fun away() = WHOLE - play.frame[HandOverPart.NEAR]
    val glass =
        Modifier.graphicsLayer {
            clip = play.moving
            shape = RoundedCornerShape(HandOverTokens.corner * away())
        }
    Box(
        silent
            .toEdges()
            .fillMaxSize()
            .graphicsLayer {
                hold(away())
                fall(WHOLE - play.frame[HandOverPart.RISEN], side = WHOLE)
            }.drawWithContent {
                val seen = play.frame[HandOverPart.RISEN] > NOTHING
                val look = play.state.turn.look
                if (play.moving && seen) body(look.case, HandOverTokens.corner * away(), Color.Black)
                if (seen) drawContent()
                if (seen && look.edge) edge(look.case, play.frame[HandOverPart.NEAR])
            }.then(glass),
    ) {
        Box(Modifier.fromEdges().fillMaxSize().onGloballyPositioned(play.place::page)) { page() }
    }
}

/** The hour that is drawn now, or nothing for a phone without one. */
internal val HandOverPlay.figures: String
    get() =
        state
            .hour(frame[HandOverPart.TURNED])
            ?.clock
            ?.format()
            .orEmpty()

/** The figures alone in the dark. The other phone rises around them and they become its clock. */
@Composable
private fun hour(
    play: HandOverPlay,
    style: TextStyle,
) {
    val text by remember(play) { derivedStateOf { play.figures } }
    val page =
        Modifier.toEdges().fillMaxSize().graphicsLayer {
            alpha = play.frame[HandOverPart.HOUR]
            hold(WHOLE - play.frame[HandOverPart.NEAR])
        }
    Box(page.clearAndSetSemantics { }.fromEdges()) {
        val place =
            Modifier.layout { measurable, constraints ->
                val figures = measurable.measure(constraints.copy(minWidth = NONE, minHeight = NONE))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val middle =
                        Alignment.CenterHorizontally.align(
                            figures.width,
                            constraints.maxWidth,
                            layoutDirection,
                        )
                    figures.place(middle, play.place.top?.roundToInt() ?: LOCK_TOP.dp.roundToPx())
                }
            }
        BasicText(text, place, style = style)
    }
}
