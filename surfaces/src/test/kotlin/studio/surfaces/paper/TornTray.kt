package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.paper.TornTray.AROUND
import studio.surfaces.paper.TornTray.NEAR
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import kotlin.test.assertNotNull

/** The paper of a [question] as the game opens it. The fingers go to its [view]. Another [key] asks the same once more. */
internal fun paperPage(
    question: Papers.Question,
    still: Boolean,
    view: (View) -> Unit,
    key: () -> String = { "one" },
    game: SpokenScreen.() -> Unit,
) = spokenScreen({
    view(LocalView.current)
    StudioTheme(dark = false, reduceMotion = still) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            PaperSample.desk(question, key()).paperTool()
        }
    }
}, game)

internal fun SpokenScreen.thumbs(): List<Rect> =
    nodes().filter { it.clickable && "Half from" in it.description }.map { it.boundsInRoot.deflate(AROUND) }

/** The piece in the tray itself, without the room around it that belongs to the finger. */
internal fun SpokenScreen.paper(view: View): Rect {
    nodes()
    return (view as RootForTest)
        .semanticsOwner
        .getAllSemanticsNodes(mergingEnabled = false)
        .single { NEAR in it.description && it.config.getOrNull(SemanticsProperties.StateDescription) == null }
        .boundsInRoot
}

internal fun SpokenScreen.thumb(name: String): Rect =
    nodes().single { it.clickable && name in it.description }.boundsInRoot.deflate(AROUND)

/** The piece on the table says how it lies, the one in the tray does not. */
internal fun SpokenScreen.loose(on: List<SemanticsNode> = nodes()): SemanticsNode? =
    on.singleOrNull {
        "Half from" in it.description && it.config.getOrNull(SemanticsProperties.StateDescription) != null
    }

internal fun SpokenScreen.held(on: List<SemanticsNode> = nodes()): Rect =
    on.single { "Upper half" in it.description }.boundsInRoot

internal fun SpokenScreen.state(): String = loose()?.config?.getOrNull(SemanticsProperties.StateDescription).orEmpty()

internal fun SpokenScreen.says(text: String) = nodes().any { text in it.label }

/** On the table paper is beside paper: neither piece covers the middle of the other. */
internal fun SpokenScreen.assertLies() {
    val (piece, held) = assertNotNull(loose(), "Nothing on the table").boundsInRoot to held()
    assertFalse("$piece $held", piece.contains(held.center) || held.contains(piece.center))
    assertTrue("$piece", piece.center.y < thumbs().first { !it.isEmpty }.top)
}

/** The pieces in the tray and the time their paper takes. */
internal object TornTray {
    const val NEAR = "Half from the coat"
    const val FAR = "Half from the bin"
    const val FRAME = 16L
    const val LONG = 400L

    /** The longest teeth of both halves reach into one another. */
    const val TOOTH = 12f

    /** The tray's own edge around a paper. */
    const val AROUND = 8f
}
