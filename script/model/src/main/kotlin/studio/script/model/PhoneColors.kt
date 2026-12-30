package studio.script.model

import studio.kernel.ProblemCode
import studio.kernel.ValidationScope
import kotlin.math.pow

/** The title validator and the renderer share the same packed sRGB defaults. */
public object PhoneColors {
    public fun defaults(dark: Boolean): Map<String, Long> = if (dark) this.dark else light

    @Suppress("MagicNumber")
    private val dark =
        buildMap {
            put("surface0", 0xFF0E1518L)
            put("surface1", 0xFF151E21L)
            put("surface2", 0xFF1E282CL)
            put("surface3", 0xFF283337L)
            put("onSurfaceHigh", 0xFFF2F7F6L)
            put("onSurfaceMedium", 0xFFCFDAD9L)
            put("onSurfaceLow", 0xFFB0C1C1L)
            put("outline", 0xFF536566L)
            put("accent", 0xFF83D9C7L)
            put("onAccent", 0xFF082D28L)
            put("danger", 0xFFFFADA4L)
            put("pill", 0xFF263236L)
            put("link", 0xFFA1D2FFL)
            put("bubbleIn", 0xFF202B30L)
            put("bubbleOut", 0xFF154239L)
            put("onBubbleIn", 0xFFF2F7F6L)
            put("onBubbleOut", 0xFFE9FCF6L)
            put("proofRight", 0xFF90E6BFL)
            put("proofPartial", 0xFFF6CD85L)
            put("proofWrong", 0xFFFFADA4L)
            put("pin", 0xFFE8D59DL)
            put("paper", 0xFFF1EADBL)
            put("onPaper", 0xFF2C2C27L)
            put("scrim", 0xA6000608L)
        }

    @Suppress("MagicNumber")
    private val light =
        buildMap {
            put("surface0", 0xFFF5F7F6L)
            put("surface1", 0xFFFFFFFFL)
            put("surface2", 0xFFEBF0EFL)
            put("surface3", 0xFFE0E8E7L)
            put("onSurfaceHigh", 0xFF111D20L)
            put("onSurfaceMedium", 0xFF334444L)
            put("onSurfaceLow", 0xFF495858L)
            put("outline", 0xFF9FADADL)
            put("accent", 0xFF006858L)
            put("onAccent", 0xFFFFFFFFL)
            put("danger", 0xFF9F2D27L)
            put("pill", 0xFFE2EAE8L)
            put("link", 0xFF0F5382L)
            put("bubbleIn", 0xFFFFFFFFL)
            put("bubbleOut", 0xFFCEF0E5L)
            put("onBubbleIn", 0xFF142122L)
            put("onBubbleOut", 0xFF0B2D26L)
            put("proofRight", 0xFF116440L)
            put("proofPartial", 0xFF784702L)
            put("proofWrong", 0xFF9F2D27L)
            put("pin", 0xFF70521BL)
            put("paper", 0xFFFBF6EBL)
            put("onPaper", 0xFF292921L)
            put("scrim", 0x73060E12L)
        }
}

/** Match #RRGGBB and #AARRGGBB, leaving alpha intact when supplied. */
public fun parsePhoneColor(raw: String): Long? {
    val value = raw.trim()
    if (!colorPattern.matches(value)) return null
    val bits = value.drop(PREFIX).toLong(HEX)
    return if (value.length == RGB_LENGTH) bits or OPAQUE else bits
}

