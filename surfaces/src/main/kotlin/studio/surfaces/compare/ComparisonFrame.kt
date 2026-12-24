package studio.surfaces.compare

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import studio.engine.query.ArgumentView
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.CompareDescriptions
import studio.ui.kit.Studio

/** Selection and viewport belong to this question. A description places a ring, just as a tap does. */
@Stable
internal class ComparisonFrame(
    view: ArgumentView,
    earlier: ImageBitmap,
    later: ImageBitmap,
) {
    private val tapped = view.fields.label("tapOn")
    private val spots = view.images[tapped]?.places().orEmpty()
    private val first = view.images[view.fields.label("earlier")]
    private val last = view.images[view.fields.label("later")]
    var elsewhere = false
        private set
    private val answer =
        CompareAnswer(tapped) { asset, point ->
            if (elsewhere) {
                null
            } else {
                spots.firstOrNull { it.contains(point) }?.let { Target.Hotspot(AssetId(asset), it.id) }
            }
        }
    val ring = answer.selection
    val pose = mutableStateOf(SharedTransform(NORMAL, ImagePoint(ORIGIN, ORIGIN)))
    val images = CompareImages(earlier, later, pose, ring)
    var narration by mutableStateOf<String?>(null)
    var miss by mutableIntStateOf(NONE)
    var showList by mutableStateOf(false)

    fun tap(at: ImagePoint) {
        elsewhere = false
        answer.place(at, pose.value)
    }

    fun restore(
        point: ImagePoint,
        other: Boolean,
    ): Boolean {
        if (point.x !in ORIGIN..NORMAL || point.y !in ORIGIN..NORMAL) return false
        if (other && point != ImagePoint(ORIGIN, ORIGIN)) return false
        elsewhere = other
        answer.select(point)
        return true
    }

    fun confirm(
        point: ImagePoint,
        onMiss: () -> Int,
        submit: (Target) -> Unit,
    ) {
        answer.confirm(point, submit) { miss = onMiss() }
    }

    private fun earlier(lex: Lexicon): String =
        first?.label("taken").orEmpty().ifBlank {
            lex.text(LexKeys.COMPARE_EARLIER)
        }

    private fun later(lex: Lexicon): String = last?.label("taken").orEmpty().ifBlank { lex.text(LexKeys.COMPARE_LATER) }

    fun labels(lex: Lexicon): CompareLabels {
        val left = earlier(lex)
        val both = left + lex.text(LexKeys.MEDIA_SEPARATOR) + later(lex)
        return CompareLabels(lex.text(LexKeys.COMPARE_DIVIDER), lex.text(LexKeys.COMPARE_HOLD), left, both)
    }

    fun accessibility(lex: Lexicon): List<CustomAccessibilityAction> {
        val options =
            CompareDescriptions(
                first?.label("alt").orEmpty().ifBlank { earlier(lex) },
                last?.label("alt").orEmpty().ifBlank { later(lex) },
                spots.map { it to it.label },
                lex.text(LexKeys.COMPARE_ELSEWHERE),
            ) { place ->
                elsewhere = place == null
                answer.select(place?.center ?: ImagePoint(ORIGIN, ORIGIN))
            }
        return listOf(
            CustomAccessibilityAction(lex.text(LexKeys.COMPARE_DESCRIBE_EARLIER)) {
                narration = options.earlier
                true
            },
            CustomAccessibilityAction(lex.text(LexKeys.COMPARE_DESCRIBE_LATER)) {
                narration = options.later
                true
            },
        ) +
            options.choices.map { action ->
                CustomAccessibilityAction(action.label) {
                    action.activate()
                    true
                }
            }
    }

    private companion object {
        const val NORMAL = 1f
        const val ORIGIN = 0f
        const val NONE = 0
    }
}

@Composable
internal fun ComparisonFrame.pictures(style: TextStyle) {
    val lex = Studio.lexicon
    val labels = remember(this, lex) { labels(lex) }
    val actions = remember(this, lex) { accessibility(lex) }
    val frame = Modifier.semantics { customActions = actions }
    images.zoomableComparison(labels, style, ::tap, frame)
    BasicText(labels.showingBoth, style = style)
}
