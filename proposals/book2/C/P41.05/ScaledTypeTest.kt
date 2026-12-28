package studio.ui.kit

import studio.ui.kit.type.*

fun main() {
    val type = jvmType()
    check(fontScale(1.2f, 1.25f) == 1.5f && fontScale(1.6f, 1.5f) == 2f)
    for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f)) {
        check(runCatching { fontScale(bad, 1f) }.isFailure)
    }
    check(!type.row("Text size", "Standard", 220, 1f).stacked)
    check(type.row("Text size", "Standard", 220, 2f).stacked)
    val label = "ABCDEFGHIJKL"
    val pill = type.text(label, 96, 2f)
    check(pill.lines.size > 1 && pill.lines.joinToString("") { it.text } == label)
    check(pill === type.text(label, 96, 2f))
    check(type.text(label, 96, 1f).height < pill.height)
    check(pill !== type.text(label, 96, 2f, true))
    val (bar, shade) = type.status("12:34", 120, 2f)
    check(bar.height < shade.height && bar.lines.single().text == shade.lines.single().text)
    check(type.bubble(label, 120, 272, 2f).width == 272)
    check(type.bubble("OK", 120, 272, 2f).width == 120)
    println("P41.05 synthetic | row, 12 glyph pill, cache, status/shade, bubble and scale checks passed")
}
