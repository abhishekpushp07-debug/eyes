package studio.apps.files.doc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.ui.kit.Studio

private const val PREVIEW_LINES = 2

/** The attachment sheet receives an authorized excerpt, never a path or the remaining pages. */
@Composable
public fun TypedPagePreview(
    template: String,
    firstLines: String,
) {
    if (firstLines.isBlank()) return
    val page =
        remember(template, firstLines) {
            val excerpt = firstLines.lineSequence().take(PREVIEW_LINES).joinToString("\n")
            TypedPage(DocTemplates.resolve(template), listOf(excerpt))
        }
    typedPageView(page, Studio.colors.paper, Studio.colors.onPaper, excerpt = true)
}
