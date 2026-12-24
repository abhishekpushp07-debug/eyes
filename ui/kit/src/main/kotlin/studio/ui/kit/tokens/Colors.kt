@file:Suppress("ktlint:standard:filename")

package studio.ui.kit.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

/** All colours are packed Compose values. Resolve strings once when a profile changes. */
@Immutable
@Suppress("LongParameterList")
public data class ColorTokens(
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val onSurfaceHigh: Color,
    val onSurfaceMedium: Color,
    val onSurfaceLow: Color,
    val outline: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val bubbleIn: Color,
    val bubbleOut: Color,
    val onBubbleIn: Color,
    val onBubbleOut: Color,
    val pill: Color,
    val link: Color,
    val proofRight: Color,
    val proofPartial: Color,
    val proofWrong: Color,
    val pin: Color,
    val paper: Color,
    val onPaper: Color,
    val scrim: Color,
) {
    public fun surface(tier: Int): Color =
        when (tier) {
            BASE -> surface0
            RAISED -> surface1
            FLOATING -> surface2
            OVERLAY -> surface3
            else -> error("Surface tier must be between 0 and 3")
        }

    public fun withOverrides(overrides: Map<String, String>): Checked<ColorTokens> {
        var palette = this
        val warnings = mutableListOf<Problem>()
        for ((role, raw) in overrides) {
            val assign = colorSetters[role]
            val color = parseColor(raw)
            when {
                assign == null -> {
                    warnings.add(
                        Problem(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, Severity.WARNING, "Unknown colour role $role"),
                    )
                }

                color == null -> {
                    warnings.add(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.WARNING, "Invalid colour for $role"))
                }

                else -> {
                    palette = assign(palette, color)
                }
            }
        }
        return Checked(palette, warnings)
    }

    public companion object {
        public val Dark: ColorTokens =
            ColorTokens(
                surface0 = Color(DarkInk.SURFACE0),
                surface1 = Color(DarkInk.SURFACE1),
                surface2 = Color(DarkInk.SURFACE2),
                surface3 = Color(DarkInk.SURFACE3),
                onSurfaceHigh = Color(DarkInk.ON_SURFACE_HIGH),
                onSurfaceMedium = Color(DarkInk.ON_SURFACE_MEDIUM),
                onSurfaceLow = Color(DarkInk.ON_SURFACE_LOW),
                outline = Color(DarkInk.OUTLINE),
                accent = Color(DarkInk.ACCENT),
                onAccent = Color(DarkInk.ON_ACCENT),
                danger = Color(DarkInk.DANGER),
                bubbleIn = Color(DarkInk.BUBBLE_IN),
                bubbleOut = Color(DarkInk.BUBBLE_OUT),
                onBubbleIn = Color(DarkInk.ON_BUBBLE_IN),
                onBubbleOut = Color(DarkInk.ON_BUBBLE_OUT),
                pill = Color(DarkInk.PILL),
                link = Color(DarkInk.LINK),
                proofRight = Color(DarkInk.PROOF_RIGHT),
                proofPartial = Color(DarkInk.PROOF_PARTIAL),
                proofWrong = Color(DarkInk.PROOF_WRONG),
                pin = Color(DarkInk.PIN),
                paper = Color(DarkInk.PAPER),
                onPaper = Color(DarkInk.ON_PAPER),
                scrim = Color(DarkInk.SCRIM),
            )

        public val Light: ColorTokens =
            ColorTokens(
                surface0 = Color(LightInk.SURFACE0),
                surface1 = Color(LightInk.SURFACE1),
                surface2 = Color(LightInk.SURFACE2),
                surface3 = Color(LightInk.SURFACE3),
                onSurfaceHigh = Color(LightInk.ON_SURFACE_HIGH),
                onSurfaceMedium = Color(LightInk.ON_SURFACE_MEDIUM),
                onSurfaceLow = Color(LightInk.ON_SURFACE_LOW),
                outline = Color(LightInk.OUTLINE),
                accent = Color(LightInk.ACCENT),
                onAccent = Color(LightInk.ON_ACCENT),
                danger = Color(LightInk.DANGER),
                bubbleIn = Color(LightInk.BUBBLE_IN),
                bubbleOut = Color(LightInk.BUBBLE_OUT),
                onBubbleIn = Color(LightInk.ON_BUBBLE_IN),
                onBubbleOut = Color(LightInk.ON_BUBBLE_OUT),
                pill = Color(LightInk.PILL),
                link = Color(LightInk.LINK),
                proofRight = Color(LightInk.PROOF_RIGHT),
                proofPartial = Color(LightInk.PROOF_PARTIAL),
                proofWrong = Color(LightInk.PROOF_WRONG),
                pin = Color(LightInk.PIN),
                paper = Color(LightInk.PAPER),
                onPaper = Color(LightInk.ON_PAPER),
                scrim = Color(LightInk.SCRIM),
            )
    }
}

