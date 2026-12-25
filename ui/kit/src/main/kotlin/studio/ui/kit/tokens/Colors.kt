@file:Suppress("ktlint:standard:filename")

package studio.ui.kit.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.PhoneColors
import studio.script.model.parsePhoneColor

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
            val argb = parsePhoneColor(raw)
            when {
                assign == null -> {
                    warnings.add(
                        Problem(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, Severity.WARNING, "Unknown colour role $role"),
                    )
                }

                argb == null -> {
                    warnings.add(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.WARNING, "Invalid colour for $role"))
                }

                else -> {
                    palette = assign(palette, Color(argb))
                }
            }
        }
        return Checked(palette, warnings)
    }

    public companion object {
        public val Dark: ColorTokens = defaults(dark = true)
        public val Light: ColorTokens = defaults(dark = false)

        private fun defaults(dark: Boolean): ColorTokens {
            val values = PhoneColors.defaults(dark)
            return ColorTokens(
                surface0 = Color(values.getValue("surface0")),
                surface1 = Color(values.getValue("surface1")),
                surface2 = Color(values.getValue("surface2")),
                surface3 = Color(values.getValue("surface3")),
                onSurfaceHigh = Color(values.getValue("onSurfaceHigh")),
                onSurfaceMedium = Color(values.getValue("onSurfaceMedium")),
                onSurfaceLow = Color(values.getValue("onSurfaceLow")),
                outline = Color(values.getValue("outline")),
                accent = Color(values.getValue("accent")),
                onAccent = Color(values.getValue("onAccent")),
                danger = Color(values.getValue("danger")),
                bubbleIn = Color(values.getValue("bubbleIn")),
                bubbleOut = Color(values.getValue("bubbleOut")),
                onBubbleIn = Color(values.getValue("onBubbleIn")),
                onBubbleOut = Color(values.getValue("onBubbleOut")),
                pill = Color(values.getValue("pill")),
                link = Color(values.getValue("link")),
                proofRight = Color(values.getValue("proofRight")),
                proofPartial = Color(values.getValue("proofPartial")),
                proofWrong = Color(values.getValue("proofWrong")),
                pin = Color(values.getValue("pin")),
                paper = Color(values.getValue("paper")),
                onPaper = Color(values.getValue("onPaper")),
                scrim = Color(values.getValue("scrim")),
            )
        }
    }
}

private const val BASE = 0
private const val RAISED = 1
private const val FLOATING = 2
private const val OVERLAY = 3
