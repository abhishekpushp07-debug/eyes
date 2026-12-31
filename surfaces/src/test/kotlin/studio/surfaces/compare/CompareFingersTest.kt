package studio.surfaces.compare

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.argumentView
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.comparisonFixture
import studio.surfaces.paper.PaperHand
import studio.surfaces.spokenScreen
import studio.ui.phone.plugin.SurfaceRequest

/** Two pictures over one another, under fingers that bring them closer before one of them points. */
@Suppress("MagicNumber") // Ways of a finger in pixels, and a small picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CompareFingersTest {
    private lateinit var view: View

    /** A red speck lies in the middle of the right place. It has to stay between the fingers, go with a push, and be what he answers. */
    @Test
    fun whatTheFingersBringCloserIsWhatTheyTouch() =
        ToolSession(::comparisonFixture).use { phone ->
            val prompt = checkNotNull(phone.state.interaction)
            val argument = checkNotNull(phone.state.argumentView(prompt))
            val place = checkNotNull(argument.images[argument.fields.label("tapOn")]).places().first()
            val picture = speck(place.center).asImageBitmap()
            val host = SpokenTarget()
            val plugin = ComparePlugin(phone.session, host) { remember(it) { picture } }
            spokenScreen({
                view = LocalView.current
                plugin.Surface(SurfaceRequest(plugin.kind, prompt), host)
            }) {
                // The divider goes to the edge, or a finger beside it would take it along.
                val divider = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
                check(divider(1f))
                val small = red()
                val at = small.middle()
                hand {
                    down(listOf(at - Offset(15f, 0f), at + Offset(15f, 0f)))
                    move(listOf(at - Offset(45f, 0f), at + Offset(45f, 0f)))
                    up()
                }
                val large = red()
                assertTrue("${small.size} ${large.size}", large.size > small.size * 3)
                assertTrue("$at ${large.middle()}", (large.middle() - at).getDistance() < 6)
                val way = Offset(-50f, 0f)
                hand {
                    down(listOf(at))
                    move(listOf(at + way))
                    up()
                }
                val there = red().middle()
                // The first bit of the way tells a push from a touch, and the picture stays put for it.
                val slip = ViewConfiguration.get(view.context).scaledTouchSlop + 1
                assertTrue("$at $there", (there - at - way).getDistance() < slip)
                touch(there)
                pick(Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
                assertEquals(place.id, (host.sent.single() as Target.Hotspot).region)
            }
        }

    private fun hand(does: PaperHand.() -> Unit) = PaperHand(view).does()

    private fun speck(at: ImagePoint): Bitmap =
        Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            for (y in -3..3) for (x in -3..3) setPixel((at.x * WIDE).toInt() + x, (at.y * HIGH).toInt() + y, Color.RED)
        }

    private fun SpokenScreen.red(): List<Offset> {
        advance(100)
        return drawn().run {
            (0 until height).flatMap { y ->
                (0 until width).filter { getPixel(it, y) == Color.RED }.map { Offset(it.toFloat(), y.toFloat()) }
            }
        }
    }

    private fun List<Offset>.middle() = Offset(map { it.x }.average().toFloat(), map { it.y }.average().toFloat())

    private companion object {
        const val WIDE = 240
        const val HIGH = 180
    }
}
