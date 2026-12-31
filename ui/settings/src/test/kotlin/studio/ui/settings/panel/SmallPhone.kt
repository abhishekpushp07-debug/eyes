package studio.ui.settings.panel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.robolectric.RuntimeEnvironment
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.audit.JourneyAudit
import studio.ui.testkit.audit.readAloud
import java.io.File
import kotlin.test.assertEquals

/** The cheapest phone with the largest letters: 360 by 568 dp, and everything written twice as large. */
@Suppress("MagicNumber") // The upper left corner.
internal class SmallPhone private constructor(
    private val view: ComposeView,
    private val frames: ViewFrames,
    private val lexicon: Lexicon,
) {
    fun words(key: String): String = lexicon.text(key)

    /** What the phone's own reader finds on the screen now. */
    fun heard(): List<String> = view.readAloud()

    fun stops(merged: Boolean = true): List<SemanticsNode> =
        (view.getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(merged)

    fun settle(): Unit =
        repeat(2) {
            frames.advance(SETTLED_MS)
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDE, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HIGH, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, WIDE, HIGH)
        }

    /** One screen further down, as a thumb does it, or false at the end of the page. */
    fun goesOn(): Boolean = goesOn(A_THUMB)

    private fun goesOn(far: Float): Boolean {
        val page = stops().firstOrNull { SemanticsActions.ScrollBy in it.config } ?: return false
        val range = page.config[SemanticsProperties.VerticalScrollAxisRange]
        if (range.value() >= range.maxValue()) return false
        val moved = page.config[SemanticsActions.ScrollBy].action?.invoke(0f, far) == true
        settle()
        return moved
    }

    /** To the end of the page. */
    fun down() {
        for (turn in 1..MOST_PAGES) if (!goesOn()) return
    }

    /** Into `build/small-phone`, to be looked at. */
    fun save(name: String) {
        val picture = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        val file = File("build/small-phone/$name.png").also { it.parentFile?.mkdirs() }
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Goes down the whole page. Nothing on it is cut, too small to touch or without a name. Returns all that is heard. */
    private fun walk(name: String): Set<String> {
        val audit = JourneyAudit(setOf(name), LARGEST)
        val heard = mutableSetOf<String>()
        var pages = 0
        do {
            // A thumb does not stop where only the edge of a button looks in. What is never whole is still named.
            for (turn in 1..A_FEW) if (!isButtonCut() || !goesOn(TARGET)) break
            audit.observe(name, view, dark = true)
            heard += heard()
            save("$name-${pages++}")
        } while (pages < MOST_PAGES && goesOn())
        audit.verify(emptyMap())
        return heard
    }

    private fun isButtonCut(): Boolean =
        stops().any {
            val here = it.boundsInRoot
            val isAtTheEdge = here.top <= 0f || here.bottom >= HIGH
            SemanticsActions.OnClick in it.config && here.height > 0f && here.height < TARGET && isAtTheEdge
        }

    companion object {
        const val HIGH = 568
        private const val TARGET = 48f
        private const val A_FEW = 3
        private const val WIDE = 360
        private const val LARGEST = 2f
        private const val A_THUMB = 380f
        private const val SETTLED_MS = 1_000L
        private const val MOST_PAGES = 12

        fun open(
            tag: String,
            screen: @Composable () -> Unit,
            play: SmallPhone.() -> Unit,
        ) {
            RuntimeEnvironment.setFontScale(LARGEST)
            val words = Words.of(tag)
            val frames = ViewFrames()
            frames.mount { view ->
                view.setContent {
                    StudioTheme { CompositionLocalProvider(LocalStudioLexicon provides words, screen) }
                }
                SmallPhone(view, frames, words).apply(SmallPhone::settle).play()
            }
        }

        /** Opens the [screen] in each language and goes down to its end. [said] are the words that have to be heard. */
        fun <S> everywhere(
            name: String,
            said: List<String>,
            begin: () -> S,
            screen: @Composable (S) -> Unit,
        ) {
            for (tag in listOf("hi-Latn", "hi", "en")) {
                val state = begin()
                open(tag, { screen(state) }) {
                    val heard = walk("$name-$tag")
                    val silent = said.map(::words).filter { text -> heard.none { text in it } }
                    assertEquals(emptyList(), silent, "$name $tag: $heard")
                }
            }
        }
    }
}
