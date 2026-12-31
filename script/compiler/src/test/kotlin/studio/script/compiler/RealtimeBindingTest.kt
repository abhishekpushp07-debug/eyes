package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.RealtimeSpan
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A question at a quarter past nine that has until half past, and an evening kept in real time. */
internal class RealtimeBindingTest {
    @get:Rule val folder = TemporaryFolder()

    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    private fun script(vararg lines: String): String = (OPENING + lines + "! Kal.").joinToString("\n")

    private fun compile(
        binding: String,
        vararg lines: String = EVENING,
        title: String = "",
    ): CompiledCalls = fixture.compile(script(*lines), binding, title)

    /** The one thing that is wrong, and the line of the binding that says so. */
    private fun refused(
        binding: String,
        vararg lines: String = EVENING,
        title: String = "",
    ): Pair<String, Int?> {
        val problem = compile(binding, *lines, title = title).errors.single()
        assertContains(problem.ref?.file.orEmpty(), "bind.toml")
        val refusal = refusals.firstOrNull { it in problem.message }
        assertEquals(if (refusal == null) INVALID else ProblemCode.BIND_CALL_INVALID.name, problem.code.name)
        return (refusal ?: INVALID) to problem.ref?.line
    }

    private fun EpisodePack.question(): JsonObject = direction.getValue("choice.${ops.indexOfFirst { it is Op.Ask }}")

    private fun EpisodePack.stretches(): List<RealtimeSpan> = ops.indices.mapNotNull { RealtimeSpan.at(this, it) }

    @Test
    fun secondsStaySeconds() {
        val pack = compile(question("deadline = 8")).also { assertEquals(emptyList(), it.errors) }.pack
        assertEquals(setOf("deadline", "onTimeout"), pack.question().keys)
        assertEquals(JsonPrimitive(QUICK), pack.question()["deadline"])
    }

    @Test
    fun minutesOfTheStoryBecomeSecondsInTheRangeOfTheTitle() {
        fun seconds(
            until: String,
            title: String = "",
        ) = compile(question("deadline = \"$until\""), title = title).pack.question()

        val half = seconds("21:30")
        assertEquals(JsonPrimitive(QUARTER_HOUR_S), half["deadline"])
        assertEquals(JsonPrimitive(at("21:30").epochMinute), half["closesAt"])
        assertEquals(JsonPrimitive(MINUTE_S), seconds("21:16")["deadline"])
        // A quarter to nine in the morning lies behind midnight, and further than the range reaches.
        val morning = seconds("8:45")
        assertEquals(JsonPrimitive(LONGEST_S), morning["deadline"])
        assertEquals(JsonPrimitive((at("8:45") + DAY).epochMinute), morning["closesAt"])
        val slow = "\n[pacing]\nminDeadlineSeconds = 40\nmaxDeadlineSeconds = 40\n"
        assertEquals(JsonPrimitive(OWN_S), seconds("21:30", slow)["deadline"])
    }

    @Test
    fun theBinderMayNameTheSecondsHimself() {
        val fields = compile(question("deadline = \"21:30\"\nseconds = 40")).pack.question()
        assertEquals(setOf("deadline", "closesAt", "onTimeout"), fields.keys)
        assertEquals(JsonPrimitive(OWN_S), fields["deadline"])
        assertEquals(INVALID to FIRST_LINE, refused(question("deadline = 8\nseconds = 40")))
        assertEquals(INVALID to FIRST_LINE, refused(question("seconds = 40", mark = "")))
        assertEquals(INVALID to FIRST_LINE, refused(question("deadline = \"soon\"")))
    }

    @Test
    fun theTimeIsTakenFromTheRoadThatCameLast() {
        val road = arrayOf("% IF HAAN | he agrees", "21:25 Ravi: Aata hoon.", "% END", "? Later", *LATER)
        val binding = "[[choice]]\nat = \"Later\"\ndeadline = \"21:20\"\n" + timeout("Bas")
        assertEquals(PASSED to FIRST_LINE, refused(binding, *EVENING, *road))
        val back = arrayOf("% IF HAAN | he agrees", "21:18 Ravi: Aata hoon.", "% END", "? Later", *LATER)
        assertEquals(emptyList(), compile(binding, *EVENING, *back).errors)
    }

    @Test
    fun aClockThatCannotRunOutWellIsRefused() {
        val retry = question("deadline = 8", more = "resolve = \"retry\"")
        assertEquals(ENDLESS to FIRST_LINE, refused(retry))
        assertEquals(PASSED to FIRST_LINE, refused(question("deadline = \"21:15\"")))
        assertEquals(PASSED to FIRST_LINE, refused(question("deadline = \"21:10\"")))
        val silent = question("deadline = 8", mark = "")
        assertEquals(NOWHERE to FIRST_LINE, refused(silent))
        val idle = question("deadline = 8", more = "resolve = \"optional\"")
        assertEquals(NOWHERE to FIRST_LINE, refused(idle))
    }

