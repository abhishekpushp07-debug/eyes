package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.kernel.Graphemes

@Immutable
internal data class DocCard(
    val fileName: String,
    val pages: Int,
    val kind: String,
    val typedPreview: String? = null,
) {
    val preview: List<String> get() =
        typedPreview
            ?.lineSequence()
            ?.take(PREVIEW_LINES)
            ?.toList()
            .orEmpty()

    /** The view measures in pixels. Limit this fallback by graphemes so it cannot split a joined emoji. */
    fun label(maxClusters: Int): String {
        if (maxClusters < ONE) return ""
        val count = Graphemes.count(fileName)
        if (count <= maxClusters) return fileName
        val available = maxClusters - ONE
        val suffix = fileName.substringAfterLast('.', "")
        val extension = if (suffix.isEmpty()) NONE else Graphemes.count(suffix) + ONE
        val right = maxOf(available / TWO, extension).coerceAtMost(available)
        val leftPart = Graphemes.take(fileName, available - right)
        val rightPart = fileName.drop(Graphemes.take(fileName, count - right).length)
        return "$leftPart…$rightPart"
    }

    fun open(
        viewer: ((DocCard) -> Unit)?,
        showSheet: (String) -> Unit,
    ) {
        if (viewer != null) viewer(this) else showSheet(fileName)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val PREVIEW_LINES = 2
    }
}
