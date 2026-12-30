package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.Looper
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.Duration

private const val NEWEST = 0
private const val QUALITY = 100
private const val SETTLE = 40
private const val FRAME_MS = 16L
private val FRAME = Duration.ofMillis(FRAME_MS)

/** One screen, drawn frame by frame. [advance] moves the clock of the story along with every frame. */
internal class PhoneWindow(
    private val advance: (Long) -> Unit,
) : AutoCloseable {
    private val clock = BroadcastFrameClock()
    private val ui = CoroutineScope(Dispatchers.Main.immediate + clock)
    private val recomposer = Recomposer(ui.coroutineContext)
    private val window = Robolectric.buildActivity(ComponentActivity::class.java).setup()
    private var elapsed = Duration.ZERO
    val screen = ComposeView(window.get())

    init {
        ui.launch { recomposer.runRecomposeAndApplyChanges() }
        screen.setParentCompositionContext(recomposer)
        window.get().setContentView(screen, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun show(content: @Composable () -> Unit) = screen.setContent(content)

    fun settle() = repeat(SETTLE) { frame() }

    private fun frame() {
        advance(FRAME_MS)
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(FRAME)
        elapsed += FRAME
        clock.sendFrame(elapsed.toNanos())
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** As many frames as it takes, but not more than [most]. */
    fun frames(
        most: Int,
        done: () -> Boolean,
    ): Boolean {
        repeat(most) { if (done()) return true else frame() }
        return done()
    }

    fun nodes(): List<SemanticsNode> =
        screen.allViews
            .filterIsInstance<RootForTest>()
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
            .toList()

    fun said(): List<String> = nodes().map { it.said() }.filter(String::isNotEmpty)

    /** The one button that says [label], and nothing else on top of it. */
    fun press(label: String) {
        val buttons = nodes().filter { SemanticsActions.OnClick in it.config && it.said() == label }
        val button = checkNotNull(buttons.singleOrNull()) { "No single \"$label\" in ${said()}" }
        check(button.config[SemanticsActions.OnClick].action?.invoke() == true) { label }
        settle()
    }

    /** Down to the newest message, as a player who has read along. */
    fun toTheEnd() {
        val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }
        check(list.config[SemanticsActions.ScrollToIndex].action?.invoke(NEWEST) == true)
        settle()
    }

    fun save(file: File) {
        val drawn =
            object : Picture() {
                override fun getWidth() = screen.width

                override fun getHeight() = screen.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) = screen.draw(canvas)
            }
        file.parentFile?.mkdirs()
        val frame = Bitmap.createBitmap(drawn, screen.width, screen.height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { check(frame.compress(Bitmap.CompressFormat.PNG, QUALITY, it)) }
        frame.recycle()
    }

    override fun close() {
        screen.disposeComposition()
        recomposer.cancel()
        ui.cancel()
        window.close()
    }
}

/** What the ear hears of it, which is what a test looks for. */
internal fun SemanticsNode.said(): String =
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