    /** These share one code with every other wrong value, so the words have to tell them apart. */
    @Test
    fun whatIsNoClockAtAllSaysWhichValueIsMeant() {
        val asked = "[[stage]]\nat = \"Reply\"\nrealtime = { until = \"21:15\" }\n"
        val said =
            mapOf(
                question("deadline = 8\nseconds = 40") to "seconds belongs to a deadline at a story time",
                question("deadline = \"soon\"") to "Check the TOML value type for choice.deadline",
                anchor("21:00") + "realtime = { cap = 120 }\n" to "Check the TOML value type for stage.realtime",
                asked to "A stretch opens at a message or an event",
            )
        for ((binding, words) in said) assertContains(compile(binding).errors.single().message, words)
        // Nothing has told the time yet, so no minute can lie ahead.
        val first = EVENING.drop(UNTIL_ASKED) + "21:15 Ravi: Aa rahe ho?"
        assertEquals(PASSED to FIRST_LINE, refused(question("deadline = \"21:30\""), *first.toTypedArray()))
    }

    @Test
    fun theShapeOfTheSeasonCompiles() {
        val chapter = stretch("21:00", "21:15", CAP) + stretch("21:20", "21:40") + stretch("21:45", "0:10")
        val pack = compile(chapter, *CHAPTER).also { assertEquals(emptyList(), it.errors) }.pack
        assertEquals(listOf(CAP_MS, null, null), pack.stretches().map { it.capMs })
        val ends = pack.stretches().map { it.endAfter(checkNotNull((pack.ops[it.fromIndex] as Op.Say).at)) }
        assertEquals(listOf(at("21:15"), at("21:40"), at("0:10") + DAY), ends)
    }

    @Test
    fun aStretchThatCannotBeKeptIsRefused() {
        assertEquals(ORDER to FIRST_LINE, refused(stretch("21:00", "21:00", CAP)))
        assertEquals(RANGE to FIRST_LINE, refused(stretch("21:00", "21:15", SHORTEST - TICK)))
        assertEquals(RANGE to FIRST_LINE, refused(stretch("21:00", "21:15", LONGEST + TICK)))
        val second = stretch("21:00", "21:10", CAP).lines().size
        val two = stretch("21:00", "21:10", CAP) + stretch("21:15", "21:30", CAP)
        assertEquals(ENOUGH to second, refused(two))
        val more = "\n[pacing]\ntimedStretches = 2\nmaxStretchSeconds = 200\n"
        val wide = stretch("21:00", "21:10", LONGEST + TICK) + stretch("21:15", "21:30", CAP)
        assertEquals(emptyList(), compile(wide, title = more).errors)
        for (bad in listOf("{ cap = 120 }", "{ until = \"nine\" }", "{ until = \"21:15\", cap = 0 }", "\"21:15\"")) {
            assertEquals(INVALID to FIRST_LINE, refused(anchor("21:00") + "realtime = $bad\n"), bad)
        }
        val unknown = anchor("21:00") + "realtime = { until = \"21:15\", length = 120 }\n"
        assertEquals(INVALID to FIRST_LINE, refused(unknown))
        val asked = "[[stage]]\nat = \"Reply\"\nrealtime = { until = \"21:15\" }\n"
        assertEquals(INVALID to FIRST_LINE, refused(asked))
    }

    @Test
    fun nothingInATimedStretchMayTakeThePlayerAwayOrHoldHimBack() {
        val scene = arrayOf("21:00 Ravi: Raat.", "* 21:05 · You are at the gate · alone", "@ Ravi", "21:15 Ravi: Aao.")
        assertEquals(AWAY to FIRST_LINE, refused(stretch("21:00", "21:15", CAP), *scene))
        assertEquals(emptyList(), compile(stretch("21:00", "21:15"), *scene).errors)
        assertEquals(emptyList(), compile(stretch("21:00", "21:05", CAP), *scene).errors)

        val retry = question("", mark = "", more = "resolve = \"retry\"")
        val held = stretch("21:00", "21:20", CAP)
        assertEquals(HELD to FIRST_LINE, refused(held + retry))
        assertEquals(emptyList(), compile(stretch("21:00", "21:20") + retry).errors)
        assertEquals(emptyList(), compile(stretch("21:00", "21:15", CAP) + retry).errors)
    }

