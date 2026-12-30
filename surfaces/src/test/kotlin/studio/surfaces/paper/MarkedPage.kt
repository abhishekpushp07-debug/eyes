package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.engine.paper.Papers
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import kotlin.test.assertNotNull

/** A page before the light whose marks are spots of plain colour, so a test looks for them on the glass as a player does. */
@Suppress("MagicNumber") // Places on a small screen. One point is one pixel here.
internal abstract class MarkedPage {
    protected val sent = mutableListOf<Target>()
    protected var room by mutableStateOf(SMALL)
    private lateinit var view: View

    protected fun play(
        vararg marks: Mark,
        font: Float = 1f,
        game: SpokenScreen.() -> Unit,
    ) {
        val held = PaperSample.lit.held
        val layers = PaperLayers(marks.map { it.layer })
        val question = Papers.Question("layers", Papers.Sheet(held.file, held.source, held.size, layers = layers))
        val desk =
            PaperDesk(PROMPT, "layers", question, { name ->
                marks.firstOrNull { it.id == name }?.picture ?: PaperSample.picture(name)
            }, { _, _ -> null }, { sent += it })
        spokenScreen({
            view = LocalView.current
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.size(room)) {
                    CompositionLocalProvider(LocalDensity provides Density(1f, font)) { english { desk.paperTool() } }
                }
            }
        }) {
            check(nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }(100f))
            game()
        }
    }

    @Composable
    protected fun english(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), content)

    protected fun SpokenScreen.pinch(
        middle: Offset,
        from: Float = NEAR,
        to: Float = FAR,
    ) = fingers(listOf(-from, from).map { middle + Offset(it, 0f) }, listOf(-to, to).map { middle + Offset(it, 0f) })

    protected fun SpokenScreen.drag(
        way: Offset,
        from: Offset = page.center,
    ) = fingers(listOf(from), listOf(from + way))

    protected fun SpokenScreen.tap(point: Offset) = fingers(listOf(point))

    protected fun SpokenScreen.fingers(
        from: List<Offset>,
        to: List<Offset> = from,
    ) {
        nodes()
        PaperHand(view).run {
            down(from)
            if (to != from) move(to)
            up()
        }
        advance(100)
    }

    protected fun SpokenScreen.chosen(): String? =
        nodes()
            .singleOrNull { it.clickable && it.config.getOrNull(SemanticsProperties.Selected) == true }
            ?.description
            ?.substringAfter(": ")

    protected fun SpokenScreen.place(mark: Mark): Rect =
        nodes().single { it.clickable && it.description == mark.says }.boundsInRoot

    /** The window of the page: where the whole sheet lies as long as nobody has made it larger. */
    protected val SpokenScreen.page: Rect get() = nodes().single { it.description == "Receipt" }.boundsInRoot

    /** Where the glass shows the colour of a mark. */
    protected fun SpokenScreen.seen(mark: Mark): Rect {
        nodes()
        val glass = picture()
        val found =
            (0 until glass.height).flatMap { y ->
                (0 until glass.width)
                    .filter { x -> glass.getPixel(x, y).like(mark.colour) }
                    .map { Offset(it.toFloat(), y.toFloat()) }
            }
        assertNotNull(found.firstOrNull(), "${mark.id} is not to be seen")
        return Rect(found.minOf { it.x }, found.minOf { it.y }, found.maxOf { it.x } + 1, found.maxOf { it.y } + 1)
    }

    /** The lamp tints every colour. A mark is still far from the yellow of the paper. */
    private fun Int.like(colour: Color?): Boolean {
        val mine = Color(this)
        val (one, other) = if (colour == Color.Red) mine.red to mine.blue else mine.blue to mine.red
        return one > maxOf(other, mine.green) * PURE
    }

    protected fun picture(): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }

    protected companion object {
        const val PROMPT = "What was taken out?"
        val SMALL = DpSize(360.dp, 640.dp)
        val TALL = DpSize(412.dp, 880.dp)
        val LYING = DpSize(400.dp, 460.dp)

        /** Half the way between two fingers, together and apart. */
        const val NEAR = 40f
        const val FAR = 110f

        /** A hand moves this much before the page follows it. */
        const val SLOP = 20f
        val EDGE = Offset(2f, 2f)
        const val PURE = 1.7f
    }
}

/** A place of the page with its colour. Without one it cannot be seen. */
internal class Mark(
    val id: String,
    val colour: Color?,
    val box: PaperBox,
) {
    val says = "In another ink: $id"

    val layer = PaperLayer(id, PaperLayer.Kind.SECOND_INK, AssetId(id), id, box, clear = CLEAR)

    val picture by lazy {
        val sheet = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888)
        val (left, top) = (box.x * WIDE).toFloat() to (box.y * HIGH).toFloat()
        val (right, bottom) = ((box.x + box.width) * WIDE).toFloat() to ((box.y + box.height) * HIGH).toFloat()
        val paint = Paint().also { it.color = (colour ?: Color.Transparent).toArgb() }
        Canvas(sheet).drawRect(left, top, right, bottom, paint)
        sheet.asImageBitmap()
    }
}

/** Fine enough that an edge stays sharp when the page is five times as large. */
private const val WIDE = 1200
private const val HIGH = 1500
private const val CLEAR = 50
