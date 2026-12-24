package studio.app

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.robolectric.shadows.ShadowDialog
import studio.apps.evidence.objectviewer.ObjectDescription
import studio.apps.evidence.objectviewer.ObjectPin
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ObjectViewer
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.PictureMetadata
import studio.surfaces.compare.comparePictures
import studio.ui.phone.media.ZoomState

internal enum class Journey { TITLE, CONVERSATION, PHOTO, PICKER, TOOL, OBJECT, NOTEBOOK, SETTINGS, END, SWITCH }

@Composable
internal fun Journey.extra(
    host: RootHost,
    session: TitleSession,
    bitmap: ImageBitmap,
    watched: Watched,
) {
    when (this) {
        Journey.PHOTO -> {
            val state = remember { ZoomState(IntSize(bitmap.width, bitmap.height), IntSize(WIDTH, HEIGHT)) }
            remember(state) { state.doubleTap(Offset.Zero) }
            watched.add("zoom", state)
            Image(
                bitmap,
                "Sample",
                Modifier.graphicsLayer {
                    scaleX = state.layer.scale
                    scaleY = state.layer.scale
                },
            )
        }

        Journey.PICKER -> {
            val picker =
                remember {
                    val pins = listOf(ProofPin("sample", "Sample", "Photo"))
                    ProofPicker(pins, emptySet(), emptyList(), { session.state.value.lastRejection == null }) {}
                }
            watched.add("picker", picker)
            picker.Layer(true, {}, {}) {}
        }

        Journey.TOOL -> {
            comparePictures("Compare") { bitmap to bitmap }
        }

        Journey.OBJECT -> {
            val item = remember { sample(session, bitmap) }
            watched.add("pin", item)
            ObjectViewer({ item }, enabled = false)
        }

        Journey.SETTINGS -> {
            Library(host) {}
        }

        else -> {
            return
        }
    }
}

private fun sample(
    session: TitleSession,
    image: ImageBitmap,
): ObjectPin {
    val stills =
        listOf("front", "back").map { name ->
            ObjectStill(AssetId(name), image, PictureMetadata(name, emptyList()))
        }
    return ObjectPin(ObjectDescription("Object", "Box"), ModelRef(AssetId("box")), stills, FakeScene3d(), session)
}

internal fun Journey.exercise(
    activity: ComponentActivity,
    session: TitleSession,
    frames: ActivityFrames,
) {
    check(session.state.value.lastRejection == null)
    if (this != Journey.OBJECT) return
    val roots = activity.window.decorView.roots()
    val control =
        roots.flatMap { it.semanticsOwner.getAllSemanticsNodes(true) }.single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == "Stills" }
        }
    check(control.config[SemanticsActions.OnClick].action?.invoke() == true)
    repeat(OPEN_FRAMES) { frames.step() }
    check(ShadowDialog.getLatestDialog()?.isShowing == true)
}

private fun View.roots(): List<RootForTest> =
    when (this) {
        is RootForTest -> listOf(this)
        is ViewGroup -> (START until childCount).flatMap { getChildAt(it).roots() }
        else -> emptyList()
    }

private const val WIDTH = 320
private const val HEIGHT = 480
private const val START = 0
private const val OPEN_FRAMES = 25
