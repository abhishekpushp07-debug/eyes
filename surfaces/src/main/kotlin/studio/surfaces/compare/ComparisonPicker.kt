package studio.surfaces.compare

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.ArgumentFile
import studio.engine.query.ArgumentView
import studio.script.model.LexKeys
import studio.script.model.ir.FileContent
import studio.script.model.ir.Target
import studio.ui.kit.Studio

internal data class ComparisonItem(
    val target: Target,
    val kind: String,
    val title: String,
    val text: String,
    private val source: ArgumentFile? = null,
) {
    val image: String? get() = (source?.file?.source as? FileContent.Image)?.id?.value
    val template: String? get() = source?.template

    fun label(): PickLabel {
        val key =
            when (target) {
                is Target.Pin -> "pin:${target.id.value}"
                is Target.File -> "file:${target.id.value}"
                else -> error("Comparison pickers accept only files or pins")
            }
        return PickLabel(key, title)
    }

    fun matches(reference: String): Boolean =
        when (target) {
            is Target.Pin -> reference == "pin(${target.id.value})"
            is Target.File -> reference == "file(${target.id.value})" || reference == target.id.value
            else -> false
        }
}

@Stable
internal class ComparisonSelection(
    candidates: List<ComparisonItem>,
    reference: String,
    kinds: Set<String>,
) {
    val left = candidates.singleOrNull { it.matches(reference) }
    val picker =
        ComparePick(candidates.filterNot { it === left }, kinds) {
            if (it.target is Target.File && "file" in kinds) "file" else it.kind
        }
}

internal fun ArgumentView.selection(files: List<ArgumentFile>): ComparisonSelection {
    val kinds = (fields["kinds"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }.toSet()
    val candidates =
        evidence.mapNotNull { (target, title) ->
            if (target is Target.Pin) ComparisonItem(target, "pin", title, "") else null
        } + files.map { it.item() }
    return ComparisonSelection(candidates, fields.label("reference"), kinds)
}

private fun ArgumentFile.item(): ComparisonItem {
    val source = file.source
    val kind =
        when (source) {
            is FileContent.Document -> "document"
            is FileContent.Log -> "log"
            is FileContent.Image -> "image"
            is FileContent.OldChat -> "old-chat"
        }
    val contents = passages.joinToString("\n") { it.second }
    return ComparisonItem(Target.File(file.id), kind, file.details.name, contents, this)
}

@Composable
internal fun comparisonPicker(
    selection: ComparisonSelection,
    question: String,
    picture: @Composable (String) -> ImageBitmap?,
    submit: (Target) -> Unit,
) {
    val left = selection.left ?: return
    val lex = Studio.lexicon
    val colors = Studio.colors
    val template = lex.text(LexKeys.COMPARE_TEMPLATE)
    val empty = lex.text(LexKeys.COMPARE_CHOOSE)
    Column(Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp)) {
        BasicText(question, style = Studio.type.header.copy(color = colors.onSurfaceHigh))
        comparePick(selection.picker, empty, ComparisonItem::label, { submit(it.target) }) { chosen ->
            if (chosen == null) {
                preview(left, picture)
            } else {
                val fields =
                    remember(left, chosen, template) {
                        pairedDetails(left.details(template), chosen.details(template))
                    }
                docPair(fields, lex.text(LexKeys.COMPARE_DETAILS), lex.text(LexKeys.COMPARE_SWAP)) { right ->
                    preview(if (right) chosen else left, picture)
                }
            }
        }
    }
}

private fun ComparisonItem.details(label: String): Map<String, String> = template?.let { mapOf(label to it) }.orEmpty()

@Composable
private fun preview(
    item: ComparisonItem,
    picture: @Composable (String) -> ImageBitmap?,
) {
    val colors = Studio.colors
    Column(Modifier.fillMaxWidth().background(colors.paper).padding(INSET.dp)) {
        BasicText(item.title, style = Studio.type.header.copy(color = colors.onPaper))
        item.image?.let { picture(it) }?.let { Image(it, item.title, Modifier.fillMaxWidth()) }
        if (item.text.isNotBlank()) BasicText(item.text, style = Studio.type.narration.copy(color = colors.onPaper))
    }
}

private const val INSET = 12
