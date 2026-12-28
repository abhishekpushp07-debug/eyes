package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.apps.chat.PressBounds
import studio.apps.chat.rememberControlAction
import studio.kernel.ThreadId

internal val LocalPhotoRoute = staticCompositionLocalOf<PhotoRoute?> { null }

internal val LocalPhotoLabel = staticCompositionLocalOf<String?> { null }

private const val TARGET_DP = 48

// The actual More button must be reachable. A scroll offer can vanish during a gesture.
internal class PhotoRoutes(
    val thread: ThreadId,
    private val active: () -> Boolean,
) {
    val textRows = mutableStateMapOf<Int, TextRoute>()
    val rows = mutableStateMapOf<Int, PhotoRoute>()
    private var attached: PressBounds? = null
    private var exposure: Any? = null
    private var header by mutableStateOf<PressBounds?>(null)

    // A clipped header can return and disappear again before fallback callbacks leave composition.
    var interval by mutableStateOf(Any())
        private set

    @Composable
    fun more(
        modifier: Modifier,
        press: PressBounds,
    ): Modifier {
        val minimum = with(LocalDensity.current) { TARGET_DP.dp.roundToPx() }
        DisposableEffect(this, press) {
            attach(press)
            onDispose { if (attached === press) attach(null) }
        }
        return modifier.then(press.modifier).onGloballyPositioned {
            if (attached !== press) return@onGloballyPositioned
            val bounds = it.visibleInRoot()
            val reachable = press.takeIf { bounds.width >= minimum && bounds.height >= minimum }
            if (header !== reachable || exposure !== press.token) {
                press.interrupt()
                exposure = press.token
                header = reachable
                interval = Any()
            }
        }
    }

    // The replacement can itself be too short, and an older sibling can still be placed.
    private fun attach(press: PressBounds?) {
        attached = press
        header = null
        interval = Any()
    }

    fun owns(
        press: PressBounds,
        issued: Any?,
    ): Boolean = attached === press && interval === issued && active()

    fun token(): Pair<Any, Any>? {
        val issued = header?.takeIf { active() && it.visible() }?.token ?: return null
        return interval to issued
    }

    fun textOptions(thread: ThreadId): List<TextOption> =
        if (thread == this.thread) textRows.keys.sorted().mapNotNull { textRows[it]?.option() } else emptyList()

    fun options(thread: ThreadId): List<PhotoOption> =
        if (thread == this.thread) rows.keys.sorted().mapNotNull { rows[it]?.option() } else emptyList()
}

internal data class PhotoOption(
    private val route: PhotoRoute,
    private val child: PhotoPress,
    private val parent: ReplyPress,
    private val tokens: List<Any>,
    val canReply: Boolean,
) {
    val description get() = child.description
    val reply = { canReply && route.option() == this && parent.reply() }
    val open = { route.option() == this && child.open() }
    val select = { route.option() == this && child.select() }
}

internal class PhotoPress(
    val press: PressBounds,
    val open: () -> Boolean,
    val select: () -> Boolean,
    val current: () -> Boolean,
    val description: String?,
)

internal class ReplyPress(
    val press: PressBounds,
    val reply: () -> Boolean,
)

// Only the mounted single-photo renderer and its own reply parent can complete this pair.
internal class PhotoRoute(
    private val photos: PhotoRoutes,
    private val seq: Int,
    val canReply: () -> Boolean = { true },
) {
    // Returning to the same geometry must not revive an option from an earlier clipping interval.
    class Cut(
        val short: Boolean,
    )

    val headerInterval get() = photos.interval

    var photoCut by mutableStateOf(Cut(false))
        private set
    var replyCut by mutableStateOf(Cut(false))
        private set

    var photoShort: Boolean
        get() = photoCut.short
        set(value) {
            if (value != photoShort) photoCut = Cut(value)
        }

    var replyShort: Boolean
        get() = replyCut.short
        set(value) {
            if (value != replyShort) replyCut = Cut(value)
        }

    private var photo by mutableStateOf<PhotoPress?>(null)
    private var parent by mutableStateOf<ReplyPress?>(null)

    @Composable
    fun bindReply(
        press: PressBounds,
        reply: () -> Boolean,
    ) {
        DisposableEffect(this, press, reply) {
            parent = ReplyPress(press, reply)
            onDispose { parent = null }
        }
    }

    @Composable
    fun bindPhoto(
        press: PressBounds,
        open: () -> Boolean,
        select: () -> Boolean,
        current: () -> Boolean,
        description: String? = null,
    ) {
        val label = description ?: LocalPhotoLabel.current
        val mounted = rememberControlAction { current() }
        DisposableEffect(this, press, open, select, mounted, label) {
            val binding = PhotoPress(press, open, select, mounted, label)
            photo = binding
            photos.rows[seq] = this@PhotoRoute
            onDispose {
                if (photo === binding) {
                    photo = null
                    if (photos.rows[seq] === this@PhotoRoute) photos.rows.remove(seq)
                }
            }
        }
    }

    fun available(): Boolean {
        val child = photo ?: return false
        val row = parent ?: return false
        return photos.rows[seq] === this && photos.token() != null && child.current() &&
            child.press.exposed != null && row.press.exposed != null
    }

    fun option(): PhotoOption? {
        if ((!photoShort && !replyShort) || !available()) return null
        val child = photo ?: return null
        val row = parent ?: return null
        val header = photos.token() ?: return null
        val picture = child.press.token ?: return null
        val message = row.press.token ?: return null
        val tokens = listOf(header, picture, message, photoCut, replyCut)
        return PhotoOption(this, child, row, tokens, canReply())
    }
}
