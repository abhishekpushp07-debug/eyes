package studio.apps.files.paper

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSize
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LocalPaperPictures
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware
import java.io.File

/** A pad and a slip of the fixture, taken off the screen. */
@Suppress("MagicNumber") // Where the fixture put its secrets, and a lamp held by nobody.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftedPaperShotsTest {
    @Test
    fun underALowLamp() {
        val stills = PaperLight.entries.associateWith { AssetId("pad-${it.name.lowercase()}") }
        val number = PaperDent("number", "No 3864", PaperBox(0.1475, 0.2987, 0.5258, 0.15))
        val pad = paper("pad", "Pad", relief = PaperRelief(AssetId("pad-heights"), stills, listOf(number)))
        shot("low-lamp", dark = true) { LiftedPaper(pad, LampState(Offset(-0.8f, 0f))) { } }
    }

    @Test
    fun heldToTheLight() {
        val wheel = PaperBox(0.5333, 0.6467, 0.3658, 0.2927)
        val layer =
            PaperLayer(
                "wheel",
                PaperLayer.Kind.WATERMARK,
                AssetId("slip-wheel"),
                "a wheel with six spokes",
                wheel,
                0,
                50,
            )
        val slip = paper("slip", "Receipt", layers = PaperLayers(listOf(layer)))
        shot("held-to-light", dark = false) { LiftedPaper(slip, behind = 70) { } }
    }

    private fun shot(
        name: String,
        dark: Boolean,
        content: @Composable () -> Unit,
    ) = Shot.captureHardware("files-lifted-$name", ShotConfig.PhoneSmall.copy(dark = dark)) {
        CompositionLocalProvider(
            LocalStudioLexicon provides Words.of("en"),
            LocalPaperPictures provides { picture(it) },
        ) { StudioTheme(dark = dark, reduceMotion = true, content = content) }
    }

    private fun paper(
        file: String,
        name: String,
        relief: PaperRelief? = null,
        layers: PaperLayers? = null,
    ) = PaperInHand(name, PaperSize(120, 150), relief, layers) { modifier ->
        picture(file)?.let { Image(it, null, modifier, contentScale = ContentScale.FillBounds) }
    }

    private fun picture(name: String): ImageBitmap? =
        BitmapFactory.decodeFile(File("../../titles/_fixtures/p59/assets/img/e1/$name.webp").path)?.asImageBitmap()
}
