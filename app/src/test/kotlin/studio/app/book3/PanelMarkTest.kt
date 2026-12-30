package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.os.Build
import android.view.View
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import studio.app.MINI_ID
import studio.app.RootState
import studio.app.StudioActivity
import studio.app.shows
import studio.panel.ScreenMark
import studio.panel.ScreenPicture
import studio.script.model.seal.BuildMark
import studio.script.model.words.P57Words
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The door says that a picture of his screen can be traced back to him. So it has to be true in the app itself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = SealedApp::class, qualifiers = "w360dp-h720dp-xhdpi")
internal class PanelMarkTest : PanelScreens() {
    private val strangers = List(STRANGERS) { BuildMark.create(Random(it).nextBytes(BuildMark.LENGTH)) }

    @Test
    fun aPictureOfTheStoryNamesHisInvitation() =
        start { activity ->
            await { activity.shows(atDoor(P57Words.DOOR_HEAD)) }
            comesIn(activity)
            await { activity.inLibrary }
            assertNull(ScreenMark.find(activity.picture(), strangers + app.mini.mark), "the library is not the story")
            checkNotNull(activity.host).open(MINI_ID)
            await {
                activity.host?.state?.value is RootState.InTitle && app.graph.panel
                    ?.desk
                    ?.value != null
            }
            elapse(SETTLED_MS)
            assertEquals(app.mini.mark, ScreenMark.find(activity.picture(), strangers + app.mini.mark)?.mark)
        }

    /** Many screens are off where they are black. In a dark room the smallest light over it would be seen. */
    @Test
    fun aBlackPageStaysBlackAndEveryOtherNamesHim() =
        start { activity ->
            var ground by mutableStateOf(Color.Black)
            activity.setContent {
                Box(Modifier.fillMaxSize().background(ground))
                MarkLayer(app.mini.mark)
            }
            frames.step()
            assertEquals(setOf(BLACK), activity.picture().points.toSet())
            for (page in listOf(Color.White, Color(NIGHT), Color(DUSK), Color.Gray)) {
                ground = page
                frames.step()
                val seen = activity.picture()
                assertEquals(app.mini.mark, ScreenMark.find(seen, strangers + app.mini.mark)?.mark, "$page")
                assertTrue(seen.points.all { it.isLeftOf(page.toArgb()) }, "$page")
            }
        }

    @Test
    fun androidNineIsSparedTheLayerItCannotDraw() {
        val newest = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.P)
        try {
            assertEquals(listOf(BlendMode.Modulate), ways())
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", newest)
        }
    }

    /** Never brighter, and never darker by more than was promised. */
    private fun Int.isLeftOf(page: Int) =
        listOf(RED, GREEN, BLUE).all { (page shr it and FULL) - (this shr it and FULL) in START..ScreenMark.DEEPEST }

    private fun StudioActivity.picture(): ScreenPicture {
        val root = window.decorView
        val bitmap = Bitmap.createBitmap(Shown(root), root.width, root.height, Bitmap.Config.ARGB_8888)
        val points = IntArray(root.width * root.height)
        bitmap.getPixels(points, START, root.width, START, START, root.width, root.height)
        return ScreenPicture(root.width, root.height, points)
    }

    /** Drawn as the phone draws it. */
    private class Shown(
        private val root: View,
    ) : Picture() {
        override fun getWidth() = root.width

        override fun getHeight() = root.height

        override fun requiresHardwareAcceleration() = true

        override fun draw(canvas: Canvas) = root.draw(canvas)
    }

    private companion object {
        const val START = 0
        const val BLACK = 0xFF000000.toInt()
        const val NIGHT = 0xFF0B0C10
        const val DUSK = 0xFF303030
        const val RED = 16
        const val GREEN = 8
        const val BLUE = 0
        const val FULL = 0xff
        const val STRANGERS = 29
        const val SETTLED_MS = 1_000L
    }
}
