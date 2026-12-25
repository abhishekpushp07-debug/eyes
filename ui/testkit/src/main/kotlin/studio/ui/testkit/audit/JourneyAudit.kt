package studio.ui.testkit.audit

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import studio.ui.kit.tokens.ColorTokens

/** Inspect a mounted window before the driver acts. Never retain its text or a view. */
public class JourneyAudit(
    private val critical: Set<String>,
    private val fontScale: Float,
) {
    private val issues = mutableListOf<String>()
    private val seen = mutableSetOf<String>()
    private var screens = ZERO
    private var nodes = ZERO
    private var pairs = ZERO

    public fun observe(
        stage: String,
        root: View,
        dark: Boolean,
    ) {
        val windows = root.owners()
        check(windows.isNotEmpty()) { "No mounted window at $stage" }
        val scale = root.resources.configuration.fontScale
        check(scale == fontScale)
        val frames =
            windows.map { owner ->
                owner.measureAndLayoutForTest()
                AuditScreen(
                    stage,
                    dark,
                    scale,
                    owner.readNodes(root.resources.displayMetrics.density, stage in critical),
                )
            }
        val result = A11yAudit.inspect(frames, emptySet())
        if (stage in critical && frames.none { frame -> frame.nodes.any { it.lines.isNotEmpty() } }) {
            issues += "missing measured text at $stage"
        }
        seen += stage
        screens++
        nodes += result.nodes
        issues += result.issues
    }

    public fun verify(tokens: Map<String, String>) {
        for (key in critical - seen) issues += "missing $key"
        for (palette in listOf(ColorTokens.Dark, ColorTokens.Light)) {
            checkPairs(palette)
            if (tokens.isNotEmpty()) checkPairs(palette.withOverrides(tokens).value)
        }
        System.out.appendLine(
            "scale=$fontScale screens=$screens nodes=$nodes contrastPairs=$pairs issues=${issues.size}",
        )
        check(issues.isEmpty()) { issues.distinct().joinToString("\n") }
    }

    private fun checkPairs(colors: ColorTokens) =
        with(colors) {
            val backgrounds = listOf(surface0, surface1, surface2, surface3, pill, bubbleIn, bubbleOut)
            val text =
                listOf(
                    onSurfaceHigh,
                    onSurfaceMedium,
                    onSurfaceLow,
                    accent,
                    link,
                    pin,
                    danger,
                    proofRight,
                    proofPartial,
                    proofWrong,
                )
            val combinations =
                backgrounds.flatMap { background -> text.map { it to background } } +
                    listOf(onAccent to accent, onBubbleIn to bubbleIn, onBubbleOut to bubbleOut, onPaper to paper)
            for ((foreground, background) in combinations) {
                pairs++
                if (!TextInk(foreground.toArgb(), background.toArgb(), false).sufficient()) {
                    issues +=
                        "contrast pair $pairs"
                }
            }
        }
}

private fun View.owners(): List<RootForTest> =
    when {
        !isShown -> emptyList()
        this is RootForTest -> listOf(this)
        this is ViewGroup -> (ZERO until childCount).flatMap { getChildAt(it).owners() }
        else -> emptyList()
    }

private fun RootForTest.readNodes(
    density: Float,
    layoutCheck: Boolean,
): List<AuditNode> =
    buildList {
        for (node in semanticsOwner.getAllSemanticsNodes(true).filter { it.visible() }) {
            val controls = node.controls()
            if (controls.actionable) {
                add(AuditNode("control${node.id}", node.touchBoundsInRoot.dp(density), controls, null, false))
            }
        }
        val visible = semanticsOwner.getAllSemanticsNodes(false).filter { it.visible() }
        val pane = visible.lastOrNull { SemanticsProperties.PaneTitle in it.config }
        for (node in visible) {
            val role = node.config.getOrNull(SemanticsProperties.Role)
            if (role == Role.Image) {
                val image = ContentSemantics(node.description(), false, ImageRole.Content)
                add(AuditNode("image${node.id}", node.boundsInRoot.dp(density), image, null, false))
            }
            if (layoutCheck) addAll(node.textLines(pane, density))
        }
    }

private fun SemanticsNode.textLines(
    pane: SemanticsNode?,
    density: Float,
): List<AuditNode> {
    if (pane != null && generateSequence(this) { it.parent }.none { it.id == pane.id }) return emptyList()
    val read = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return emptyList()
    val layouts = mutableListOf<TextLayoutResult>()
    return if (read(layouts)) layouts.map { measured(it, density) } else emptyList()
}

private fun SemanticsNode.visible(): Boolean =
    !boundsInRoot.isEmpty && computeEffectiveAlpha() > ZERO_FLOAT &&
        SemanticsProperties.HideFromAccessibility !in config &&
        generateSequence(parent) { it.parent }.none { it.config.isClearingSemantics && it.config.none() }

private fun SemanticsNode.controls(): ContentSemantics {
    val click = config.getOrNull(SemanticsActions.OnClick)
    val hold = config.getOrNull(SemanticsActions.OnLongClick)
    val custom = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
    val actionable =
        click != null || hold != null || custom.isNotEmpty() ||
            SemanticsActions.SetText in config || SemanticsActions.SetProgress in config
    val labels =
        listOfNotNull(description(), click?.label, hold?.label, config.getOrNull(SemanticsProperties.HintText)) +
            config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + custom.map { it.label }
    return ContentSemantics(labels.firstOrNull { it.isNotBlank() }, actionable, ImageRole.None)
}

private fun SemanticsNode.description() =
    config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull { it.isNotBlank() }

private fun SemanticsNode.measured(
    layout: TextLayoutResult,
    density: Float,
): AuditNode {
    val lines =
        (ZERO until layout.lineCount).mapNotNull { line ->
            val spare = layout.multiParagraph.width - layout.size.width
            val ink = layout.getLineRight(line) - layout.getLineLeft(line)
            val gap = layout.multiParagraph.width - ink
            val offset = if (gap > ZERO_FLOAT) layout.getLineLeft(line) / gap * spare else ZERO_FLOAT
            val rect =
                Rect(
                    layout.getLineLeft(line) - offset,
                    layout.getLineTop(line),
                    layout.getLineRight(line) - offset,
                    layout.getLineBottom(line),
                ).translate(positionInRoot).intersect(boundsInRoot)
            if (rect.isEmpty) null else rect.dp(density)
        }
    return AuditNode(
        "text$id",
        boundsInRoot.dp(density),
        ContentSemantics(null, false, ImageRole.None, lines),
        null,
        layout.didOverflowHeight || (ZERO until layout.lineCount).any { layout.clipped(it) },
    )
}

private fun Rect.dp(density: Float) = Bounds(left / density, top / density, right / density, bottom / density)

// BasicText may report its full incoming width for a short line. Check the rendered line ends.
private fun TextLayoutResult.clipped(line: Int): Boolean =
    isLineEllipsized(line) || getLineRight(line) - getLineLeft(line) > size.width + ONE_PIXEL

private const val ONE_PIXEL = 1f

private const val ZERO = 0
private const val ZERO_FLOAT = 0f
