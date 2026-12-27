package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.view.View
import studio.kernel.ContentHash
import studio.kernel.Hash
import java.io.ByteArrayOutputStream
import java.io.File

/** The contact sheet only sees a completed run. Checkpoint names never contain story text. */
internal class EpisodePictures(
    private val folder: File = File("build/reports/episode-one"),
    private val report: Appendable = System.out,
) {
    private data class Capture(
        val file: File,
        val hash: ContentHash,
    )

    private val required = setOf("lock", "conversation", "proof", "tool", "day", "ending")
    private val captures = mutableMapOf<String, Capture>()
    private val manifest = File(folder, "complete.txt")
    private val revision = System.getProperty("studio.captureRevision")

    init {
        check(folder.isDirectory || folder.mkdirs())
        check(!manifest.exists() || manifest.delete())
    }

    fun observe(
        stage: String,
        root: View,
        dark: Boolean,
    ) {
        if (stage !in required || stage in captures) return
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
        val encoded = ByteArrayOutputStream()
        val frame = Bitmap.createBitmap(picture, root.width, root.height, Bitmap.Config.ARGB_8888)
        try {
            check(frame.compress(Bitmap.CompressFormat.PNG, QUALITY, encoded))
        } finally {
            frame.recycle()
        }
        val bytes = encoded.toByteArray()
        val file = File(folder, name)
        file.writeBytes(bytes)
        captures[stage] = Capture(file, Hash.sha256(bytes))
    }

    fun finish() {
        check(captures.keys == required) { "Missing captures ${required - captures.keys}" }
        check(revision == null || revision.matches(Regex("[0-9a-f]{40}")))
        for ((file, hash) in captures.values) {
            check(Hash.sha256(file.readBytes()) == hash) { "Capture changed: ${file.name}" }
        }
        for ((file, hash) in captures.values) {
            report.appendLine("episodePicture=${file.name} sha256=${hash.hex}")
        }
        if (revision != null) report.appendLine("episodePictureRevision=$revision")
        manifest.writeText(captures.values.joinToString("\n", postfix = "\n") { it.file.name })
    }

    private companion object {
        const val QUALITY = 100
        const val EMPTY = 0
    }
}
