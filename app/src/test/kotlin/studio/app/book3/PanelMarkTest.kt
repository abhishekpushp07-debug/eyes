package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.view.View
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
        const val STRANGERS = 4
        const val SETTLED_MS = 1_000L
    }
}
