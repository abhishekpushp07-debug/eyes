@file:OptIn(InternalComposeUiApi::class)

package studio.ui.testkit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.scene.ComposeScene
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import studio.ui.kit.tokens.Dimens
import java.io.File
import kotlin.math.roundToInt

/** Same calls as the real rule. It draws and keeps the picture; it never compares with a golden, whose letters are Android's. */
public object Shot {
    private val folder = File(checkNotNull(System.getProperty("desk.shots")))
    private val density = System.getProperty("desk.density").toFloat()
    private val drawn = mutableMapOf<String, MutableList<Image>>()

    public fun capture(name: String, config: ShotConfig = ShotConfig.PhoneTall, content: @Composable () -> Unit) {
        captureFile(name, config, content = content)
    }

    public fun capturePressed(name: String, config: ShotConfig, content: @Composable (MutableInteractionSource) -> Unit) {
        val source = MutableInteractionSource()
        captureFile(name, config, press = source) { content(source) }
    }

    internal fun captureFile(
        name: String,
        config: ShotConfig,
        audit: Boolean = false,
        press: MutableInteractionSource? = null,
        content: @Composable () -> Unit,
    ): File {
        val pages = mutableSetOf<SemanticsOwner>()
        val size = IntSize((config.widthDp * density).toInt(), (config.heightDp * density).toInt())
        val surface = Surface.makeRasterN32Premul(size.width, size.height)
        val scene = CanvasLayersComposeScene(density = Density(density, config.fontScale), size = size, platformContext = Listening(pages))
        try {
            scene.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides Awake()) {
                    // A phone's window asks its page for exactly its own size.
                    Box(Modifier.fillMaxSize(), propagateMinConstraints = true) { content() }
                }
            }
            // Like the real rule: everything that is due now, and no time passes.
            repeat(SETTLE) { scene.draw(surface, config.dark, 0) }
            if (audit) pages.forEach { it.unmergedRootSemanticsNode.checkLayout((Dimens.minTouchTarget.value * density).roundToInt()) }
            press?.tryEmit(PressInteraction.Press(Offset.Zero))
            scene.draw(surface, config.dark, if (press == null) 0 else FRAME)
        } finally {
            scene.close()
        }
        val picture = surface.makeImageSnapshot()
        val file = save(picture, "$name-w${config.widthDp}dp-h${config.heightDp}dp-${if (config.dark) "night" else "notnight"}-${config.fontScale}")
        // One sheet per name, so that a look at one picture shows them all.
        save(sheet(drawn.getOrPut(name) { mutableListOf() }.also { it += picture }), "sheets/$name")
        return file
    }

    private fun ComposeScene.draw(surface: Surface, dark: Boolean, nanos: Long) {
        surface.canvas.clear(if (dark) BLACK else WHITE)
        render(surface.canvas.asComposeCanvas(), nanos)
    }

    private fun sheet(pictures: List<Image>): Image {
        val sheet = Surface.makeRasterN32Premul(pictures.sumOf { it.width + GAP } - GAP, pictures.maxOf { it.height })
        var x = 0
        for (picture in pictures) {
            sheet.canvas.drawImage(picture, x.toFloat(), 0f)
            x += picture.width + GAP
        }
        return sheet.makeImageSnapshot()
    }

    private fun save(image: Image, name: String): File {
        File(folder, "sheets").mkdirs()
        return File(folder, "$name.png").apply { writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes) }
    }

    private const val SETTLE = 3
    private const val FRAME = 16_666_667L
    private const val GAP = 16
    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = -1
}

public fun Shot.captureHardware(name: String, config: ShotConfig, content: @Composable () -> Unit): Unit = capture(name, config, content)

private class Listening(private val pages: MutableSet<SemanticsOwner>) : PlatformContext by PlatformContext.Empty {
    override val semanticsOwnerListener =
        object : PlatformContext.SemanticsOwnerListener {
            override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) { pages += semanticsOwner }
            override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) { pages -= semanticsOwner }
            override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit
            override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit
        }
}

private class Awake : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}
