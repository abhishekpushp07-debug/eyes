package studio.script.compiler

import java.util.Locale

/** Two films and one question about the first, as a writer would put them down. */
@Suppress("MagicNumber") // Seconds of the film.
internal object FilmText {
    const val GATE =
        """[[film]]
id = "gate"
size = { frames = 20, fps = 20 }
poster = "gate-poster"
strip = { sheet = "gate-strip", columns = 4, rows = 3, count = 12 }
[[art]]
at = 'message(brae, 17:14, "[video")'
assets = ["yard"]
[[art]]
at = 'message(brae, 17:16, "[video")'
assets = ["gate"]"""

    /** The other film says what the right answer about this one says. */
    val GATE_SEEN =
        GATE.replaceFirst(
            "[[art]]",
            "[[film.seen]]\nfrom = 0.1\nto = 0.2\ntext = \"Just after the gate.\"\n[[art]]",
        )
    const val STORY =
        """* 17:10 · You are at the depot · alone
@ Brae
17:14 Brae: [video, 0.01] The yard.
? When does the bag appear?
- [ok] Just after the gate => Brae: "There."
- [ok] While somebody walks => Brae: "There, too."
- [x] The bag itself => Brae: "That is no time."
17:16 Brae: [video, 0.01] The gate.
"""

    fun bind(
        frames: Int = 150,
        fps: Int = 15,
        second: Double = 1.0,
    ): String {
        fun at(seconds: Double) = "%.2f".format(Locale.ROOT, seconds * second)
        val (comes, goes) = at(3.0) to at(9.0)
        return """
            |[[film]]
            |id = "yard"
            |size = { frames = $frames, fps = $fps }
            |poster = "yard-poster"
            |strip = { sheet = "yard-strip", columns = 4, rows = 3, count = 12 }
            |[[film.seen]]
            |from = ${at(2.0)}
            |to = ${at(4.0)}
            |text = "Somebody puts a bag down."
            |[[film.heard]]
            |from = ${at(0.5)}
            |to = ${at(1.0)}
            |text = "The gate falls shut."
            |[[film.things]]
            |id = "cart"
            |label = "cart"
            |path = [{ at = 0.0, coords = [0.1, 0.1, 0.1, 0.1] }]
            |[[film.things]]
            |id = "bag"
            |label = "bag"
            |path = [{ at = $comes, coords = [0.5, 0.5, 0.1, 0.1] }, { at = $goes, coords = [0.6, 0.5, 0.1, 0.1] }]
            |$GATE
            |
            """.trimMargin() + questions(::at)
    }

    private fun questions(at: (Double) -> String): String =
        """
        |[[choice]]
        |at = "When does the bag appear?"
        |present = "tool"
        |tool = "film"
        |artifact = "film(yard)"
        |[[choice.option]]
        |at = "Just after"
        |targets = ["moment(yard, ${at(8.4)})"]
        |[[choice.option]]
        |at = "While somebody"
        |targets = ["stretch(yard, ${at(2.0)}, ${at(4.0)}, ${at(1.0)})"]
        |[[choice.option]]
        |at = "The bag"
        |targets = ["thing(yard, bag)"]
        |
        """.trimMargin()
}
