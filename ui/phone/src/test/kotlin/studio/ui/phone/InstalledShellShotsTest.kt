// These are the work order's fixed frame times, viewport sizes and presentation points.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.PhoneFrame
import studio.ui.phone.scene.narrationCard
import studio.ui.phone.scene.playerActionLine
import studio.ui.phone.shell.GhostKeys
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.WindowMotion
import studio.ui.phone.shell.ghostKeyboard
import studio.ui.phone.shell.sceneWallpaper
import studio.ui.phone.shell.storyFrame
import studio.ui.phone.shell.windowLayer
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InstalledShellShotsTest {
    private val small = ShotConfig.PhoneSmall
    private val tall = ShotConfig.PhoneTall
    private val fold = ShotConfig.FoldOpen
    private val tablet = ShotConfig(1280, 800)
    private val shell = ShellGallery

    @Test
    fun wholePhoneUsesEveryCombinationOfSixDestinationsAndThreeWindows() {
        val configs = listOf(tall, tall.copy(dark = true), small.copy(fontScale = ShotConfig.LARGE_FONT))
        for (config in configs) {
            for (page in GalleryPage.entries) {
                phone("page-${page.name}", config, page, camera = page == GalleryPage.HOME && config == tall) {
                    shell.page(page)
                }
            }
        }
    }

    @Test
    fun largeScreenBounds() {
        for (config in listOf(fold, tablet)) {
            for (page in listOf(GalleryPage.HOME, GalleryPage.SHADE, GalleryPage.SCENE)) {
                phone("large-${page.name}", config, page) { shell.page(page) }
            }
        }
    }

    @Test
    fun bothManifestLaunchersAndBothClockExtremes() {
        for (dark in listOf(false, true)) {
            for (base in listOf(tall, small)) {
                val config = base.copy(dark = dark)
                phone("home-primary", config) { shell.page(GalleryPage.HOME) }
                phone("home-mini", config) { shell.page(GalleryPage.HOME, shell.mini) }
            }
            frame("clocks", small.copy(dark = dark)) {
                Column {
                    for (late in listOf(false, true)) {
                        shell.clock(late)
                        shell.clock(late, 3)
                    }
                }
            }
        }
    }

    @Test
    fun scenePrefixesAndGrantedPin() {
        for (count in listOf(1, 3, Int.MAX_VALUE)) {
            frame("scene-$count") {
                sceneWallpaper { null }
                shell.scene(count)
            }
        }
        frame("scene-pin") {
            sceneWallpaper { null }
            shell.scene(pin = true)
        }
    }

    @Test
    fun messagesAndPrompts() {
        val four = listOf("Dusk.", "The door is open.", "A light flickers.", "Someone steps in.")
        frame("narration") {
            val colors = Studio.colors
            val text = Studio.type.body.copy(color = colors.onSurfaceHigh)
            Column(Modifier.padding(vertical = 16.dp)) {
                for (beats in listOf(four.take(1), four.take(2), four, listOf("“Did you hear that?”"))) {
                    narrationCard(beats.toPersistentList(), text, colors.surface1, colors.onSurfaceLow)
                }
                playerActionLine("You close the door.", text)
            }
        }
        frame("prompt-actions") { shell.prompt(long = false) }
        frame("prompt-permission", small.copy(fontScale = ShotConfig.LARGE_FONT)) { shell.prompt() }
    }

    @Test
    fun shadePositions() {
        frame("shade-empty") { shell.shade(empty = true) }
        frame("shade-open") { shell.shade() }
        frame("shade-half") {
            shell.page(GalleryPage.HOME)
            shell.shade(0.5f)
        }
    }

    @Test
    fun keyboardHighlightAndCustomSpace() {
        frame("keys") {
            val colors = Studio.colors
            val keys =
                GhostKeys(
                    "Space",
                    colors.surface2,
                    GhostKeys.Highlight(colors.accent, colors.onAccent),
                    colors.onSurfaceHigh,
                    false,
                )
            Column {
                ghostKeyboard(keys) { null }
                ghostKeyboard(keys) { 'h' }
                ghostKeyboard(keys.copy(label = "Blank")) { ' ' }
            }
        }
    }

    @Test
    fun wallpaperSurfacesAndMissingImage() {
        val bitmap = ImageBitmap(96, 96)
        val paint = Paint()
        val canvas = Canvas(bitmap)
        paint.color = Color(0xff284646)
        canvas.drawRect(Rect(0f, 0f, 96f, 96f), paint)
        paint.color = Color(0xff42756b)
        canvas.drawCircle(
            androidx.compose.ui.geometry
                .Offset(55f, 41f),
            24f,
            paint,
        )
        for (config in listOf(small, fold)) {
            for (layer in listOf(WallpaperLayer.Home, WallpaperLayer.Locked)) {
                frame("wall-gradient-$layer", config) { shell.backdrop(null, layer) }
                frame("wall-image-$layer", config, bitmap) { shell.backdrop(bitmap, layer) }
            }
        }
    }

    @Test
    fun interruptionSafeSpringAtFixedTimes() {
        for (open in listOf(false, true)) {
            for (ms in listOf(0L, 32L, 64L, 80L, 112L, 144L, 160L, 200L, 248L, 280L, 320L)) {
                frame("spring-$open-$ms") {
                    val layout = shell.launcher(shell.mini)
                    val messages =
                        shell.mini.manifest.apps
                            .single { it.kind == "messages" }
                    val tile = (layout.grid + layout.dock).flatten().single { it.first.id == messages.id }.second
                    shell.home(layout)
                    val motion = Studio.motion.appOpen.spec
                    val animation =
                        TargetBasedAnimation(motion, Float.VectorConverter, if (open) 0f else 1f, if (open) 1f else 0f)
                    val icon = { tile.bounds }
                    windowLayer(WindowMotion(icon, motion, false), { animation.getValueFromNanos(ms * 1_000_000L) }) {
                        shell.app()
                    }
                }
            }
        }
    }

    private fun phone(
        name: String,
        config: ShotConfig,
        page: GalleryPage = GalleryPage.HOME,
        camera: Boolean = false,
        render: @Composable () -> Unit,
    ) {
        Shot.capture("shell-$name", config) {
            StudioTheme(dark = config.dark) {
                storyFrame(
                    backdrop = { shell.backdrop() },
                    underlay = { if (page == GalleryPage.SCENE) sceneWallpaper { null } },
                    content = render,
                )
                phoneInsets(camera)
            }
        }
    }

    private fun frame(
        name: String,
        config: ShotConfig = tall,
        wallpaper: ImageBitmap? = null,
        render: @Composable () -> Unit,
    ) {
        Shot.capture("shell-$name", config) {
            StudioTheme(dark = config.dark) {
                PhoneFrame(wallpaper = { shell.backdrop(wallpaper) }) {
                    Box(
                        Modifier.fillMaxSize().background(Studio.colors.surface0),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        render()
                    }
                }
            }
        }
    }
}
