package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.view.View
import studio.kernel.Hash
import java.io.File

/** The contact sheet only sees a completed run. Checkpoint names never contain story text. */
internal class EpisodePictures {
    private val required = setOf("lock", "conversation", "proof", "tool", "day", "ending")
    private val names = mutableMapOf<String, String>()
    private val folder = File("build/reports/episode-one").apply { mkdirs() }
    private val manifest = File(folder, "complete.txt")

    init {
        check(!manifest.exists() || manifest.delete())
    }

    fun observe(
        stage: String,
        root: View,
        dark: Boolean,
    ) {
        if (stage !in required || stage in names) return
        check(root.isShown && root.width > EMPTY && root.height > EMPTY)
        val theme = if (dark) "night" else "notnight"
        val name = "$stage-w${root.width}dp-h${root.height}dp-$theme-1.0.png"
        val picture =
            object : Picture() {
                override fun getWidth() = root.width

                override fun getHeight() = root.height

                override fun requiresHardwareAcceleration() = true

                override fun draw(canvas: Canvas) {
                    check(canvas.isHardwareAccelerated)
                    root.draw(canvas)
                }
            }
        val frame = Bitmap.createBitmap(picture, root.width, root.height, Bitmap.Config.ARGB_8888)
        try {
            File(folder, name).outputStream().use { check(frame.compress(Bitmap.CompressFormat.PNG, QUALITY, it)) }
        } finally {
            frame.recycle()
        }
        names[stage] = name
    }

    fun finish() {
        check(names.keys == required) { "Missing captures ${required - names.keys}" }
        for (file in names.values) {
            val hash = Hash.sha256(File(folder, file).readBytes())
            System.out.appendLine("episodePicture=$file sha256=${hash.hex}")
        }
        manifest.writeText(names.values.joinToString("\n", postfix = "\n"))
    }

    private companion object {
        const val QUALITY = 100
        const val EMPTY = 0
    }
}
