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
import androidx.compose.ui.unit.toSize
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
    internal var reportTarget: (String) -> Unit = { System.out.appendLine(it) }
    internal var reportOverlap: (String) -> Unit = { System.out.appendLine(it) }

    public fun observe(
        stage: String,
        root: View,
        dark: Boolean,
    ) {
        val windows = root.owners()
        check(windows.isNotEmpty()) { "No mounted window at $stage" }
        val scale = root.resources.configuration.fontScale
        check(scale == fontScale)
        val density = root.resources.displayMetrics.density
        val placement = mutableMapOf<String, Boolean>()
        val overlaps = OverlapFrame(screens.inc()) { it.coordinates(density) }
        val frames =
            windows.mapIndexed { index, (owner, nested) ->
                owner.measureAndLayoutForTest()
                val content = owner.readNodes(density, stage in critical, placement, index, overlaps)
                AuditScreen(stage, dark, scale, content)
            }
        // A decorative child belongs to its parent window. Every outer window must still pass on its own.
        val visible = frames.filterIndexed { index, frame -> !windows[index].nested || frame.nodes.isNotEmpty() }
        val outer = frames.filterIndexed { index, _ -> !windows[index].nested }
        val result =
            A11yAudit.inspect(visible, emptySet()) { first, second ->
                reportOverlap(overlaps.describe(first, second))
            }
        if (stage in critical && outer.none { frame -> frame.nodes.any { it.lines.isNotEmpty() } }) {
            issues += "missing measured text at $stage"
        }
        seen += stage
        screens++
        nodes += result.nodes
        if (result.issues.isNotEmpty()) {
            val bounds = frames.flatMap { it.nodes }.associate { it.tag to it.bounds }
            for (issue in result.issues) issues += issue.withBounds(bounds, placement)
            windows.reportTargets(result.issues, density) { reportTarget("$it observation=$screens") }
        }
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

// Use the audit's actual failures so the diagnostic never has its own target-size rule.
private fun List<AuditRoot>.reportTargets(
    issues: List<String>,
    density: Float,
    report: (String) -> Unit,
) {
    val targets =
        issues
            .filter { it.endsWith(TARGET_SUFFIX) }
            .map { it.removeSuffix(TARGET_SUFFIX).substringAfterLast(' ') }
            .toSet()
    if (targets.isEmpty()) return
    for ((owner) in this) {
        for (node in owner.semanticsOwner.getAllSemanticsNodes(true)) {
            if ("control${node.id}" in targets) report(node.geometry(density))
        }
    }
}

private fun SemanticsNode.geometry(density: Float): String {
    val viewport =
        generateSequence(parent) { it.parent }
            .firstOrNull { SemanticsProperties.VerticalScrollAxisRange in it.config }
    val layout = Rect(positionInRoot, size.toSize())
    val focused = config.getOrNull(SemanticsProperties.Focused) == true
    return "target=control$id layout.dp=${layout.coordinates(density)} " +
        "visible.dp=${boundsInRoot.coordinates(density)} touch.dp=${touchBoundsInRoot.coordinates(density)} " +
        "viewport.dp=${viewport?.boundsInRoot?.coordinates(density) ?: "none"} focused=$focused " +
        "placed=${layoutInfo.isPlaced}"
}

private fun Rect.coordinates(density: Float): String =
    with(dp(density)) { "$left,$top,${right - left},${bottom - top}" }

// Keep only generated tags, root-relative dp coordinates and placement. Overlaps name both nodes.
private fun String.withBounds(
    nodes: Map<String, Bounds>,
    placement: Map<String, Boolean>,
): String =
    buildString {
        append(this@withBounds)
        for (tag in this@withBounds.split(' ')) {
            val bounds = nodes[tag] ?: continue
            with(bounds) {
                append(" $tag.dp=$left,$top,${right - left},${bottom - top}")
            }
            placement[tag]?.let { append(" $tag.placed=$it") }
        }
    }

// An AndroidView inside a Compose root can host its own semantics tree.
private data class AuditRoot(
    val owner: RootForTest,
    val nested: Boolean,
)

private fun View.owners(): List<AuditRoot> = buildList { collectOwners(this, nested = false) }

private fun View.collectOwners(
    owners: MutableList<AuditRoot>,
    nested: Boolean,
) {
    if (!isShown) return
    if (this is RootForTest) owners.add(AuditRoot(this, nested))
    if (this is ViewGroup) {
        for (index in ZERO until childCount) getChildAt(index).collectOwners(owners, nested || this is RootForTest)
    }
}

private fun RootForTest.readNodes(
    density: Float,
    layoutCheck: Boolean,
    placement: MutableMap<String, Boolean>,
    root: Int,
    overlaps: OverlapFrame,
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
        for ((ordinal, node) in visible.withIndex()) {
            val role = node.config.getOrNull(SemanticsProperties.Role)
            if (role == Role.Image) {
                val image = ContentSemantics(node.description(), false, ImageRole.Content)
                add(AuditNode("image${node.id}", node.boundsInRoot.dp(density), image, null, false))
            }
            if (layoutCheck) {
                val text = node.textLines(pane, density, placement)
                overlaps.record(root, ordinal, node, text)
                addAll(text)
            }
        }
    }

private fun SemanticsNode.textLines(
    pane: SemanticsNode?,
    density: Float,
    placement: MutableMap<String, Boolean>,
): List<AuditNode> {
    if (pane != null && generateSequence(this) { it.parent }.none { it.id == pane.id }) return emptyList()
    val read = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return emptyList()
    val layouts = mutableListOf<TextLayoutResult>()
    if (!read(layouts)) return emptyList()
    return layouts.mapIndexed { index, layout ->
        val tag = if (index == ZERO) "text$id" else "text$id.$index"
        measured(layout, density, tag).also { placement[it.tag] = layoutInfo.isPlaced }
    }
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
    tag: String,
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
    val clipped = layout.didOverflowHeight || (ZERO until layout.lineCount).any { layout.clipped(it) }
    return AuditNode(
        if (clipped) tag + layout.clipReasons() else tag,
        boundsInRoot.dp(density),
        ContentSemantics(null, false, ImageRole.None, lines),
        null,
        clipped,
    )
}

private fun Rect.dp(density: Float) = Bounds(left / density, top / density, right / density, bottom / density)

// BasicText may report its full incoming width for a short line. Check the rendered line ends.
private fun TextLayoutResult.clipped(line: Int): Boolean = isLineEllipsized(line) || tooWide(line)

private fun TextLayoutResult.tooWide(line: Int): Boolean =
    getLineRight(line) - getLineLeft(line) > size.width + ONE_PIXEL

private fun TextLayoutResult.clipReasons(): String {
    val lines = ZERO until lineCount
    return buildList {
        if (lines.any { isLineEllipsized(it) }) add("ellipsis")
        if (didOverflowHeight) add("height")
        if (lines.any { tooWide(it) }) add("width")
    }.joinToString(",", "[", "]")
}

private const val ONE_PIXEL = 1f
private const val TARGET_SUFFIX = " target"

private const val ZERO = 0
private const val ZERO_FLOAT = 0f
