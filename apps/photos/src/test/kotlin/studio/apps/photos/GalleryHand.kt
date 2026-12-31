package studio.apps.photos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.ui.testkit.ViewHand
import kotlin.test.assertEquals

private const val DARK = 0.5f

/** What a player sees, hears and touches in the photos app. [wait] lets so many milliseconds go by. */
@Suppress("MagicNumber") // How dark a dot is.
internal class GalleryHand(
    val glass: ComposeView,
    val wait: (Long) -> Unit,
) {
    val nodes: List<SemanticsNode>
        get() =
            (glass.getChildAt(0) as RootForTest)
                .also { it.measureAndLayoutForTest() }
                .semanticsOwner
                .getAllSemanticsNodes(mergingEnabled = true)

    /** All words on the page, read or heard. */
    val said: List<String> get() = nodes.flatMap { it.said() }

    /** The tiles that he sees, from the first to the last, and where each of them lies. */
    val tiles: Map<String, Rect>
        get() =
            nodes
                .filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button && !it.boundsInRoot.isEmpty }
                .filter { it.layoutInfo.isPlaced }
                .mapNotNull { node -> node.said().singleOrNull { it.matches(NAME) }?.let { it to node.boundsInRoot } }
                .sortedWith(compareBy({ it.second.top }, { it.second.left }))
                .toMap()

    /** The picture that lies open. */
    val open: String?
        get() =
            nodes
                .filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Image }
                .flatMap { it.said() }
                .singleOrNull()

    /** Whether the back key still means something here. The last step belongs to the phone. */
    val holdsBack: Boolean get() = keys.hasEnabledCallbacks()
    private val keys get() = (glass.context as ComponentActivity).onBackPressedDispatcher

    fun buttons(label: String) = nodes.filter { SemanticsActions.OnClick in it.config && label in it.said() }

    fun press(label: String) {
        val button = checkNotNull(buttons(label).singleOrNull()) { "No single \"$label\" in $said" }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        wait(PAGE)
    }

    fun back() {
        keys.onBackPressed()
        wait(PAGE)
    }

    fun tap(at: Offset) {
        ViewHand(glass).tap(at)
        wait(PAGE)
    }

    fun swipe(
        from: Offset,
        to: Offset,
    ) {
        val hand = ViewHand(glass)
        hand.down(from)
        hand.moves(to)
        hand.up()
        wait(ROLL)
    }

    /** Pulls the page up by so many dots. */
    fun pull(dots: Float) {
        val list = nodes.single { SemanticsActions.ScrollBy in it.config }
        assertEquals(true, list.config[SemanticsActions.ScrollBy].action?.invoke(0f, dots))
        wait(ROLL)
    }

    /** How many dark dots are drawn in [place]. */
    fun ink(place: Rect): Int {
        val sheet = Bitmap.createBitmap(glass.width, glass.height, Bitmap.Config.ARGB_8888)
        glass.draw(Canvas(sheet))
        return (place.left.toInt() until place.right.toInt()).sumOf { x ->
            (place.top.toInt() until place.bottom.toInt()).count { Color.luminance(sheet.getPixel(x, it)) < DARK }
        }
    }

    private fun SemanticsNode.said() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private companion object {
        const val PAGE = 200L
        const val ROLL = 1_200L

        /** Pictures of these tests say their own name. */
        val NAME = Regex("""p\d+""")
    }
}
