package studio.surfaces

import studio.surfaces.card.FuseChoice
import studio.surfaces.card.FuseChoice.Position
import studio.surfaces.card.FuseChoice.Sample

fun main() {
    for (position in Position.entries) {
        val labels = listOf("First", "Second")
        val sheet = FuseChoice(labels, "Let pass", position, Sample(0, 8_000, 8_000))
        fun frame(expected: Float?, rows: List<String>) {
            val commands = mutableListOf<Pair<Position, Float>>()
            sheet.draw { anchor, fraction -> commands.add(anchor to fraction) }
            check(commands == listOfNotNull(expected?.let { position to it }))
            check(sheet.rows.map { it.label } == rows)
        }
        frame(1f, labels)
        check(sheet.advance(Sample(6_000, 2_000, 8_000)) == null)
        frame(0.25f, labels)
        check(sheet.advance(Sample(6_000, 2_000, 8_000, untimed = true)) == null)
        frame(null, labels + "Let pass")
        check(sheet.advance(Sample(6_000, 6_000, 24_000)) == null)
        frame(0.25f, labels)
        check(sheet.advance(Sample(12_000, 0, 24_000)) == FuseChoice.Exit.Timeout)
        frame(null, emptyList())
    }
    println("P33.13 ten synthetic frames across sheet and scene, no Android screenshots")
}
