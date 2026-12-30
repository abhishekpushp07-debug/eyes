package studio.app.walk

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.view.View
import java.io.File

/** What stands on the glass now, colour by colour. */
internal fun View.photo(): Bitmap {
    val view = this
    val picture =
        object : Picture() {
            override fun getWidth() = view.width

            override fun getHeight() = view.height

            override fun requiresHardwareAcceleration() = true

            override fun draw(canvas: Canvas) = view.draw(canvas)
        }
    return Bitmap.createBitmap(picture, width, height, Bitmap.Config.ARGB_8888)
}

/** Pictures of a walk, for whoever reads a red one. Only where it was lost, or at every answer with `STUDIO_WALK=all`. */
internal class WalkCamera(
    private val folder: File,
    private val all: Boolean = System.getenv("STUDIO_WALK") == "all",
) {
    fun take(
        name: String,
        root: View,
        shown: List<Seen>,
    ) {
        if (!all && name !in ALWAYS) return
        val frame = root.photo()
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, FULL, it) }
        frame.recycle()
        // What a finger could have touched there. It stays on this computer, like the picture.
        File(folder, "$name.txt").writeText(
            shown.joinToString("\n") {
                "${it.can} ${it.role} ${it.words} ${it.actions} ${it.bounds}"
            },
        )
    }

    private companion object {
        val ALWAYS = setOf("lost", "parting")
        const val FULL = 100
    }
}
