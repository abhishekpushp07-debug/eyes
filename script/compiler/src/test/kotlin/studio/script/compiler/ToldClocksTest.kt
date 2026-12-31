package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_ANCHOR_AMBIGUOUS
import studio.kernel.ProblemCode.BIND_ANCHOR_NOT_FOUND
import studio.kernel.ProblemCode.BIND_INVALID
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.WallTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A wall opens set right for whoever has read whose clock is wrong, and the writer names the line that says so. */
@Suppress("MagicNumber") // Numbers of episodes, hours and lines.
internal class ToldClocksTest {
    @Test
    fun whoeverHasTheWallHasReadTheLine() {
        assertEquals(BEFORE, told(SAID + WALL))
        assertEquals(BEFORE, told(SAID + ASKED + WALL))
        assertEquals(BEFORE, told(WALL, "message(brae, \"Everything that was filmed\")"), "one message says both")
    }

    @Test
    fun aLineThatNotEverybodyHasReadWaitsForItsMoment() {
        assertEquals(false to TEXT, told(WALL + LATER))
        assertEquals(false to TEXT, told(ASKED + branch(SAID) + WALL))
        assertEquals(false to TEXT, told(SAID + WALL, bind = known().replace(AT, "")), "a wall from an earlier evening")
    }

    @Test
    fun anUnknownLineIsRefusedAtItsPlace() {
        assertFault("known = 'message(brae, \"The store bell\")'", BIND_ANCHOR_NOT_FOUND to "Anchor not found")
        assertFault("known = true", BIND_INVALID to "Expected text in quotes")
        val both = SAID + WALL + LATER
        assertFault(KNOWN, BIND_ANCHOR_AMBIGUOUS to "Lengthen the anchor", both)
    }

    @Test
    fun theLineMayStandInAnEarlierEpisode() {
        assertEquals(emptyList(), season(SAID, WALL))
        val some = season(ASKED + branch(SAID), WALL).single()
        assertContains(some, "Not everybody has read this line of episode 1.")
        val many = season("${ManyRoads.asks("Brae", "17:12")}\n${ManyRoads.onAll(SAID.trim())}\n", WALL).single()
        assertContains(many, "Too many roads to tell whether everybody has read this line.")
        assertEquals("Episode 1 and Episode 2 have this line. Copy more of it", season(SAID, SAID + WALL).single())
        assertContains(season(SAID, SAID + WALL + LATER).single(), "Lengthen the anchor")
        assertContains(season("", WALL, later = SAID).single(), "Anchor not found")
    }

    /** What the pack says of the camera of the store: known before, and the words that tell later. */
    private fun told(
        story: String,
        line: String = "message(brae, \"The store clock\")",
        bind: String = known(line),
    ): Pair<Boolean, String?> {
        val pack = FilmTitle(story(story), bind).pack()
        val wall = assertNotNull(WallTable.TABLE.of(pack)?.get("depot-wall"))
        assertEquals(1, wall.feeds.count { it.camera.known || it.camera.told != null })
        val store = assertNotNull(wall["store"]).camera
        return store.known to store.told?.let { ((pack.ops[it] as Op.Say).body as Body.Text).text }
    }

    private fun assertFault(
        key: String,
        told: Pair<Any, String>,
        story: String = SAID + WALL,
    ) {
        val bind = known().replace(KNOWN, key)
        val fault: Problem = FilmTitle(story(story), bind).faults().single()
        assertEquals(key, bind.lines()[assertNotNull(fault.ref).line - 1])
        assertEquals(told.first, fault.code)
        assertContains(fault.message, told.second)
    }

    /** The wall and its questions stand in the second evening. */
    private fun season(
        first: String,
        second: String,
        later: String = "",
    ): List<String> {
        val evenings = mapOf(2 to story(second), 3 to QUIET + later)
        val rows =
            evenings.keys.joinToString(
                "",
            ) { "}, {id=\"e$it\", number=$it, file=\"e$it.story\", name=\"Day $it\"" }
        val names = FilmTitle.TITLE.replace("}]", "$rows}]")
        val title = FilmTitle(QUIET + first, "").put("title.toml", names.encodeToByteArray())
        for ((number, text) in evenings) {
            val head = "= EP $number | Day $number | 0${number + 6} Oct 2031 | Somebody was here.\n"
            val whole = "$head$text! 17:30 · Radio · The depot is closed.\n"
            title.put("seasons/s1/e$number.story", whole.encodeToByteArray())
        }
        return title.put("seasons/s1/e2.bind.toml", known().encodeToByteArray()).faults().map { it.message }
    }

    private fun known(line: String = "message(brae, \"The store clock\")") =
        WallText.bind().replace("fast = 240\n", "fast = 240\nknown = '$line'\n")

    private fun story(lines: String) = WallText.STORY.replace(WALL, lines).also { check(lines in it) }

    private fun branch(lines: String) = "% IF WANTED | He wants to see it\n$lines% END\n"

    private companion object {
        const val WALL = "17:20 Brae: Everything that was filmed.\n"
        const val TEXT = "The store clock runs four minutes fast."
        const val SAID = "17:15 Brae: $TEXT\n"
        const val LATER = "17:25 Brae: $TEXT\n"
        const val AT = "at = 'message(brae, \"Everything that was filmed\")'\n"
        const val KNOWN = "known = 'message(brae, \"The store clock\")'"
        const val QUIET = "* 17:10 · You are at the depot · alone\n@ Brae\n17:12 Brae: Good evening.\n"
        const val ASKED =
            "? Do you want to see it?\n- [ok] Show me => Brae: \"Good.\" {WANTED}\n" +
                "- [ok] Leave it => Brae: \"As you like.\"\n"
        val BEFORE = true to null
    }
}
