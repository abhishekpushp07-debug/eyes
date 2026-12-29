package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.script.compiler.SoundTitle.Companion.ATTIC
import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.GONG
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.SoundTitle.Companion.season
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.bindFiles
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.check.Shown
import studio.script.compiler.check.SoundRules
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class SoundBindingTest {
    @get:Rule val temporary = TemporaryFolder()

    private val attic = AssetId("attic")

    private fun title(
        binding: String = BINDING,
        script: String = SCRIPT,
        breaks: List<Long> = listOf(6_400),
    ) = SoundTitle(temporary.newFolder().toPath()).write(script, binding, breaks)

    private fun faults(
        script: String = SCRIPT,
        binding: String = BINDING,
        breaks: List<Long> = listOf(6_400),
    ): List<Problem> {
        val source = title(binding, script, breaks)
        val season = season(source, SeasonRules(emptyList(), emptyList()))
        val broken = season.problems.filter { it.code.name.startsWith("BIND_") }
        assertEquals(emptyList(), broken)
        return SoundRules.check(SeasonInput(source, season.tree, season.episodes))
    }

    /** One fault, in words of its own, at the line that holds [at]. */
    private fun refused(
        words: String,
        at: String,
        binding: String = BINDING,
        script: String = SCRIPT,
    ) {
        val fault = faults(script, binding).single()
        assertEquals(ProblemCode.BIND_BENCH_INVALID, fault.code)
        assertContains(fault.message, words)
        val lines = binding.lines().drop(assertNotNull(fault.ref).line - 1)
        assertContains(if (lines.first() == "[[choice]]") lines[1] else lines.first(), at)
    }

    private fun changed(
        old: String,
        new: String,
        text: String = BINDING,
    ): String = text.replaceFirst(old, new).also { check(it != text) { old } }

    @Test
    fun theFourFormsBindAndThePhoneGetsWhatWasWrittenAndWhatWasMeasured() {
        assertEquals(emptyList(), faults())
        val pack = season(title()).episodes.single().pack
        val answers = pack.interactions.map { asked -> asked.options.map { it.targets.first() } }
        val time = StoryClock(16 * 60 + 11)
        assertEquals(listOf(Moment(attic, 410, within = 25), Moment(attic, 25, within = 25)), answers[0])
        assertEquals(listOf(Target.Hotspot(attic, "left"), Target.Hotspot(attic, "right")), answers[1])
        assertEquals(Target.Time(time, time), answers[2].first())
        assertEquals(Target.File(AssetId("stair")), answers[3].first())
        val table = SoundTable.of(pack)
        val (first, second, _) = table.benches
        assertEquals(listOf("attic", "attic-layers"), listOf(first.note, first.file).map { it.value })
        assertEquals(listOf(SoundSide.LEFT, SoundSide.RIGHT), first.marks.take(2).map(first::side))
        val sound = first.marks.last()
        assertEquals(listOf(8_200L, 11_000L), listOf(sound.fromMs, sound.toMs))
        assertEquals(LayerKind.BEHIND, first.layer(sound)?.kind)
        assertEquals(AssetId("stair"), second.note)
        assertEquals("gong", table.hours.single().id)
        assertTrue(BINDING.lines().none { "bench" in it && "layers" in it })
    }

    @Test
    fun aRecordingIsAnAnswerInATitleThatHasFoldersToo() {
        val root = title().titleDir
        root.resolve("files.toml").writeText("[[folder]]\nid = 'papers'\nname = 'Papers'\n")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val assets = AssetManifest.collect(source)
        assertIs<Outcome.Ok<*>>(source.bindFiles(listOf(season(source)), assets, release = false))
    }

    @Test
    fun aRecordingMustReachThePlayer() {
        refused(
            "No message of this episode carries 'porch'",
            "note = \"porch\"",
            changed("assets = [\"porch\"]", "assets = [\"stair\"]"),
        )
        val late = changed("16:21 Nell: [voice note, 0.14]\n16:21 Nell: \"I am up here.\"\n", "", SCRIPT)
        val faults = faults(late.replaceFirst("K |", "$ATTIC\nK |")).map { it.message }
        assertEquals(List(3) { "The player has not surely got 'attic' at this question" }, faults)
        val third = SCRIPT.replaceFirst("16:22 Nell: [voice", "% IF SEEN | A way round\n16:22 Nell: [voice")
        val hidden = faults(third.replaceFirst("16:23 Nell: [voice", "% END\n16:23 Nell: [voice")).map { it.message }
        assertEquals(List(2) { "The player has not surely got 'stair' at this question" }, hidden)
    }

    @Test
    fun aMarkLiesInsideTheRecordingAndInALayerItHas() {
        refused("'late' ends at 14.02 s, and 'attic' at 14.0 s", "late", mark("late", 13.0, 14.02, "BEHIND"))
        refused("'attic' has no layer VOICE without a side", "third", mark("third", 13.0, 13.5, "VOICE"))
        refused("'attic' has no layer ROOM on the LEFT side", "third", mark("third", 1.0, 2.0, "ROOM\"\nside = \"LEFT"))
    }

    /** Swapped by hand both voices still have a layer, a side and an answer: only the sound itself knows better. */
    @Test
    fun aVoiceIsWrittenOnTheSideFromWhichItComes() {
        val swapped = BINDING.replace("LEFT", "OTHER").replace("RIGHT", "LEFT").replace("OTHER", "RIGHT")
        val faults = faults(binding = swapped)
        val told = listOf("low" to "RIGHT", "high" to "LEFT")
        assertEquals(
            told.map { (id, side) ->
                "'$id' is written on the $side side of 'attic', and there the other one is louder"
            },
            faults.map { it.message },
        )
        val lines = faults.map { swapped.lines()[assertNotNull(it.ref).line - 1] }
        assertEquals(told.map { (id, _) -> "id = \"$id\"" }, lines)
        assertEquals(emptyList(), faults(binding = changed("to = 6.1", "to = 7.0")), "a mark may reach over a little")
    }

    @Test
    fun aMarkNeverSaysTheAnswer() {
        val telling = changed("A long high tone", "Near the END, a tone")
        refused("'whistle' says the answer 'Near the end'", "whistle", telling)
        assertEquals(emptyList(), faults(binding = changed("A long high tone", "Near the endless wind, a tone")))
    }

    @Test
    fun aMomentLeavesRoomForAFingerAndHasAMarkThatBeginsThere() {
        fun right(answer: String) = changed("heard(attic, 8.2)", answer)
        refused("half a second on each side", "Where does", right("heard(attic, 8.2, 0.48)"))
        refused("No mark begins at 9.6 s", "Where does", right("heard(attic, 9.6, 0.6)"))
        assertEquals(emptyList(), faults(binding = right("heard(attic, 8.7)")))
        refused("answered by heard(attic, 8.2, 0.5)", "Where does", right("heard(stair, 8.2)"))
    }

    @Test
    fun aPlaceBelongsToOneOptionAndToTheRecording() {
        fun wrong(
            at: String,
            note: String = "attic",
        ) = changed("heard(attic, 0.5)", "heard($note, $at)")
        refused("'At once' reaches into the place of the right option", "Where does", wrong("9.2"))
        for (outside in listOf(wrong("14"), wrong("8.2", "stair"))) {
            refused("'At once' names a place outside 'attic'", "Where does", outside)
        }
        for (at in listOf("9.22", "13.99")) assertEquals(emptyList(), faults(binding = wrong(at)), at)
    }

    @Test
    fun aPlaceIsWrittenInSecondsOfARecordingOnTheBench() {
        val scope = TargetScope(firstAnchors, bindingFile("[[bench]]\nnote = \"attic\"\n"), emptySet())

        fun read(raw: String) = scope.target(raw, SourceRef("a.toml", 1))
        assertEquals(Moment(attic, 410, within = 75), read("heard(attic, 8.2, 1.5)"))
        assertEquals(Moment(attic, 0, within = 25), read("heard(attic, 0)"))
        val wrong =
            listOf("8.2s", "0:08", "-1", "1e2", "8.", ".5", "", "8.2, x", "8.2, 0.5, 1").map { "heard(attic, $it)" }
        for (raw in wrong + listOf("heard(attic)", "heard()", "heard(stair, 8.2)")) assertNull(read(raw), raw)
    }

    @Test
    fun everyAnswerHasWordsAndTheyWaitUntilTheVoiceIsDown() {
        val whole = changed("layer = \"BEHIND\"\n", "")
        val faults = faults(binding = whole).map { it.message }
        assertTrue(faults.any { "'whistle' answers a question. Give it the layer it is in" in it }, "$faults")
        assertTrue(faults.any { "The layer BEHIND of 'attic' has no words that could ever become clear" in it })
        val behind = changed("layer = \"VOICE\"\nside = \"LEFT\"", "layer = \"BEHIND\"")
        refused("No mark is on the LEFT side", "From which", behind)
    }

    @Test
    fun whatIsHeardHasWordsThatCanBecomeClear() {
        refused(
            "The layer BEHIND of 'stair' has no words that could ever become clear",
            "stair",
            BINDING.replace(GONG, "from = 9.50\nto = 9.51"),
        )
        val mute = BINDING.replaceFirst(Regex("""\[\[bench.mark]]\nid = "talk"(\n\w.*)+"""), "")
        refused("No mark says when somebody speaks in 'stair'", "stair", mute)
    }

    @Test
    fun aBreakInTheHumIsPutIntoWords() {
        refused("The hum of 'stair' breaks at 6.4 s", "stair", changed("from = 6.4\n", "from = 6.501\n"))
        assertEquals(emptyList(), faults(binding = changed("from = 6.4\n", "from = 6.5\n")))
    }

    @Test
    fun anHourIsSeenBeforeItIsNeeded() {
        val line = "16:20 Nell: The gong goes at 16:12.\n"
        val gone = changed(line, "", SCRIPT)
        refused("has not surely seen the source of this hour", "The gong", script = gone.replace("K |", "$line\nK |"))
        val block = "% IF SEEN | A way round\n$line% END\n"
        val skipped = changed(line, block, SCRIPT)
        refused("has not surely seen the source of this hour", "The gong", script = skipped)
        val asked = SCRIPT.substringAfter("? TAPE · From").substringAfter("No.\n").substringBefore("? TAPE · Which")
        val together = changed(asked, "% IF SEEN | A way round\n$asked% END\n", skipped)
        assertEquals(emptyList(), faults(together), "Whoever is asked has gone the way on which the line stands")
    }

    @Test
    fun anHourHasASourceThePhoneLooksFor() {
        val typed = "'message(nell, \"The gong\")'"
        for (other in listOf("thread(nell)", "app(files)", "contact(nell)", "heard(stair, 9.5)")) {
            refused("The hour 'gong' never appears on the phone", "source = ", changed(typed, "\"$other\""))
        }
        val pin = Target.Pin(PinId("P01"))
        val rows = listOf(Target.Line(attic, 1), LogRowTarget(attic, 1))
        for (one in rows + listOf(Target.Hotspot(attic, "door"), pin, Target.File(attic))) {
            assertTrue(Shown.looksFor(one), "$one")
        }
    }

    @Test
    fun theHourAndTheMarkLeadToTheMinuteAskedFor() {
        refused(
            "No [[hour]] laid on the mark with its id makes 'stair' begin at 16:10",
            "When did",
            BINDING.replace("16.11, 16.11", "16.10, 16.10"),
        )
        refused(
            "laid on the mark with its id",
            "When did",
            changed("[[hour]]\nid = \"gong\"", "[[hour]]\nid = \"bell\""),
        )
        for (edge in listOf("from = 0.3\nto = 0.8", "from = 9.5\nto = 59.7")) {
            val words = "With the hour half a second beside the sound 'stair' no longer begins at 16:11"
            refused(words, "When did", BINDING.replace(GONG, edge))
        }
    }

    @Test
    fun aQuestionNamesItsFormAndItsRecording() {
        refused("moment, side, clock or rooms", "From which", changed("form = \"side\"", "form = \"left\""))
        refused(
            "Name the recording this question is about",
            "From which",
            changed("reference = \"attic\"\nform = \"side\"", "form = \"side\""),
        )
        refused("answered by side(attic, left)", "From which", changed("side(attic, left)", "recording(stair)"))
        refused("answered by time(", "When did", changed("time(16.11, 16.11)", "recording(attic)"))
        refused("answered by time(", "When did", changed("time(16.11, 16.11)", "time(16.10, 16.11)"))
        refused("answered by recording(...)", "Which one", changed("recording(stair)", "recording(attic)"))
        val open = changed("[[choice.option]]\nat = \"16.12\"\ntargets = [\"time(16.12, 16.12)\"]\n", "")
        refused("lays the whole list open", "When did", open)
    }

    /** Not wrong: he may still open it from its note. But whoever wrote it may have forgotten to ask. */
    @Test
    fun aBenchWithoutAQuestionIsNamedAndStopsNobody() {
        val asked = changed("recording(porch)", "recording(attic)")
        val hint = faults(binding = asked).single()
        assertEquals(Severity.WARNING, hint.severity)
        assertContains(hint.message, "No question is about 'porch'")
        assertContains(asked.lines()[assertNotNull(hint.ref).line - 1], "porch")
    }

    @Test
    fun aRecordingThatIsNotWholeIsReportedOnceAndItsQuestionsStayQuiet() {
        val source = title(breaks = emptyList())
        BenchFixture.put(
            source.titleDir.resolve("assets/audio/bench/e1/attic-layers.ogg"),
            BenchFixture.opus(1, 14_000),
        )
        val problems = season(source).problems
        val file = problems.single { it.code == ProblemCode.ASSET_INVALID }
        assertContains(file.message, "attic-layers.ogg has 1 of 5 channels")
        assertTrue(problems.none { it.code == ProblemCode.BIND_BENCH_INVALID })
    }

    private fun mark(
        id: String,
        from: Double,
        to: Double,
        layer: String,
    ): String {
        val row = "[[bench.mark]]\nid = \"$id\"\nfrom = $from\nto = $to\nlayer = \"$layer\"\ntext = \"A knock\"\n\n"
        return changed("[[bench]]\nnote = \"stair\"", "$row[[bench]]\nnote = \"stair\"")
    }
}
