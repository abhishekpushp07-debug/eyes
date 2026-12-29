package studio.surfaces.guide

data class CoachBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    init { require(left >= 0 && top >= 0 && right > left && bottom > top) }
}

data class CoachMark(val line: String, val bounds: CoachBounds)

/** The host measures a single lexicon line including padding. Keep the target unobstructed. */
fun coachMark(
    line: String, control: CoachBounds, width: Int, height: Int, screenWidth: Int, screenHeight: Int, gap: Int
): CoachMark? {
    require(width > 0 && height > 0 && gap >= 0)
    require(control.right <= screenWidth && control.bottom <= screenHeight)
    if (line.isBlank() || line.lines().size != 1 || width > screenWidth || height > screenHeight) return null
    var x = (control.left + (control.right - control.left) / 2 - width / 2).coerceIn(0, screenWidth - width)
    var y = (control.top + (control.bottom - control.top) / 2 - height / 2).coerceIn(0, screenHeight - height)
    when {
        control.top - gap >= height -> y = control.top - gap - height
        screenHeight - control.bottom - gap >= height -> y = control.bottom + gap
        screenWidth - control.right - gap >= width -> x = control.right + gap
        control.left - gap >= width -> x = control.left - gap - width
        else -> return null
    }
    return CoachMark(line, CoachBounds(x, y, x + width, y + height))
}
