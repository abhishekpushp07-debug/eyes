package studio.apps.chat.media

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.DialogProperties
import studio.apps.chat.ChatServices
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.messageTime
import studio.apps.chat.timeline.spokenMark
import studio.apps.chat.titleLine
import studio.engine.query.asksAbout
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.glass.GlassWindow
import studio.ui.phone.media.mediaSender
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.FilmDoor
import studio.ui.phone.plugin.OpenFilm
import studio.ui.phone.plugin.evidenceViewer

/** The films of one conversation, and the message whose film is open over it. */
@Stable
internal class FilmVisit(
    val door: FilmDoor,
    val session: TitleSession,
    val thread: ThreadId,
) {
    val seq: Int? get() = door.open?.takeIf { it.thread == thread }?.seq

    /** Where his finger found the picture. Null when the phone came back by itself: then nobody asks for anything. */
    var from: PhotoBounds? = null
        private set
    val item: Item.Bubble?
        get() {
            val now = session.state.value
            val rows = now.view.items(OpContext.InThread(thread))
            return rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble
        }

    fun shape(item: Item.Bubble): Float? = door.shape(thread, item.seq)

    /** The message is there, and so is its film: another build of the title may have taken it out. */
    fun stands(): Boolean = item?.let(::shape) != null

    fun open(
        item: Item.Bubble,
        bounds: PhotoBounds,
    ) {
        from = bounds
        door.open = OpenFilm(thread, item.seq)
    }

    fun close() {
        door.open = null
    }
}

@Composable
internal fun rememberFilmVisit(
    host: AppPluginHost,
    active: ChatPlayback,
    thread: ThreadId,
): FilmVisit? {
    val door = (host.services as? ChatServices)?.films ?: return null
    return remember(door, active, thread) { FilmVisit(door, active.session, thread) }
}

/** Like a photo: its picture with the time and the ticks, its caption, and the same hands on it. */
@Composable
internal fun MediaOwner.liveFilm(
    item: Item,
    size: IntSize,
    label: String?,
    select: () -> Unit,
) {
    val visit = films ?: return
    val bubble = item as? Item.Bubble ?: return
    val byline = media.photos.cast.byline(visit.thread, bubble)
    val words = LocalMediaWords.current
    val what = label ?: words.text(LexKeys.CHAT_VIDEO)
    val spoken = listOfNotNull(what, byline, bubble.spokenMark(words)).joinToString("\n")
    val play = Studio.lexicon.text(P54Words.PLAY)
    val state = visit.session.state
    val actions =
        remember(visit, bubble, spoken, select, play) {
            val may = { state.value.allowsMedia() }
            PhotoActions({ visit.open(bubble, it) }, select, description = spoken, current = may, verb = play)
        }
    media.photos.framed(bubble, size, actions, receipts) {
        visit.door.Row(visit.thread, bubble.seq, Modifier.fillMaxSize())
    }
}

/** A single picture in the conversation, with everything that is said about it. */
@Suppress("LongParameterList") // Five of them, the modifier and the picture itself.
@Composable
internal fun SessionPhotos.framed(
    item: Item.Bubble,
    size: IntSize,
    actions: PhotoActions,
    receipts: Receipts?,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    val bubble = remember(item) { describe(item) }
    val ticks = rememberPhotoTicks(receipts, item.seq.toLong(), bubble.outgoing)
    val reserved = with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
    photoBubbleView(bubble, reserved, actions.copy(ticks = ticks), modifier, picture)
}

@Composable
private fun Cast.byline(
    thread: ThreadId,
    item: Item.Bubble,
): String {
    val time = item.messageTime?.clock?.format()
    return LocalMediaWords.current.mediaByline(mediaSender(thread, item.from).orEmpty(), time.orEmpty())
}

/**
 * Only this reads which film is open, so the conversation below is not composed again when one opens or closes. The
 * glass lays it aside for a call and a lock, and closes it with the evening and for a question about something else.
 * Only a page of the story ends it here.
 */
@Composable
internal fun openedFilm(host: AppPluginHost) {
    val visit = LocalMedia.current?.films ?: return
    val seq = visit.seq ?: return
    val now = visit.session.state.collectAsState()
    val stays by remember(now, seq) { derivedStateOf { now.value.director.gate == null && visit.stands() } }
    LaunchedEffect(visit, stays) { if (!stays) visit.close() }
    val item = remember(visit, seq) { visit.item?.takeIf { visit.stands() } } ?: return
    key(visit, seq) { filmPage(visit, item, host.title.cast.byline(visit.thread, item)) }
}

/** It grows out of the picture he touched, and goes back into it. */
@Composable
private fun filmPage(
    visit: FilmVisit,
    item: Item.Bubble,
    byline: String,
) {
    val motion = Studio.motion.sendFly
    val from = visit.from
    val grown = remember { Animatable(if (from == null) WHOLE else SMALL) }
    var leaves by remember { mutableStateOf(false) }
    val leave = { leaves = true }
    LaunchedEffect(leaves, motion) {
        grown.animateTo(if (leaves) SMALL else WHOLE, motion.spec)
        if (leaves) visit.close()
    }
    LocalViewerCoverage.current?.cover()
    val properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    val asked = {
        val now = visit.session.state.value
        (item.body as? Body.Media)?.assets.orEmpty().any(now::asksAbout)
    }
    GlassWindow(leave, properties, about = asked) {
        evidenceViewer()
        val paper = Studio.colors.surface0
        val grows = Modifier.graphicsLayer { growsFrom(from.takeUnless { motion.fade }, grown.value) }
        val page = grows.fillMaxSize().background(paper)
        Column(page.safeTop().safeBottom()) {
            titleLine(byline, LocalMediaWords.current.text(LexKeys.CHAT_BACK), leave)
            visit.door.Page(visit.thread, item.seq, asked = from != null, Modifier.weight(WHOLE))
        }
    }
}

/** The middle of the page starts on the middle of the picture, as wide as that. */
private fun GraphicsLayerScope.growsFrom(
    from: PhotoBounds?,
    grown: Float,
) {
    alpha = (grown * SOON).coerceAtMost(WHOLE)
    if (from == null || size.width == SMALL) return
    val start = from.width / size.width
    val scale = start + (WHOLE - start) * grown
    val away = WHOLE - grown
    transformOrigin = TransformOrigin(SMALL, SMALL)
    scaleX = scale
    scaleY = scale
    translationX = from.left * away
    translationY = (from.top + (from.height - size.height * start) / HALF) * away
}

private const val SMALL = 0f
private const val WHOLE = 1f
private const val HALF = 2

/** The page is seen before it is large. */
private const val SOON = 3