private val colorPattern = Regex("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
private const val PREFIX = 1
private const val RGB_LENGTH = 7
private const val OPAQUE = 0xFF000000L
private const val HEX = 16

/** Warn once per authored role, naming the least readable pair in the selected scheme. */
internal fun ValidationScope.checkPhoneContrast(
    profile: PhoneProfile,
    knownTokens: Set<String>,
) {
    val defaults = PhoneColors.defaults(profile.dark)
    val overrides =
        profile.tokens
            .mapNotNull { (role, raw) ->
                if (role in defaults && role in knownTokens) parsePhoneColor(raw)?.let { role to it } else null
            }.toMap()
    val colors = defaults + overrides
    checkCase(profile.case, colors)
    if (overrides.isEmpty()) return

    for (role in overrides.keys) {
        val sample =
            contrastPairs
                .asSequence()
                .filter { (ink, ground) -> role == ink || role == ground }
                .map { (ink, ground) -> ContrastSample(ink, ground, contrast(colors, ink, ground)) }
                .minByOrNull { it.ratio } ?: continue
        warn(sample.ratio >= AA, ProblemCode.PARSE_VALUE_INVALID, fieldRef("phone.tokens.$role")) {
            "Phone colours '${sample.ink}' and '${sample.ground}' have less than 4.5:1 text contrast"
        }
    }
}

/** The edge of the case is all that says at every moment which phone this is. It is no text, so 3:1 is enough. */
private fun ValidationScope.checkCase(
    raw: String,
    colors: Map<String, Long>,
) {
    if (raw.isEmpty()) return
    val case = parsePhoneColor(raw)
    check(
        case != null,
        ProblemCode.PARSE_VALUE_INVALID,
        fieldRef("phone.case"),
    ) { "'$raw' is no colour, write '#8A5A3C'" }
    if (case == null) return
    val ratio = contrast(colors + (CASE to case), CASE, "surface0")
    warn(ratio >= EDGE, ProblemCode.PARSE_VALUE_INVALID, fieldRef("phone.case")) {
        "The case has less than 3:1 contrast to 'surface0', so its edge is hardly seen"
    }
}

private data class ContrastSample(
    val ink: String,
    val ground: String,
    val ratio: Double,
)

private val contrastPairs =
    buildList {
        val surfaces = listOf("surface0", "surface1", "surface2", "surface3", "pill", "bubbleIn", "bubbleOut")
        val inks =
            listOf(
                "onSurfaceHigh",
                "onSurfaceMedium",
                "onSurfaceLow",
                "accent",
                "link",
                "pin",
                "danger",
                "proofRight",
                "proofPartial",
                "proofWrong",
            )
        for (surface in surfaces) {
            for (ink in inks) add(ink to surface)
        }
        add("onAccent" to "accent")
        add("onBubbleIn" to "bubbleIn")
        add("onBubbleOut" to "bubbleOut")
        add("onPaper" to "paper")
    }

private fun contrast(
    colors: Map<String, Long>,
    ink: String,
    ground: String,
): Double {
    val text = ChannelColor(colors.getValue(ink))
    val surface = ChannelColor(colors.getValue(ground))
    val base = ChannelColor(colors.getValue("surface0"))
    return listOf(BLACK, WHITE).minOf { backdrop ->
        val wall = ChannelColor(backdrop)
        val background = surface.over(if (ground == "surface0") wall else base.over(wall))
        val a = text.over(background).luminance() + FLARE
        val b = background.luminance() + FLARE
        maxOf(a, b) / minOf(a, b)
    }
}

private data class ChannelColor(
    val r: Double,
    val g: Double,
    val b: Double,
    val a: Double = OPAQUE_ALPHA,
) {
    constructor(argb: Long) : this(channel(argb, RED), channel(argb, GREEN), channel(argb, BLUE), channel(argb, ALPHA))

    fun over(opaque: ChannelColor): ChannelColor {
        val remaining = OPAQUE_ALPHA - a
        return ChannelColor(a * r + remaining * opaque.r, a * g + remaining * opaque.g, a * b + remaining * opaque.b)
    }

    fun luminance(): Double = RED_WEIGHT * linear(r) + GREEN_WEIGHT * linear(g) + BLUE_WEIGHT * linear(b)
}

private fun channel(
    argb: Long,
    shift: Int,
): Double = ((argb shr shift) and BYTE_MASK).toDouble() / BYTE_MASK

private fun linear(srgb: Double): Double =
    if (srgb <=
        BREAKPOINT
    ) {
        srgb / SLOPE
    } else {
        ((srgb + OFFSET) / SCALE).pow(EXPONENT)
    }

private const val AA = 4.5
private const val EDGE = 3.0
private const val CASE = "case"
private const val FLARE = 0.05
private const val BLACK = 0xFF000000L
private const val WHITE = 0xFFFFFFFFL
private const val OPAQUE_ALPHA = 1.0
private const val BYTE_MASK = 0xFFL
private const val BLUE = 0
private const val GREEN = 8
private const val RED = 16
private const val ALPHA = 24
private const val RED_WEIGHT = 0.2126
private const val GREEN_WEIGHT = 0.7152
private const val BLUE_WEIGHT = 0.0722
private const val BREAKPOINT = 0.04045
private const val SLOPE = 12.92
private const val OFFSET = 0.055
private const val SCALE = 1.055
private const val EXPONENT = 2.4