/** Match Android's #RRGGBB and #AARRGGBB conventions. */
private fun parseColor(raw: String): Color? {
    val value = raw.trim()
    if (!colorPattern.matches(value)) return null
    val bits = value.drop(PREFIX).toLong(HEX)
    return Color(if (value.length == RGB_LENGTH) bits or OPAQUE else bits)
}

private val colorPattern = Regex("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
private const val PREFIX = 1
private const val RGB_LENGTH = 7
private const val OPAQUE = 0xFF000000L
private const val HEX = 16
private const val BASE = 0
private const val RAISED = 1
private const val FLOATING = 2
private const val OVERLAY = 3

private object DarkInk {
    const val SURFACE0 = 0xFF0E1518L
    const val SURFACE1 = 0xFF151E21L
    const val SURFACE2 = 0xFF1E282CL
    const val SURFACE3 = 0xFF283337L
    const val ON_SURFACE_HIGH = 0xFFF2F7F6L
    const val ON_SURFACE_MEDIUM = 0xFFCFDAD9L
    const val ON_SURFACE_LOW = 0xFFB0C1C1L
    const val OUTLINE = 0xFF536566L
    const val ACCENT = 0xFF83D9C7L
    const val ON_ACCENT = 0xFF082D28L
    const val DANGER = 0xFFFFADA4L
    const val BUBBLE_IN = 0xFF202B30L
    const val BUBBLE_OUT = 0xFF154239L
    const val ON_BUBBLE_IN = 0xFFF2F7F6L
    const val ON_BUBBLE_OUT = 0xFFE9FCF6L
    const val PILL = 0xFF263236L
    const val LINK = 0xFFA1D2FFL
    const val PROOF_RIGHT = 0xFF90E6BFL
    const val PROOF_PARTIAL = 0xFFF6CD85L
    const val PROOF_WRONG = 0xFFFFADA4L
    const val PIN = 0xFFE8D59DL
    const val PAPER = 0xFFF1EADBL
    const val ON_PAPER = 0xFF2C2C27L
    const val SCRIM = 0xA6000608L
}

private object LightInk {
    const val SURFACE0 = 0xFFF5F7F6L
    const val SURFACE1 = 0xFFFFFFFFL
    const val SURFACE2 = 0xFFEBF0EFL
    const val SURFACE3 = 0xFFE0E8E7L
    const val ON_SURFACE_HIGH = 0xFF111D20L
    const val ON_SURFACE_MEDIUM = 0xFF334444L
    const val ON_SURFACE_LOW = 0xFF495858L
    const val OUTLINE = 0xFF9FADADL
    const val ACCENT = 0xFF006858L
    const val ON_ACCENT = 0xFFFFFFFFL
    const val DANGER = 0xFF9F2D27L
    const val BUBBLE_IN = 0xFFFFFFFFL
    const val BUBBLE_OUT = 0xFFCEF0E5L
    const val ON_BUBBLE_IN = 0xFF142122L
    const val ON_BUBBLE_OUT = 0xFF0B2D26L
    const val PILL = 0xFFE2EAE8L
    const val LINK = 0xFF0F5382L
    const val PROOF_RIGHT = 0xFF116440L
    const val PROOF_PARTIAL = 0xFF784702L
    const val PROOF_WRONG = 0xFF9F2D27L
    const val PIN = 0xFF70521BL
    const val PAPER = 0xFFFBF6EBL
    const val ON_PAPER = 0xFF292921L
    const val SCRIM = 0x73060E12L
}
