package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Severity
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.shown
import studio.script.model.ir.EpisodePack
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.play
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FieldBindingTest {
    private fun String.swap(
        old: String,
        new: String,
    ): String {
        assertEquals(ONCE, split(old).size.dec(), "The binding has to hold once: $old")
        return replace(old, new)
    }

    private fun List<EpisodePack>.evening(number: Int): EpisodePack = single { it.header.episode == number }

    @Test
    fun oneGoodSceneOfEachKindIsPacked() {
        val season = fieldTitle(BINDING).season()
        assertEquals(emptyList(), fieldTitle(BINDING).faults())
        val packs = season.episodes.map { it.pack }
        val pack = packs.evening(ONCE)
        val scenes = assertNotNull(FieldTable.TABLE.of(pack)).scenes.mapKeys { pack.interactions[it.key].prompt }
        assertEquals(setOf("Which minute do you keep?", "Where does he go?", "Who stands where?"), scenes.keys)

        val watch = assertIs<FieldBrief.Watch>(scenes.getValue("Which minute do you keep?").brief)
        assertEquals(Triple("The lane", AssetId("lane-view"), FPS), Triple(watch.place, watch.clip, watch.fps))
        val frames = watch.sights.map { it.frame }
        assertEquals(frames.sorted(), frames, "in time, however he wrote them")
        val walk = scenes.getValue("Where does he go?")
        assertEquals(listOf("shop", "bridge"), assertIs<FieldBrief.Follow>(walk.brief).corners.map { it.at })
        val turns = assertIs<FieldTruth.Follow>(walk.truth).corners
        assertEquals(listOf(FieldTruth.Turn("left", true), FieldTruth.Turn("right", false, "the porter")), turns)
        assertIs<FieldTruth.Raid>(scenes.getValue("Who stands where?").truth)

        for ((prompt, scene) in scenes) {
            val options = pack.interactions.single { it.prompt == prompt }.options
            val ends = options.map { assertNotNull(scene.play(assertNotNull(Order.of(it.targets.single())))).degree }
            assertEquals(listOf(Degree.CLEAN, Degree.COSTLY, Degree.LOST), ends, prompt)
        }
    }

    /** A scene belongs to a question of its own evening, so no other pack can carry a word of it. */
    @Test
    fun onlyTheEveningThatPlaysASceneCarriesIt() {
        val packs = fieldTitle(BINDING).season().episodes.map { it.pack }
        for (pack in packs - packs.evening(ONCE)) assertNull(FieldTable.TABLE.of(pack))
        val later = fieldTitle("$FIRST_BINDING\n[[field]]\nat = \"Put a name in the drawer\"\n")
        assertContains(later.faultsOfTheEvening().single(), "e1.bind.toml")

        val line = "! 08:58 · Bus · Line 7 is on time."
        val second = WrittenTitle().change("seasons/s1/e2.story", line to "$FIELD_STORY\n$line")
        val evenings =
            second
                .write("seasons/s1/e2.bind.toml", FIELD_BINDING)
                .season()
                .episodes
                .map { it.pack }
        assertEquals(listOf(evenings.evening(TWO)), evenings.filter { FieldTable.TABLE.of(it) != null })
    }

    /** Two of a kind are quiet. The third one of the season is named where it stands, and nothing is refused. */
    @Test
    fun theThirdSceneOfOneKindIsNamed() {
        val line = "! 08:58 · Bus · Line 7 is on time."

        fun twice() =
            fieldTitle(BINDING)
                .change("seasons/s1/e2.story", line to "$FIELD_STORY\n$line")
                .write("seasons/s1/e2.bind.toml", FIELD_BINDING)
        assertEquals(emptyList(), twice().often())
        val last = "! 09:00 · Bus · Line 7 runs again."
        val thrice =
            twice()
                .change("seasons/s1/e4.story", last to "$FIELD_STORY\n$last")
                .write("seasons/s1/e4.bind.toml", FIELD_BINDING)
                .often()
        val rows =
            FIELD_BINDING
                .lines()
                .withIndex()
                .filter { it.value.startsWith("[[field]]") }
                .map { it.index.inc() }
        assertEquals(rows.map { "e4.bind.toml:$it" }, thrice.map { it.substringBefore(' ') })
        assertContains(thrice.last(), "raid number 3")
    }

    /** The watch shows its clip. So a picture he took there can be a pin, but only below the question. */
    @Test
    fun aPinMayBeAPictureOfTheWatchOnceItIsOver() {
        val pin = "+ P12 | The plate | It shines for four seconds."
        val row = "[[pin]]\nid = \"P12\"\nsource = \"moment(lane-view, 290, 50)\"\ngrant = \"manual\"\n"
        val walk = "? Where does he go?"
        val below = fieldTitle("$BINDING\n$row", FIELD_STORY.swap(walk, "$pin\n$walk"))
        assertEquals(emptyList(), below.faults())
        val fault = fieldTitle("$BINDING\n$row", "$pin\n$FIELD_STORY").faults().single()
        assertContains(fault, "but the watch (e1 line ")
        assertContains(fault, "does not come before it. Put the pin below it")
    }

    private fun WrittenTitle.often(): List<String> =
        season().problems.filter { it.severity == Severity.WARNING && "in a season" in it.message }.map { it.shown() }

    @Test
    fun everyMistakeIsNamedAtItsOwnLine() {
        val unseen =
            (FORM + PLAYED).mapNotNull { mistake ->
                val binding = BINDING.swap(mistake.old, mistake.new)
                val lines = binding.lines()
                val at = lines.indices.filter { mistake.line in lines[it] }.map(Int::inc)
                assertEquals(ONCE, at.size, "One line has to hold: ${mistake.line}")
                val faults = fieldTitle(binding).faultsOfTheEvening()
                val fault = faults.singleOrNull().orEmpty()
                val named = fault.startsWith("e1.bind.toml:${at.single()} ") && mistake.says.all { it in fault }
                "${mistake.new}: $faults".takeUnless { named }
            }
        assertEquals(emptyList(), unseen)
    }

    /** Without the option for a costly end the message names a plan that ends so, and the engine agrees. */
    @Test
    fun theMessageOfAMissingEndNamesAnOrderThatReachesIt() {
        val option = "[[choice.option]]\nat = \"Hurt\"\ntargets = [\"order(gate: three)\"] # hurt\n"
        val story = FIELD_STORY.swap("- [ok] Hurt => Olm: \"One of them is hurt.\"\n", "")
        val binding = BINDING.swap(option, "")
        val fault = fieldTitle(binding, story).faults().single()
        val row = binding.lines().indexOf("[[field]] # raid").inc()
        assertEquals("e1.bind.toml:$row", fault.substringBefore(' '))
        assertContains(fault, "ends costly")
        val named = Regex("order\\((\\w+): (\\w+)\\) ends").find(fault)?.destructured
        val (door, unit) = assertNotNull(named, fault)
        val pack =
            fieldTitle(BINDING)
                .season()
                .episodes
                .map { it.pack }
                .evening(ONCE)
        val raid = assertNotNull(FieldTable.TABLE.of(pack)).scenes.values.single { it.brief is FieldBrief.Raid }
        assertEquals(Degree.COSTLY, raid.play(Order(listOf(Order.Move(door, unit))))?.degree)
    }

    /** An end may lie only behind a window, or only far behind him. The proof has to look there too. */
    @Test
    fun anEndThatIsReachedInOneWayOnlyIsStillFound() {
        val wheel = "[[choice.option]]\nat = \"The wheel\"\ntargets = [\"order(lane-view: 100)\"]\n"
        val inside =
            BINDING
                .swap(wheel, "")
                .swap("from = 100\nto = 199", "from = 280\nto = 400")
                .swap("frame = 120", "frame = 350")
        val dark = FIELD_STORY.swap("- [ok] The wheel => Olm: \"A wheel. Better than nothing.\"\n", "")
        assertContains(fieldTitle(inside, dark).faults().single(), "order(lane-view: 341) ends costly")

        val far = "order(shop: left.near, bridge: right.far)"
        val behind = "[[choice.option]]\nat = \"Behind him\"\ntargets = [\"$far\"]\n"
        val story = FIELD_STORY.swap("- [ok] Behind him => Olm: \"He never turned round.\"\n", "")
        val walk = fieldTitle(BINDING.swap(behind, ""), story)
        assertContains(walk.faults().single(), "$far ends clean")
    }

    @Test
    fun aWindowOfFourSecondsIsLongEnough() {
        assertEquals(emptyList(), fieldTitle(BINDING.swap("to = 199", "to = 195")).faults())
        assertContains(fieldTitle(BINDING.swap("to = 199", "to = 194")).faults().single(), "95 frames")
    }

    @Test
    fun aQuestionWithoutItsSceneIsNamed() {
        val binding = BINDING.substringBefore("[[field]] # raid")
        val line = binding.lines().indexOf("[[choice]] # raid").inc()
        val fault = fieldTitle(binding).faults().single()
        assertEquals("e1.bind.toml:$line", fault.substringBefore(' '))
        assertContains(fault, "Write a [[field]]")
    }

    /** A watch that runs out has kept nothing, which is an order. A walk needs to be told what silence means. */
    @Test
    fun aDeadlineIsFineWhereSilenceHasAnEnd() {
        val watch = BINDING.swap("[[choice]] # watch\n", "[[choice]] # watch\ndeadline = 3\n")
        assertEquals(emptyList(), fieldTitle(watch).faults())
        val walk =
            BINDING
                .swap("[[choice]] # walk\n", "[[choice]] # walk\ndeadline = 3\n")
                .swap("at = \"Gone\"\n", "at = \"Gone\"\nonTimeout = true\n")
        assertEquals(emptyList(), fieldTitle(walk).faults())
    }

    @Test
    fun aPlanWithTooManyOrdersSaysWhereTheProofStopped() {
        val problem = fieldTitle(CROWDED).season().problems.single { "20000" in it.shown() }
        assertEquals(Severity.WARNING, problem.severity)
        assertEquals(emptyList(), fieldTitle(CROWDED).season().errors())
    }

    /** A warning is no fault. It must not hide the ones that stand beside it. */
    @Test
    fun aProofThatStoppedStillNamesWhatIsWrong() {
        val nameless = CROWDED.swap("sign = \"Desk\"", "sign = \" \"")
        assertContains(fieldTitle(nameless).season().errors().single(), "who says it")
        val unmet = fieldTitle(CROWDED.swap("on = \"held.gate\"", "on = \"held.gaet\"")).season()
        assertEquals(emptyList(), unmet.errors(), "that step may come in an order nobody has tried")
        assertTrue(unmet.problems.any { "a call without its step" in it.shown() })
        val scene = CROWDED.substringAfter("[[field]]\nat = \"Where does he go\"").substringBefore("[[choice]] # raid")
        val bare = CROWDED.swap("[[field]]\nat = \"Where does he go\"$scene", "")
        val fault = fieldTitle(bare).season().errors().single()
        assertEquals("e1.bind.toml:${bare.lines().indexOf("[[choice]] # walk").inc()}", fault.substringBefore(' '))
        assertContains(fault, "Write a [[field]]")
    }

    private fun CheckedSeason.errors() = problems.filter { it.severity == Severity.ERROR }.map { it.shown() }

    @Test
    fun anAnswerThatIsNoOrderIsRefusedWhereItStands() {
        for (order in listOf("order(gate)", "order(gate: one: two)", "order(gate: )", "order(gate: one,)")) {
            val fault = fieldTitle(BINDING.swap("order(gate: three)", order)).faults().first()
            assertContains(fault, "Unknown or malformed target $order")
        }
    }

    private companion object {
        const val ONCE = 1
        const val TWO = 2
        const val FOURTH = 4
        const val FPS = 24
        const val TENTH = 10
        const val BARE_WATCH = "[field.watch]\nplace = \"x\"\nclip = \"x\"\nfps = 1\nshots = 1\nsight = []\nwindow = []"
        val FIRST_BINDING = Fixtures.read("titles/_fixtures/p72/$FIELD_FILE")
        val BINDING = "$FIRST_BINDING\n$FIELD_BINDING"

        /** More orders than anybody tries. */
        val CROWDED =
            BINDING.replace(
                "[[field.raid.runner]]",
                (FOURTH..TENTH).joinToString("") {
                    "[[field.raid.unit]]\nid = \"unit$it\"\nsign = \"Unit $it\"\nstrength = 1\nwalk = { gate = 9 }\n"
                } + "[[field.raid.runner]]",
            )
        const val DARK = "[[field.watch.window]] # dark\nfrom = 400\nto = 500\ndegree = \"clean\""
        const val NO_WORDS = "Write the words the player reads"
        const val NO_FILE = "no name of a file"
        const val LISTED = "Take optionDelayMs and optionPolicy out"

        val FORM =
            listOf(
                Mistake("clip = \"lane-view\"", "clip = \"Lane view\"", "Lane view", "small letters"),
                Mistake("place = \"The lane\"", "place = \" \"", "place = \" \"", NO_WORDS),
                Mistake("plan = \"market\"", "plan = \"The market\"", "The market", NO_FILE),
                Mistake("plan = \"shed\"", "plan = \"a/shed\"", "a/shed", NO_FILE),
                Mistake(
                    "purpose = \"He sees the plate himself.\" # watch",
                    "purpose = \" \"",
                    "purpose = \" \"",
                    "what the story needs",
                ),
                Mistake("shots = 3", "shots = 0", "shots = 0", "holds 0", "1 or more"),
                Mistake("to = 199", "to = 180", "[[field.watch.window]] # wheel", "81 frames", "96"),
                Mistake("to = 199", "to = 99", "[[field.watch.window]] # wheel", "ends before it begins"),
                Mistake("frame = 120", "frame = 90", "[[field.watch.window]] # wheel", "in words"),
                Mistake("from = 240", "from = 110", "[[field.watch.window]] # wheel", "in words"),
                Mistake("line = \"A van stops, one wheel", "line = \"\" # \"A van", "line = \"\" #", "no words"),
                Mistake("line = \"Got it.\"", "line = \" \"\nvoice = \"got-it\"", "line = \" \"", "only a sound"),
                Mistake("sight = 1", "sight = 0", "sight = 0", "1 or more"),
                Mistake("patience = 1", "patience = 0", "patience = 0", "1 or more"),
                Mistake("cue = \"He lights a lamp.\"", "cue = \" \"", "cue = \" \"", "cue is empty"),
                Mistake("right = \"right\"", "right = \"back\"", "right = \"back\"", "no way 'back'", "left, right"),
                Mistake(
                    "tool = \"field\" # walk",
                    "tool = \"field\"\ndeadline = 3",
                    "[[choice]] # walk",
                    "onTimeout = true",
                ),
                Mistake("gate = \"Gate\"", "gate = \"Gate\"\nroof = \"Roof\"", "roof = \"Roof\"", "No unit can reach"),
                Mistake("yard = 1", "yard = 1\nyrad = 1", "yrad = 1", "no door 'yrad'", "'yard'"),
                Mistake("doors = [\"gate\"]", "doors = [\"gaet\"]", "doors = [\"gaet\"]", "no door 'gaet'", "'gate'"),
                Mistake("sign = \"Unit 2\"", "sign = \"Unit 1\" # two", "sign = \"Unit 1\" # two", "its own sign"),
                Mistake("frame = 120", "frame = -1", "frame = -1", "0 or more"),
                Mistake("strength = 2 # two", "strength = 0", "strength = 0", "1 or more"),
                Mistake("minute = 2", "minute = -1", "minute = -1", "0 or more"),
                Mistake("from = 100", "from = -1", "from = -1", "0 or more"),
                Mistake("fps = 24", "fps = 0", "fps = 0", "1 or more"),
                Mistake("strength = 3", "strength = 0", "strength = 0", "1 or more"),
                Mistake("yard = 1", "yard = -1", "yard = -1", "0 or more"),
                Mistake("sign = \"Unit 2\"", "sign = \" \"", "sign = \" \"", NO_WORDS),
                Mistake("yard = \"Yard door\"", "yard = \"\"", "yard = \"\"", NO_WORDS),
                Mistake(
                    "lamp.\"\nways = { left = \"To the left\"",
                    "lamp.\"\nways = { left = \"\"",
                    "left = \"\"",
                    NO_WORDS,
                ),
                Mistake("frame = 120", "frame = 120\nstill = \"Wheel 1\"", "still = ", "a name in small letters"),
                Mistake(
                    "line = \"Got it.\"",
                    "line = \"Got it.\"\nvoice = \"Got it\"",
                    "voice = ",
                    "a name in small letters",
                ),
                Mistake(
                    "[[choice]] # watch",
                    "[[choice]] # watch\noptionPolicy = \"always\"",
                    "[[choice]] # watch",
                    LISTED,
                ),
                Mistake("frame = 30", "frame = 250 # again", "frame = 250 # again", "Frame 250", "frame of its own"),
                Mistake("yard = \"Yard door\"", "yard = \"gate \"", "yard = \"gate \"", "reads the same"),
                Mistake(
                    "lamp.\"\nways = { left = \"To the left\"",
                    "lamp.\"\nways = { left = \"to the right\"",
                    "left = \"to the right\"",
                    "reads the same",
                ),
                Mistake("sign = \"Unit 2\"", "sign = \"unit 1 \"", "sign = \"unit 1 \"", "its own sign"),
                Mistake(
                    "[[field.raid.unit]]\nid = \"two\"",
                    "[[field.raid.unit]] # same\nid = \"one\"",
                    "# same",
                    "the same id",
                ),
                Mistake("id = \"two\"", "id = \" \"", "id = \" \"", "by its id"),
                Mistake("eyes = \"the porter\"", "eyes = \"\"", "eyes = \"\"", "leave eyes out"),
                Mistake("doors = [\"gate\"]", "doors = []", "doors = []", "He tries no door"),
                Mistake("degree = \"clean\"", "degree = \"clean\"\n$DARK", "[[field.watch.window]] # dark", "in words"),
                Mistake("field\" # walk", "field\"\noptionDelayMs = 900", "[[choice]] # walk", LISTED),
            )

        val PLAYED =
            listOf(
                Mistake("lane-view: 100", "lane-view: 300", "300", "\"The plate\"", "order(lane-view: 100)"),
                Mistake("gate: one, gate: two", "gate: one, gate: nine", "nine", "no order", "ends clean", "order("),
                Mistake("order(shop: left.far)", "order()", "order()\"] # gone", "no order", "ends lost"),
                Mistake("on = \"held.gate\"", "on = \"held.gaet\"", "held.gaet", "never happens", "'held.gate'"),
                Mistake("line = \"Nobody at", "sign = \"Unit 7\"\nline = \"Nobody at", "Unit 7", "Take the sign out"),
                Mistake("sign = \"Desk\"", "sign = \" \"", "[[field.call]] # open", "who says it"),
                Mistake("\"commit\" # raid", "\"retry\"", "[[choice]] # raid", "resolve = \"commit\""),
                Mistake("[field.raid]\n", "$BARE_WATCH\n[field.raid]\n", "[[field]] # raid", "exactly one"),
                Mistake("Who stands where\" # scene", "Where does he go\" # scene", "# scene", "scene already"),
                Mistake("tool = \"field\" # raid", "tool = \"plan\"", "# scene", "tool = \"field\""),
            )
    }
}
