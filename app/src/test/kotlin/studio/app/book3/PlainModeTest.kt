package studio.app.book3

import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.PhoneFeedback
import studio.app.RootHost
import studio.app.SlicePlayer
import studio.app.VariantTools
import studio.app.action
import studio.app.labels
import studio.app.sliceNodes
import studio.apps.evidence.objectviewer.ObjectDescription
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ObjectViewer
import studio.kernel.AssetId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Each thing twice on the same phone: without the switch it opens, with it never. A phone here is no weak one by itself. */
@Suppress("MagicNumber") // Counts, and single frames.
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = FilmApp::class,
    qualifiers = "w360dp-h640dp-mdpi",
    shadows = [CountedCodec::class, LayeredSound::class],
)
internal class PlainModeTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun aReelStandsOnItsStillsAndTakesNoDecoder() {
        assertTrue(decodersOfAReel(plain = false) > 0)
        assertEquals(0, decodersOfAReel(plain = true))
    }

    @Test
    fun anObjectOpensItsPhotosAndNoScene() {
        val scene = FakeScene3d()
        assertEquals(DeviceTier.STANDARD, touchAnObject(scene, plain = false, "View in 3D"))
        assertNotNull(scene.lastViewer)
        val unused = FakeScene3d()
        assertEquals(DeviceTier.LOW, touchAnObject(unused, plain = true, "Stills"))
        assertNull(unused.lastViewer)
    }

    private fun decodersOfAReel(plain: Boolean): Int {
        CountedDecoders.reset()
        CountedDecoders.screen = REELS
        return SlicePlayer(frames, startedPlain(plain)).use { player ->
            player.reel()
            repeat(LONG_ENOUGH) {
                player.showWindows()
                Thread.sleep(1)
                player.settle(1)
            }
            CountedDecoders.asked(REELS)
        }
    }

    /** The tier under which it was drawn. */
    private fun touchAnObject(
        scene: FakeScene3d,
        plain: Boolean,
        label: String,
    ): DeviceTier? {
        val app = RuntimeEnvironment.getApplication() as FilmApp
        var tier: DeviceTier? = null
        Robolectric.buildActivity(ComponentActivity::class.java, startedPlain(plain)).setup().use { owner ->
            val host = RootHost(app.graph, CoroutineScope(SupervisorJob() + app.tasks.dispatchers.main), null)
            host.start(null)
            host.forceTier(DeviceTier.STANDARD.name)
            val image = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).asImageBitmap()
            val stills =
                listOf("front", "back").map { ObjectStill(AssetId(it), image, PictureMetadata(it, emptyList())) }
            val pin = ObjectPin(ObjectDescription("Object", "Box"), ModelRef(AssetId("box")), stills, scene)
            owner.get().setContent {
                PhoneFeedback(host) {
                    VariantTools(host) {
                        tier = LocalDeviceTier.current
                        StudioTheme { ObjectViewer({ pin }) }
                    }
                }
            }
            touch(owner.get().window.decorView, label)
            host.destroy(finishing = true)
        }
        return tier
    }

    private fun touch(
        root: View,
        label: String,
    ) {
        repeat(LONG_ENOUGH) {
            Thread.sleep(1)
            frames.step()
            val open = root.sliceNodes().firstOrNull { label in it.labels() }?.action() ?: return@repeat
            assertTrue(open())
            repeat(OPENING) { frames.step() }
            return
        }
        fail("$label never came")
    }

    private companion object {
        const val REELS = "reels"
        const val LONG_ENOUGH = 400
        const val SIDE = 64
    }
}

/** What `--ez studio.debug.plain true` on the command line gives to the app. */
internal fun startedPlain(plain: Boolean) = Intent().putExtra("studio.debug.plain", plain)