    @Test
    fun aRowOfASceneAndAPageCountToo() {
        val gate = "* 21:05 · You are at the gate · alone"
        // Before the first chat is opened the story has only the scene.
        val rain = listOf(OPENING.first(), gate, "* 21:06 · Baarish.", "@ Ravi", "21:15 Ravi: Aao.", "! Kal.")
        val scene = "[[stage]]\nat = 'event(\"21:06\")'\nrealtime = { until = \"21:15\", cap = 120 }\n"
        val away = fixture.compile(rain.joinToString("\n"), scene).errors
        assertContains(away.single().message, AWAY)
        assertEquals(FIRST_LINE, away.single().ref?.line)

        val ledger = "\n[[apps]]\nid = \"book\"\nkind = \"ledger\"\nlabel = \"Book\"\n"
        val page = arrayOf("21:00 Ravi: Raat.", "K | Kaun aaya? [Ravi]", "@ Ravi", "21:15 Ravi: Aao.")
        val held = stretch("21:00", "21:15", CAP)
        assertEquals(HELD to FIRST_LINE, refused(held, *page, title = ledger))
    }

    @Test
    fun aStretchEndsWhereTheNextOneBegins() {
        val calm = stretch("21:00", "21:40", CAP) + stretch("21:15", "21:40")
        val retry = question("", mark = "", more = "resolve = \"retry\"")
        assertEquals(emptyList(), compile(calm + retry).errors)
    }

    @Test
    fun aForwardedMessageWithALineUnderItOpensOneStretch() {
        val rows = arrayOf("21:00 Ravi: [forwarded: 3 messages] Dekho.", "21:15 Ravi: Aao.")
        val compiled = compile(stretch("21:00", "21:15", CAP), *rows)
        assertEquals(emptyList(), compiled.errors)
        assertEquals(listOf(CAP_MS, CAP_MS), compiled.pack.stretches().map { it.capMs })
    }

    @Test
    fun aProofWithPatienceMayCloseWithoutAnAnswer() {
        val patient = question("deadline = 8", mark = "", more = "resolve = \"patience\"")
        assertEquals(emptyList(), compile(patient).errors)
    }

    @Test
    fun aTitleWithoutClocksIsWhatItWas() {
        val plain = compile("").pack
        val bound = compile(stretch("21:00", "21:15", CAP) + question("deadline = \"21:30\"")).pack
        assertEquals(plain.header.structureHash, bound.header.structureHash)
        assertEquals(plain.ops, bound.ops)
        assertNull(plain.direction.values.firstOrNull { it.keys.any(NEW::contains) })
    }

    private fun question(
        time: String,
        mark: String = timeout("Nahi"),
        more: String = "",
    ): String = "[[choice]]\nat = \"Reply\"\n$more\n$time\n$mark"

    private fun timeout(option: String): String = "[[choice.option]]\nat = \"$option\"\nonTimeout = true\n"

    private fun anchor(time: String): String = "[[stage]]\nat = 'message(ravi, $time, \"\")'\n"

    private fun stretch(
        from: String,
        until: String,
        cap: Int? = null,
    ): String = anchor(from) + "realtime = { until = \"$until\"${cap?.let { ", cap = $it" }.orEmpty()} }\n"

    private fun at(clock: String): StoryInstant =
        StoryInstant(StoryDate(YEAR, MONTH, NIGHT), checkNotNull(StoryClock.parse(clock).getOrNull()))

    private companion object {
        val OPENING = listOf("= EP 1 | Ek | 2 Jan 2030 | Raat lambi hai aur koi sota nahi.", "@ Ravi")
        val EVENING =
            arrayOf(
                "21:00 Ravi: Raat.",
                "21:15 Ravi: Aa rahe ho?",
                "? Reply",
                "- [ok] Haan => Ravi: \"Chalo.\" {HAAN}",
                "- [ok] Nahi => Ravi: \"Theek.\"",
            )
        val LATER = arrayOf("- [ok] Bas => Ravi: \"Theek.\"", "- [ok] Aur => Ravi: \"Chalo.\"")
        val CHAPTER = listOf("21:00", "21:15", "21:20", "21:45").map { "$it Ravi: Suno $it." }.toTypedArray()
        val NEW = setOf("deadline", "closesAt", "seconds", RealtimeSpan.FIELD)

        // What the writer reads. Our phase has one code for all of it.
        const val INVALID = "BIND_INVALID"
        const val ENDLESS = "cannot run out"
        const val PASSED = "has passed when"
        const val NOWHERE = "Mark the option"
        const val ORDER = "in the minute it begins"
        const val RANGE = "lasts 60 to 150 seconds"
        const val ENOUGH = "already keeps real time"
        const val AWAY = "away from the phone"
        const val HELD = "waits for the right answer"
        val refusals = listOf(ENDLESS, PASSED, NOWHERE, ORDER, RANGE, ENOUGH, AWAY, HELD)
        const val FIRST_LINE = 1
        const val UNTIL_ASKED = 2
        const val QUICK = 8
        const val MINUTE_S = 33
        const val QUARTER_HOUR_S = 56
        const val LONGEST_S = 90
        const val OWN_S = 40
        const val CAP = 120
        const val CAP_MS = 120_000L
        const val SHORTEST = 60
        const val LONGEST = 150
        const val TICK = 1
        const val DAY = 1_440L
        const val YEAR = 2030
        const val MONTH = 1
        const val NIGHT = 2
    }
}
