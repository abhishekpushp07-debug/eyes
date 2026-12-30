package studio.ui.testkit.audit

import kotlin.math.pow

/** Bounds after clipping to the visible viewport, expressed in density-independent pixels. */
internal data class Bounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun overlaps(other: Bounds): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top

    fun fits(target: Float): Boolean = right - left >= target && bottom - top >= target
}

/** Opaque, composited RGB from the actual theme. Use largeText only when AA allows it. */
internal data class TextInk(
    val foreground: Int,
    val background: Int,
    val largeText: Boolean,
) {
    fun sufficient(): Boolean {
        val a = luminance(foreground)
        val b = luminance(background)
        val ratio = (maxOf(a, b) + OFFSET) / (minOf(a, b) + OFFSET)
        return ratio >= if (largeText) LARGE_AA else NORMAL_AA
    }

    private fun luminance(rgb: Int): Double =
        RED_WEIGHT * channel(rgb ushr RED_SHIFT) +
            GREEN_WEIGHT * channel(rgb ushr GREEN_SHIFT) +
            BLUE_WEIGHT * channel(rgb)

    private fun channel(component: Int): Double {
        val normalized = (component and MASK).toDouble() / MASK
        return if (normalized <= THRESHOLD) {
            normalized / SLOPE
        } else {
            ((normalized + BIAS) / (WHITE + BIAS)).pow(EXPONENT)
        }
    }

    private companion object {
        const val WHITE = 1.0
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val MASK = 255
        const val RED_WEIGHT = 0.2126
        const val GREEN_WEIGHT = 0.7152
        const val BLUE_WEIGHT = 0.0722
        const val OFFSET = 0.05
        const val BIAS = 0.055
        const val THRESHOLD = 0.04045
        const val SLOPE = 12.92
        const val EXPONENT = 2.4
        const val LARGE_AA = 3.0
        const val NORMAL_AA = 4.5
    }
}

internal enum class ImageRole { None, Decorative, Content }

internal data class ContentSemantics(
    val label: String?,
    val actionable: Boolean,
    val image: ImageRole,
    val lines: List<Bounds> = emptyList(),
    val cutRow: Boolean = false,
)

internal data class AuditNode(
    val tag: String,
    val bounds: Bounds,
    val content: ContentSemantics,
    val text: TextInk?,
    val clipped: Boolean,
) {
    val lines = if (text == null) content.lines else listOf(bounds)
}

internal data class AuditScreen(
    val key: String,
    val dark: Boolean,
    val fontScale: Float,
    val nodes: List<AuditNode>,
)

internal data class AuditResult(
    val screens: Int,
    val nodes: Int,
    val issues: List<String>,
)

internal object A11yAudit {
    private const val MINIMUM_DP = 48f
    private const val LARGE = 1.3f
    private const val LARGEST = 2f

    fun reachable(bounds: Bounds): Boolean = bounds.fits(MINIMUM_DP)

    fun inspect(
        screens: List<AuditScreen>,
        critical: Set<String>,
    ): AuditResult = inspect(screens, critical) { _, _ -> }

    fun inspect(
        screens: List<AuditScreen>,
        critical: Set<String>,
        overlap: (AuditNode, AuditNode) -> Unit,
    ): AuditResult {
        val issues = mutableListOf<String>()
        if (screens.isEmpty()) issues += "no screens"
        for (key in critical) issues += missingVariants(key, screens)
        for (screen in screens) issues += checkScreen(screen, overlap)
        return AuditResult(screens.size, screens.sumOf { it.nodes.size }, issues)
    }

    private fun checkScreen(
        screen: AuditScreen,
        overlap: (AuditNode, AuditNode) -> Unit,
    ): List<String> {
        val issues = mutableListOf<String>()
        val scope = "${screen.key} dark=${screen.dark} scale=${screen.fontScale}"
        if (screen.nodes.isEmpty()) issues += "$scope empty"
        val visible = mutableListOf<AuditNode>()
        for (node in screen.nodes) {
            val id = "$scope ${node.tag}"
            issues += labels(id, node)
            if (node.text?.sufficient() == false) issues += "$id contrast"
            if (node.clipped) issues += "$id clipped"
            if (node.lines.isEmpty()) continue
            for (other in visible) {
                if (node.lines.any { other.lines.any(it::overlaps) }) {
                    issues += "$id overlaps ${other.tag}"
                    overlap(node, other)
                }
            }
            visible += node
        }
        return issues
    }

    private fun missingVariants(
        key: String,
        screens: List<AuditScreen>,
    ): List<String> {
        val issues = mutableListOf<String>()
        for (dark in listOf(true, false)) {
            val observed = screens.filter { it.key == key && it.dark == dark }.map { it.fontScale }
            for (scale in listOf(LARGE, LARGEST)) {
                if (scale !in observed) issues += "missing $key dark=$dark scale=$scale"
            }
        }
        return issues
    }

    private fun labels(
        id: String,
        node: AuditNode,
    ): List<String> {
        val issues = mutableListOf<String>()
        val content = node.content
        if (content.actionable && !reachable(node.bounds)) issues += "$id target"
        if (content.actionable && content.label.isNullOrBlank()) issues += "$id label"
        if (content.image == ImageRole.Content && content.label.isNullOrBlank()) issues += "$id image"
        return issues
    }
}
