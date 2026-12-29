package studio.script.compiler

/** Four cameras of a depot, as a writer would put them down. Somebody walks through three of them. */
internal object WallText {
    const val STORY =
        """* 17:10 · You are at the depot · alone
@ Brae
17:20 Brae: Everything that was filmed.
? Which minutes did nobody film?
- [ok] The four after eight past => Brae: "So."
- [x] The ones before => Brae: "No."
? Where did he go?
- [ok] Over the yard to the store => Brae: "There."
- [x] Into the hall => Brae: "He was never there."
? Show me the bag.
- [ok] Where he turns round => Brae: "Yes."
- [ok] While he waits => Brae: "Yes, there."
- [ok] The bag itself => Brae: "That one."
- [x] At the end => Brae: "No."
"""

    fun bind(): String = films() + wall() + QUESTIONS

    private fun films(): String =
        listOf("gate-walk", "yard-walk", "store-walk")
            .joinToString("") { id ->
                """
            |[[film]]
            |id = "$id"
            |size = { frames = 300, fps = 15 }
            |poster = "$id-poster"
            |strip = { sheet = "$id-strip", columns = 4, rows = 3, count = 12 }
            |
                """.trimMargin()
            }.replace("\nstrip = { sheet = \"yard-walk-strip\", columns = 4, rows = 3, count = 12 }\n", "\n$YARD\n")

    private fun wall(): String =
        """
        |[[wall]]
        |id = "depot-wall"
        |at = 'message(brae, "Everything that was filmed")'
        |starts = "07 Oct 2031, 17.00"
        |minutes = 20
        |[[wall.cameras]]
        |id = "gate"
        |label = "Gate"
        |quiet = "gate-quiet"
        |films = [{ film = "gate-walk", at = "17.02" }]
        |dark = [{ from = "17.07", to = "17.12" }]
        |exits = [{ id = "road", label = "Road", coords = [0.9, 0.3, 0.1, 0.5], to = ["yard", "hall"] }]
        |[[wall.cameras]]
        |id = "yard"
        |label = "Yard"
        |quiet = "yard-quiet"
        |films = [{ film = "yard-walk", at = "17.02.30" }]
        |dark = [{ from = "17.08", to = "17.12", text = "No signal" }]
        |exits = [{ id = "door", label = "Door", coords = [0.0, 0.3, 0.1, 0.5], to = ["hall", "store"] }]
        |[[wall.cameras]]
        |id = "hall"
        |label = "Hall"
        |quiet = "hall-quiet"
        |dark = [{ from = "17.06", to = "17.12" }]
        |[[wall.cameras]]
        |id = "store"
        |label = "Store"
        |quiet = "store-quiet"
        |fast = 240
        |films = [{ film = "store-walk", at = "17.03.10" }]
        |dark = [{ from = "17.08", to = "17.12" }]
        |
        """.trimMargin()

    private const val YARD =
        """strip = { sheet = "yard-walk-strip", columns = 4, rows = 3, count = 12 }
[[film.things]]
id = "bag"
label = "bag"
path = [{ at = 3, coords = [0.5, 0.5, 0.1, 0.1] }, { at = 19, coords = [0.6, 0.5, 0.1, 0.1] }]"""

    private const val QUESTIONS =
        """[[choice]]
at = "Which minutes"
present = "tool"
tool = "film"
artifact = "wall(depot-wall)"
[[choice.option]]
at = "The four"
targets = ['span("07 Oct 2031, 17.08", "07 Oct 2031, 17.12", depot-wall)']
[[choice.option]]
at = "The ones"
targets = ['span("07 Oct 2031, 17.02", "07 Oct 2031, 17.05", depot-wall)']
[[choice]]
at = "Where did he go"
present = "tool"
tool = "film"
artifact = "wall(depot-wall)"
[[choice.option]]
at = "Over the yard"
targets = ["sequence(camera(depot-wall, gate), camera(depot-wall, yard), camera(depot-wall, store))"]
[[choice.option]]
at = "Into the hall"
targets = ["sequence(camera(depot-wall, yard), camera(depot-wall, hall))"]
[[choice]]
at = "Show me the bag"
present = "tool"
tool = "film"
artifact = "wall(depot-wall)"
[[choice.option]]
at = "Where he turns"
targets = ["moment(yard-walk, 8)"]
[[choice.option]]
at = "While he waits"
targets = ["stretch(yard-walk, 3, 5)"]
[[choice.option]]
at = "The bag itself"
targets = ["thing(yard-walk, bag)"]
[[choice.option]]
at = "At the end"
targets = ["moment(yard-walk, 15)"]
"""
}
