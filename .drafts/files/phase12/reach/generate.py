from pathlib import Path
from palette import names,dark,light
import re
src=Path('02/ui/kit/src/main/kotlin/studio/ui/kit/tokens')
def key(n):
    return re.sub('([A-Z])',r'_\1',n).upper()
def palette(kind,items):
    return f'        public val {kind}: ColorTokens =\n            ColorTokens(\n'+ ''.join(f'                {name} = Color({kind}Ink.{key(name)}),\n' for name in names) + '            )\n'
def inks(kind,items):
    return f'private object {kind}Ink {{\n'+''.join('    const val '+key(name)+' = 0x'+('FF' if len(value)==6 else '')+value+'L\n' for name,value in zip(names,items)) + '}\n'
src.joinpath('Colors.kt').write_text('''package studio.ui.kit.tokens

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
'''+''.join(f'    val {name}: Color,\n' for name in names)+''') {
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
                assign == null ->
                    warnings.add(Problem(ProblemCode.SEMANTIC_TOKEN_UNKNOWN, Severity.WARNING, "Unknown colour role $role"))
                color == null ->
                    warnings.add(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.WARNING, "Invalid colour for $role"))
                else -> palette = assign(palette, color)
            }
        }
        return Checked(palette, warnings)
    }

    public companion object {
'''+palette('Dark',dark)+'\n'+palette('Light',light)+'''    }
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

'''+inks('Dark',dark)+'\n'+inks('Light',light))
src.joinpath('TokenNames.kt').write_text('''package studio.ui.kit.tokens

import androidx.compose.ui.graphics.Color

/** The accepted names and their setters come from the same immutable registry. */
internal val colorSetters: Map<String, ColorTokens.(Color) -> ColorTokens> =
    buildMap {
'''+''.join(f'        put("{name}") {{ copy({name} = it) }}\n' for name in names)+'''    }

public object TokenNames : Set<String> by colorSetters.keys
''')
