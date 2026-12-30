package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.toEdges
import studio.ui.phone.lock.LOCK_DIM
import studio.ui.phone.scene.SceneBackdrop
import studio.ui.phone.scene.SceneText
import studio.ui.phone.scene.SceneUi
import studio.ui.phone.scene.sceneLayer

private const val WHOLE = 1f
private const val READING = 0.4f
private const val TOP = 0f
private val TOP_EDGES = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
private const val BEYOND = 2

@Composable
internal fun sceneWallpaper(image: () -> ImageBitmap?) {
    wallpaper(image, phoneWallpaperPalette(Color.Black.copy(alpha = LOCK_DIM)), WallpaperLayer.Surround)
}

@Composable
internal fun PhoneInstallation.installedScene(sheet: Boolean) {
    val advance = title.lexicon[LexKeys.SCENE_ADVANCE] ?: Lexicons.defaults.text(LexKeys.SCENE_ADVANCE)
    session.sceneLayer({ title.places[it.value] }) { visible, hurry ->
        val room = roomAt(owner.state.value)
        if (room == null) {
            installedScene(visible, advance, sheet, hurry)
        } else {
            Box(Modifier.fillMaxWidth().fillMaxHeight(if (sheet) READING else WHOLE)) { room.Scene(sheet, hurry) }
        }
    }
}

/** Keep the still fixed when the sheet arrives. Only the region containing the last beat changes size. */
@Composable
internal fun installedScene(
    scene: SceneUi,
    advance: String,
    sheet: Boolean,
    hurry: () -> Unit,
) {
    val style =
        SceneText(
            Studio.type.header.copy(color = Color.White),
            Studio.type.body.copy(color = Color.White),
            advance,
            heightFraction = if (sheet) READING else WHOLE,
        )
    val backdrop =
        SceneBackdrop {
            // Continue the sheet's scrim behind the text, so the words retain their full contrast.
            if (sheet) {
                val top = Modifier.fillMaxWidth().fillMaxHeight(READING).toEdges(TOP_EDGES)
                Box(top.background(Studio.colors.scrim))
            }
        }
    sceneLayer(scene, style, backdrop, hurry) { Icon(Icons.Pin, null, tint = Color.White) }
}

/** The sheet dims its own part of the page and the bar below. The part with the text has its scrim already. */
private val belowText =
    object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ) = Outline.Rectangle(Rect(-size.width, TOP, size.width * BEYOND, size.height * BEYOND))
    }

/** A long set of answers scrolls inside the sheet instead of taking over the last narrated beat. */
@Composable
internal fun sceneQuestion(
    sheet: BottomSheet,
    dismiss: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Spacer(
            Modifier.fillMaxWidth().fillMaxHeight(READING).pointerInput(sheet) {
                detectTapGestures { if (!sheet.required) dismiss() }
            },
        )
        OverlayHost(sheet, dismiss, Modifier.clip(belowText)) {}
    }
}
