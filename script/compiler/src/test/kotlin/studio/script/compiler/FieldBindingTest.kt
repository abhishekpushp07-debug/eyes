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

internal class FieldBindingTest {
    /** One mistake: what the writer changed, the text on the line to blame, and what he has to read there. */
    private class Mistake(
        val old: String,
        val new: String,
        val line: String,
        vararg val says: String,
    )

    private fun String.swap(
        old: String,
        new: String,
    ): String {
        assertEquals(ONCE, split(old).size.dec(), "The binding has to hold once: $old")
        return replace(old, new)
    }

    private fun title(
        binding: String,
        story: String = FIELD_STORY,
    ) = WrittenTitle()
        .change("seasons/s1/e1.story", BUS to "$story\n$BUS")
        .write(FILE, binding)

    private fun List<EpisodePack>.evening(number: Int): EpisodePack = single { it.header.episode == number }

    @Test
    fun oneGoodSceneOfEachKindIsPacked() {
        val season = title(BINDING).season()
        assertEquals(emptyList(), title(BINDING).faults())
        val packs = season.episodes.map { it.pack }
        val pack = packs.evening(ONCE)
        val scenes = assertNotNull(FieldTable.TABLE.of(pack)).scenes.mapKeys { pack.interactions[it.key].prompt }
        assertEquals(setOf("Which minute do you keep?", "Where does he go?", "Who stands where?"), scenes.keys)

        val watch = scenes.getValue("Which minute do you keep?")
        val brief = assertIs<FieldBrief.Watch>(watch.brief)
        assertEquals(AssetId("lane-view") to FPS, brief.clip to brief.fps)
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
        val packs = title(BINDING).season().episodes.map { it.pack }
        for (pack in packs - packs.evening(ONCE)) assertNull(FieldTable.TABLE.of(pack))
        val later = title("$FIRST_BINDING\n[[field]]\nat = \"CASE · Who had key 3?\"\n")
        // The books of the title say too that they cannot look into this evening.
        assertContains(later.faults().single { "threads.toml" !in it }, "e1.bind.toml")
    }

    @Test
    fun everyMistakeIsNamedAtItsOwnLine() {
        val unseen =
            (FORM + PLAYED).mapNotNull { mistake ->
                val binding = BINDING.swap(mistake.old, mistake.new)
                val lines = binding.lines()
                val at = lines.indices.filter { mistake.line in lines[it] }.map(Int::inc)
                assertEquals(ONCE, at.size, "One line has to hold: ${mistake.line}")
                val faults = title(binding).faults()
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
        val fault = title(binding, story).faults().single()
        val row = binding.lines().indexOf("[[field]] # raid").inc()
        assertEquals("e1.bind.toml:$row", fault.substringBefore(' '))
        assertContains(fault, "ends costly")
        val named = Regex("order\\((\\w+): (\\w+)\\) ends").find(fault)?.destructured
        val (door, unit) = assertNotNull(named, fault)
        val pack =
            title(BINDING)
                .season()
                .episodes
                .map { it.pack }
                .evening(ONCE)
        val raid = assertNotNull(FieldTable.TABLE.of(pack)).scenes.values.single { it.brief is FieldBrief.Raid }
        assertEquals(Degree.COSTLY, raid.play(Order(listOf(Order.Move(door, unit))))?.degree)
    }

    @Test
    fun aWindowOfFourSecondsIsLongEnough() {
        assertEquals(emptyList(), title(BINDING.swap("to = 199", "to = 195")).faults())
        assertContains(title(BINDING.swap("to = 199", "to = 194")).faults().single(), "95 frames")
    }

    @Test
    fun aQuestionWithoutItsSceneIsNamed() {
        val binding = BINDING.substringBefore("[[field]] # raid")
        val line = binding.lines().indexOf("[[choice]] # raid").inc()
        val fault = title(binding).faults().single()
        assertEquals("e1.bind.toml:$line", fault.substringBefore(' '))
        assertContains(fault, "Write a [[field]]")
    }

    /** A watch that runs out has kept nothing, which is an order. A walk needs to be told what silence means. */
    @Test
    fun aDeadlineIsFineWhereSilenceHasAnEnd() {
        val watch = BINDING.swap("[[choice]] # watch\n", "[[choice]] # watch\ndeadline = 3\n")
        assertEquals(emptyList(), title(watch).faults())
        val walk =
            BINDING
                .swap("[[choice]] # walk\n", "[[choice]] # walk\ndeadline = 3\n")
                .swap("at = \"Gone\"\n", "at = \"Gone\"\nonTimeout = true\n")
        assertEquals(emptyList(), title(walk).faults())
    }

    @Test
    fun aPlanWithTooManyOrdersSaysWhereTheProofStopped() {
        val more =
            (FOURTH..TENTH).joinToString("") {
                "[[field.raid.unit]]\nid = \"unit$it\"\nsign = \"Unit $it\"\nstrength = 1\nwalk = { gate = 9 }\n"
            }
        val binding = BINDING.swap("[[field.raid.runner]]", "$more[[field.raid.runner]]")
        val problem = title(binding).season().problems.single { "20000" in it.shown() }
        assertEquals(Severity.WARNING, problem.severity)
        assertEquals(emptyList(), title(binding).season().problems.filter { it.severity == Severity.ERROR })
    }

    @Test
    fun anAnswerThatIsNoOrderIsRefusedWhereItStands() {
        for (order in listOf("order(gate)", "order(gate: one: two)", "order(gate: )", "order(gate: one,)")) {
            val fault = title(BINDING.swap("order(gate: three)", order)).faults().first()
            assertContains(fault, "Unknown or malformed target $order")
        }
    }

    private companion object {
        const val ONCE = 1
        const val FOURTH = 4
        const val FPS = 24
        const val TENTH = 10
        const val FILE = "seasons/s1/e1.bind.toml"
        const val BUS = "! 08:59 · Bus · Line 7 is late again."
        const val BARE_WATCH = "[field.watch]\nclip = \"x\"\nfps = 1\nshots = 1\nsight = []\nwindow = []"
        val FIRST_BINDING = Fixtures.read("titles/_fixtures/p72/$FILE")
        val BINDING = "$FIRST_BINDING\n$FIELD_BINDING"

        val FORM =
            listOf(
                Mistake("clip = \"lane-view\"", "clip = \"Lane view\"", "Lane view", "small letters"),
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
                Mistake("gate = \"Gate\"", "gate = \"Gate\"\nroof = \"\"", "roof = \"\"", "No unit can reach"),
                Mistake("yard = 1", "yard = 1\nyrad = 1", "yrad = 1", "no door 'yrad'", "'yard'"),
                Mistake("doors = [\"gate\"]", "doors = [\"gaet\"]", "doors = [\"gaet\"]", "no door 'gaet'", "'gate'"),
                Mistake("sign = \"Unit 2\"", "sign = \"Unit 1\" # two", "sign = \"Unit 1\" # two", "its own sign"),
                Mistake("frame = 120", "frame = -1", "frame = -1", "0 or more"),
                Mistake("strength = 2 # two", "strength = 0", "strength = 0", "1 or more"),
                Mistake("minute = 2", "minute = -1", "minute = -1", "0 or more"),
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
