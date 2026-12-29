package studio.ui.kit.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** All paths share the same optical grid. A cold icon incurs no parsing or vector construction. */
public object Icons {
    public val Back: ImageVector by lazy { line("Back", "M20 12H4M11 5L4 12L11 19", mirror = true) }
    public val Reply: ImageVector by lazy {
        line("Reply", "M10 5L4 11L10 17M4 11H15A5 5 0 0 1 20 16V20", mirror = true)
    }
    public val Search: ImageVector by lazy {
        line("Search", "M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10ZM15 15L21 21")
    }
    public val Send: ImageVector by lazy { line("Send", "M3 4L21 12L3 20L6 12ZM6 12H14", mirror = true) }
    public val Attach: ImageVector by lazy {
        line("Attach", "M20 10L10 20C5 25 -2 18 3 13L13 3C17 -1 23 5 19 9L9 19C7 21 4 18 6 16L15 7")
    }
    public val Mic: ImageVector by lazy {
        line("Mic", "M9 5A3 3 0 0 1 15 5V11A3 3 0 0 1 9 11ZM5 11A7 7 0 0 0 19 11M12 18V22")
    }
    public val Camera: ImageVector by lazy {
        line(
            "Camera",
            "M4 7H7L9 4H15L17 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18V9Q2 7 4 7Z" +
                "M16 13A4 4 0 1 1 8 13A4 4 0 1 1 16 13Z",
        )
    }
    public val Phone: ImageVector by lazy {
        line(
            "Phone",
            "M4 3H8L10 8L7.5 10.5Q9 14 13.5 16.5L16 14L21 16V20Q21 22 18 21" +
                "C10 19 5 14 3 6Q2 3 4 3Z",
        )
    }
    public val ChatBubble: ImageVector by lazy {
        line("ChatBubble", "M4 4H20Q22 4 22 6V15Q22 17 20 17H11L5 21V17H4Q2 17 2 15V6Q2 4 4 4Z")
    }
    public val Video: ImageVector by lazy {
        line("Video", "M4 6H14Q16 6 16 8V16Q16 18 14 18H4Q2 18 2 16V8Q2 6 4 6ZM16 10L22 6V18L16 14")
    }
    public val More: ImageVector by lazy {
        line("More", "M12 5v.1M12 12v.1M12 19v.1", weight = DOT)
    }
    public val Pin: ImageVector by lazy { line("Pin", PIN) }
    public val PinFilled: ImageVector by lazy { solid("PinFilled", PIN_HEAD + "M11 15H13L12 22Z") }
    public val Check: ImageVector by lazy { line("Check", "M4 12L9 17L20 6") }
    public val DoubleCheck: ImageVector by lazy { line("DoubleCheck", "M2 12L7 17L17 7M11 15L13 17L22 8") }
    public val Clock: ImageVector by lazy { line("Clock", CIRCLE + "M12 7V12L15.5 14") }
    public val Lock: ImageVector by lazy { line("Lock", LOCK + "M7 10V7A5 5 0 0 1 17 7V10") }
    public val Unlock: ImageVector by lazy { line("Unlock", LOCK + "M7 10V7A5 5 0 0 1 17 7") }
    public val File: ImageVector by lazy {
        line("File", "M5 2H14L19 7V22H5ZM14 2V7H19M9 12H15M9 16H13")
    }
    public val Folder: ImageVector by lazy {
        line("Folder", "M4 5H10L12 7H20Q22 7 22 9V17Q22 19 20 19H4Q2 19 2 17V7Q2 5 4 5ZM2 10H22")
    }
    public val Image: ImageVector by lazy {
        line("Image", "M3 4H21V20H3ZM3 17L9 11L14 16L17 13L21 17M15 8A1 1 0 1 1 17 8A1 1 0 1 1 15 8Z")
    }
    public val Play: ImageVector by lazy { solid("Play", "M6 3L21 12L6 21Z") }
    public val Pause: ImageVector by lazy { solid("Pause", "M5 4H10V20H5ZM14 4H19V20H14Z") }
    public val Info: ImageVector by lazy { line("Info", CIRCLE + "M12 11V17M12 7V7.3") }
    public val Close: ImageVector by lazy { line("Close", "M5 5L19 19M5 19L19 5") }
    public val Chevron: ImageVector by lazy { line("Chevron", "M9 5L16 12L9 19", mirror = true) }
    public val Keyboard: ImageVector by lazy {
        line("Keyboard", "M2 5H22V19H2ZM6 9h.1M10 9h.1M14 9h.1M18 9h.1M8 12h.1M12 12h.1M16 12h.1M9 15H15")
    }
    public val Bell: ImageVector by lazy {
        line("Bell", "M5 11a7 7 0 0 1 14 0V14L21 17H3L5 14ZM12 4V2M9 20Q12 23 15 20")
    }
    public val Home: ImageVector by lazy {
        line("Home", "M2 11L12 3L22 11M5 9V21H10V14H14V21H19V9")
    }
    public val Grid: ImageVector by lazy {
        line("Grid", "M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z")
    }
    public val Compare: ImageVector by lazy {
        line("Compare", "M12 2V22M9 5H4V19H9M15 5H20V19H15M2 12H7M17 12H22")
    }
    public val Swap: ImageVector by lazy { line("Swap", "M4 8H20M16 4L20 8L16 12M20 16H4M8 12L4 16L8 20") }
    public val Timeline: ImageVector by lazy {
        line("Timeline", "M5 4V20M5 5H9M5 12H9M5 19H9M13 5H21M13 12H18M13 19H21")
    }

    /** A thread, bare between two knots. */
    public val Thread: ImageVector by lazy {
        line("Thread", "M12 2V6M12 18V22M14 8A2 2 0 1 1 10 8A2 2 0 1 1 14 8ZM14 16A2 2 0 1 1 10 16A2 2 0 1 1 14 16Z")
    }
    public val Scale: ImageVector by lazy {
        line("Scale", "M12 3V21M7 21H17M5 6H19M5 6L2 14H8ZM19 6L16 14H22ZM2 14Q5 18 8 14M16 14Q19 18 22 14")
    }
}

private const val CIRCLE = "M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12Z"
private const val LOCK = "M5 10H19V21H5ZM12 14V17"
private const val PIN_HEAD = "M7 3H17L16 5V10L19 13V15H5V13L8 10V5Z"
private const val PIN = PIN_HEAD + "M12 15V21"
private const val SIDE = 24
private const val STROKE = 1.8f
private const val DOT = 3.2f
private val ink = SolidColor(Color.Black)

private fun builder(
    name: String,
    mirror: Boolean = false,
): ImageVector.Builder =
    ImageVector.Builder(name, SIDE.dp, SIDE.dp, SIDE.toFloat(), SIDE.toFloat(), autoMirror = mirror)

private fun line(
    name: String,
    path: String,
    mirror: Boolean = false,
    weight: Float = STROKE,
): ImageVector =
    builder(name, mirror)
        .addPath(
            pathData = addPathNodes(path),
            stroke = ink,
            strokeLineWidth = weight,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

private fun solid(
    name: String,
    path: String,
): ImageVector = builder(name).addPath(pathData = addPathNodes(path), fill = ink).build()
