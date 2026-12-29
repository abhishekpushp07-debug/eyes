package studio.apps.files.doc

import studio.apps.files.clip.ClipFile
import studio.apps.files.scan.LineTarget
import studio.kernel.AssetId

// Keep the resolved source line as the citation. Clip-relative time is independent of story time.
internal class ClipRow(
    val source: LineTarget,
    private val file: ClipFile,
    private val atMs: Long,
) {
    fun open(route: (AssetId, Int) -> Unit): Boolean = file.openAt(atMs, route)
}
