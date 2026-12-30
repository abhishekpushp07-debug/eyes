package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import studio.app.SlicePlayer
import java.io.File

private const val BEST = 100

/** For the eye of whoever walks through the phase. No test stands on it. */
internal fun SlicePlayer.photo(
    name: String,
    phase: String = "hearing",
) {
    val view = root
    val picture =
        object : Picture() {
            override fun getWidth() = view.width

            override fun getHeight() = view.height

            override fun requiresHardwareAcceleration() = true

            override fun draw(canvas: Canvas) = view.draw(canvas)
        }
    val frame = Bitmap.createBitmap(picture, view.width, view.height, Bitmap.Config.ARGB_8888)
    val file = File("build/reports/$phase/$name.png").apply { parentFile?.mkdirs() }
    file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, BEST, it) }
    frame.recycle()
}
