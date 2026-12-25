package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.scene.SceneBackdrop
import studio.ui.phone.scene.SceneText
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.scene.sceneLayer
import studio.ui.phone.shell.LocalLockWallpaperImage
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.installedScene
import studio.ui.phone.shell.sceneWallpaper
import studio.ui.phone.shell.storyFrame
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TEXT_PART = 0.4f
private const val GAP = 12f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SceneShotsTest {
    @Test
    fun doesNotExposeTheNextBeatBeforeDelivery() {
        val initial = SceneUi(PlaceId("hall"), "Hall", StoryClock(DAWN), persistentListOf("One"), persistentListOf())
        val state = mutableStateOf(initial)
        val text = SceneText(TextStyle.Default, TextStyle.Default, "Continue")
        withShell({
            sceneLayer(state.value, text, SceneBackdrop {}, {}) { BasicText(it.value) }
        }) { view ->
            assertEquals(listOf("Hall", "06:00", "One"), view.shellText())
            state.value =
                initial.copy(beats = persistentListOf("One", "Two", "Three"), pins = persistentListOf(PinId("A")))
            view.settleShell()
            assertTrue(view.shellText().containsAll(listOf("One", "Two", "Three", "A")))
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun aFingerLeavesThePageAsItIsAndALongPlaceNameKeepsClearOfTheTime() {
        val scene =
            SceneUi(PlaceId("hall"), LAST.repeat(ROWS), StoryClock(DAWN), persistentListOf(LAST), persistentListOf())
        var advances = FIRST
        withShell({ StudioTheme { installedScene(scene, "Continue", sheet = false) { advances++ } } }) { view ->
            val (place, time) =
                listOf(LAST.repeat(ROWS), "06:00").map { words ->
                    view.shellNodes(unmerged = true).single { it.line() == words }.boundsInRoot
                }
            assertTrue(time.left - place.right >= GAP)
            val before = view.picture()
            val now = SystemClock.uptimeMillis()
            val x = view.width * CENTER
            val y = view.height * CENTER

            fun touch(action: Int) {
                val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, x, y, NO_META_KEYS)
                try {
                    assertTrue(view.dispatchTouchEvent(event))
                } finally {
                    event.recycle()
                }
            }
            touch(MotionEvent.ACTION_DOWN)
            view.settleShell(SETTLE)
            assertTrue(before.sameAs(view.picture()))
            assertEquals(FIRST, advances)
            touch(MotionEvent.ACTION_UP)
            view.settleShell()
            assertEquals(SINGLE, advances)
        }
    }

    /** The question comes while the page is shown. Following the last line must not break off its rise. */
    @Test
    @Config(qualifiers = "mdpi")
    fun theLastLineStaysInViewAndTheSceneGoesOnWhenItsSheetArrives() {
        val lines = persistentListOf(*Array(SETTLE) { "Line $it" })
        val scene = mutableStateOf(SceneUi(PlaceId("hall"), "Hall", StoryClock(DAWN), lines, persistentListOf()))
        val sheet = mutableStateOf(false)
        withShell({ StudioTheme { installedScene(scene.value, "Continue", sheet.value) {} } }) { view ->
            view.settleShell(SETTLE)
            sheet.value = true
            view.settleShell(SETTLE)
            val region =
                view
                    .shellNodes(
                        unmerged = true,
                    ).single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
            assertTrue(region.boundsInRoot.bottom <= view.height * TEXT_PART)
            assertTrue(lines.last() in view.shellText())
            scene.value = scene.value.copy(beats = persistentListOf(LAST))
            view.settleShell()
            assertTrue(LAST in view.shellText())
        }
    }

    private fun ComposeView.picture(): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    @Test
    @Config(qualifiers = "mdpi")
    fun anAbsentHeadingTakesUpNoSpaceAboveTheFirstBeat() {
        val scene = SceneUi(PlaceId("outside"), null, null, persistentListOf("One"), persistentListOf())
        withShell({ StudioTheme { installedScene(scene, "Continue", sheet = false) {} } }) { view ->
            assertEquals(listOf("One"), view.shellText())
            val beat =
                view.shellNodes(unmerged = true).single { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "One"
                }
            assertEquals(BEAT_TOP, beat.boundsInRoot.top)
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun aLongQuestionLeavesTheLastBeatInViewButOnlyTheSheetCanBeReadOrTapped() {
        val beats = List(ROWS) { "A step" } + LAST
        val ops = listOf(Op.Scene(PlaceId("hall"), beats), Op.Ask(FIRST))
        val story = NoticeProgram(ops, follow = true)
        val answer = OptionDef(ANSWER)
        val question = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, QUESTION, null, listOf(answer))
        val episode = EpisodePack(story.episode.header, story.episode.ops, listOf(question))
        story.session(episode).use { time ->
            time.advanceUntilIdle()
            val plugins = Plugins(emptyList(), listOf(Card))
            val phone = PhoneInstallation(time.director, story.title, plugins, time.clock) { Services }
            var tag: PhoneFrameTag? = null
            // On a dark still a scrim that lies over the words twice cannot be measured.
            val paper = Bitmap.createBitmap(SINGLE, SINGLE, Bitmap.Config.ARGB_8888)
            paper.eraseColor(android.graphics.Color.WHITE)
            withShell({
                CompositionLocalProvider(LocalPhoneFrame provides { tag = it }) {
                    StudioTheme(reduceMotion = true) { StoryPhone(phone, { paper.asImageBitmap() }, {}, {}) }
                }
                phoneInsets(camera = false)
            }) { view ->
                view.resizeShell(WIDTH, HEIGHT)
                // The scrim must meet the reading area without dimming the last lines twice.
                val seam = STATUS + ((HEIGHT - STATUS - NAVIGATION) * TEXT_PART).roundToInt()
                view.checkGround(more = intArrayOf(seam - STATUS, seam))
                view.settleShell(SETTLE)
                assertEquals(PhoneFrameTag(PhoneFrameTag.Screen.SCENE, PhoneFrameTag.Surface.SHEET), tag)
                val sheet = view.shellNodes().single { it.config.contains(SemanticsProperties.PaneTitle) }
                val all = view.shellNodes(unmerged = true)
                val beat = all.single { it.line() == LAST }.boundsInRoot
                assertFalse(beat.isEmpty)
                assertTrue(beat.bottom <= sheet.boundsInRoot.top)
                assertFalse(all.any { it.line()?.endsWith("%") == true })
                assertTrue(QUESTION in view.shellText())
                assertFalse(LAST in view.shellText())
                assertEquals(SINGLE, view.shellNodes().count { it.config.contains(SemanticsActions.OnClick) })
            }
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun theLightestLockStillPreservesSceneTextContrastInBothThemes() {
        val scene = SceneUi(PlaceId("hall"), "Hall", StoryClock(DAWN), persistentListOf(LAST), persistentListOf())
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        val lock = bitmap.asImageBitmap()
        for (dark in listOf(false, true)) {
            withShell({
                CompositionLocalProvider(LocalLockWallpaperImage provides { lock }) {
                    StudioTheme(dark = dark) {
                        storyFrame(backdrop = {}, underlay = { sceneWallpaper { null } }) {
                            installedScene(scene, "Continue", sheet = false) {}
                        }
                        phoneInsets(camera = false)
                    }
                }
            }) { view ->
                val background = view.brightestEdge()
                for (label in listOf("Hall", "06:00", LAST)) {
                    val node = view.shellNodes(unmerged = true).single { it.line() == label }
                    assertTrue(node.boundsInRoot.top >= STATUS)
                    val text = mutableListOf<TextLayoutResult>()
                    assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(text) == true)
                    val ink =
                        text
                            .single()
                            .layoutInput.style.color
                    assertTrue((ink.luminance() + OFFSET) / (background + OFFSET) >= MIN_CONTRAST)
                }
            }
        }
    }

    private fun ComposeView.brightestEdge(): Float {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            draw(Canvas(bitmap))
            return maxOf(
                Color(bitmap.getPixel(INSET, INSET)).luminance(),
                Color(bitmap.getPixel(INSET, height - INSET)).luminance(),
            )
        } finally {
            bitmap.recycle()
        }
    }

    private fun SemanticsNode.line(): String? = config.getOrNull(SemanticsProperties.Text)?.singleOrNull()?.text

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            Column {
                BasicText(request.interaction.prompt)
                BasicText(ANSWER, Modifier.clickable { host.choose(FIRST) })
                repeat(ROWS) { BasicText("Detail") }
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val CENTER = 0.5f
        const val NO_META_KEYS = 0
        const val SINGLE = 1
        const val ROWS = 30
        const val WIDTH = 360
        const val HEIGHT = 640
        const val SETTLE = 32
        const val INSET = 8
        const val MIN_CONTRAST = 4.5f
        const val OFFSET = 0.05f
        const val LAST = "The door opens."
        const val QUESTION = "What happens next?"
        const val ANSWER = "Wait"
        const val DAWN = 360
        const val BEAT_TOP = 28f
    }
}
