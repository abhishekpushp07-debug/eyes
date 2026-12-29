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
    val cluster = "W\u0301"
    val narrow = type.text("$cluster\uD83D\uDE00", 16, 2f, true)
    check(narrow.lines.map { it.text } == listOf(cluster, "\uD83D\uDE00"))
    check(narrow.lines.first().drawScale in 0.01f..0.99f && narrow.lines.all { it.width <= 16 })
    check(type.text(cluster, 96, 2f, true).lines.single().drawScale == 1f)
    val unwrapped = ScaledType { s, _, _, _ -> listOf(Line(s, 80, 12, 4)) }
    check(runCatching { unwrapped.text("WW", 16, 2f) }.exceptionOrNull() is IllegalArgumentException)
    val double = type.row("W", "W", 96, 2f, true)
    check(double.lines.first().width == type.text("W", 96, 2f, true).lines.single().width)
    check(type.bubble(label, 48, 96, 2f, true).lines == type.text(label, 96, 2f, true).lines)
    check(type.status("W", 96, 2f, true).second === type.text("W", 96, 2f, true))
    check(type.text(label, 96, 2f) === pill && pill.lines.all { it.drawScale == 1f })
    println("P41.05 synthetic | row, 12 glyph pill, cache, status/shade, bold, 16 px clusters and scale passed")
}
