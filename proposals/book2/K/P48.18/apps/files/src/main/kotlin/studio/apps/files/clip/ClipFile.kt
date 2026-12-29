package studio.apps.files.clip

import studio.apps.files.doc.DetailAttempt
import studio.apps.files.doc.DetailTarget
import studio.kernel.AssetId
import studio.script.model.ir.FileId

// One immutable projection per visible file. The directory entry and video can have different IDs.
internal class ClipFile(
    file: FileId,
    val name: String,
    val poster: AssetId,
    private val clip: AssetId,
    val frames: Int,
    val fps: Int,
    val made: String?,
    val sent: String?,
    val device: String?,
) {
    init {
        require(file.isNotBlank() && name.isNotBlank())
        require(fps in 1..1000 && frames in 1..90 * fps)
    }

    val durationMs: Long = (frames * 1000L + fps - 1) / fps
    private val panel = DetailTarget(file)

    // Supply a live resolver scoped to the open panel and current attempt, including at confirmation.
    fun answer(current: (DetailTarget) -> DetailAttempt?): (() -> Boolean)? =
        current(panel)?.action(panel, current)

    fun open(route: (AssetId, Int) -> Unit) = route(clip, 0)

    fun openAt(ms: Long, route: (AssetId, Int) -> Unit): Boolean {
        if (ms !in 0 until durationMs) return false
        route(clip, (ms * fps / 1000).toInt())
        return true
    }
}
