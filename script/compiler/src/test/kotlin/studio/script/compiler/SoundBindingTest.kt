package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.script.compiler.SoundTitle.Companion.ATTIC
import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.GONG
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.SoundTitle.Companion.season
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
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class SoundBindingTest : SoundFaults() {
    private val attic = AssetId("attic")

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
    fun aMomentLeavesRoomForAFingerAndHasAMarkThatBeginsThere() {
        fun right(answer: String) = changed("heard(attic, 8.2)", answer)
        refused("half a second on each side", "Where does", right("heard(attic, 8.2, 0.48)"))
        refused("No mark begins at 9.6 s", "Where does", right("heard(attic, 9.6, 0.6)"))
        for (at in listOf(7.7, 8.7)) assertEquals(emptyList(), faults(binding = right("heard(attic, $at)")), "$at")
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
    fun everyAnswerHasWordsAndTheyWaitUntilTheVoiceIsDown() {
        val whole = changed("layer = \"BEHIND\"\n", "")
        val faults = faults(binding = whole).map { it.message }
        assertTrue(faults.any { "'whistle' answers a question. Give it the layer it is in" in it }, "$faults")
        assertTrue(faults.any { "The layer BEHIND of 'attic' has no words that could ever become clear" in it })
        val behind = changed("layer = \"VOICE\"\nside = \"LEFT\"", "layer = \"BEHIND\"")
        refused("No mark is on the LEFT side", "From which", behind)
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

    /** The phone takes its keys from the first option it finds, so a wrong one of another kind can leave him with the wrong keys. */
    @Test
    fun aWrongOptionIsOfTheKindThatItsFormTakes() {
        val swaps =
            listOf(
                Triple("At once", "heard(attic, 0.5)" to "side(attic, right)", "heard(attic, 8.2, 0.5)"),
                Triple("Right", "side(attic, right)" to "heard(attic, 8.2)", "side(attic, left) or side(attic, right)"),
                Triple("16.12", "time(16.12, 16.12)" to "recording(porch)", "time(16.09, 16.09)"),
                Triple("The third", "recording(porch)" to "time(16.12, 16.12)", "recording(...)"),
            )
        for ((label, swap, example) in swaps) {
            val binding = changed(swap.first, swap.second)
            // Whoever is no longer an option is asked about by nobody, which is a hint and no fault.
            val fault = faults(binding = binding).single { it.severity == Severity.ERROR }
            assertContains(fault.message, "'$label' answers in another way")
            assertContains(fault.message, "answered by $example")
            assertEquals("at = \"$label\"", binding.lines()[assertNotNull(fault.ref).line])
        }
    }

    /** For what never came the page has no key, and one key alone is the answer. */
    @Test
    fun aWrongRoomIsOneThatHeCanLayBesideHis() {
        fun told(script: String) = faults(script).map { BINDING.lines()[assertNotNull(it.ref).line] to it.message }
        val third = "16:23 Nell: [voice note, 0.14]\n16:23 Nell: \"Nobody is here.\"\n"
        val found = told(changed(third, "", SCRIPT).replaceFirst("K |", third + "K |"))
        assertEquals(listOf("at = \"TAPE · Which one\"", "at = \"The third\""), found.map { it.first })
        val (alone, option) = found
        assertContains(option.second, "'The third' has not come by then")
        assertContains(alone.second, "Only the right recording has surely come")
        // On one road he has the third, so its answer is no lie. On the other there is one key.
        val asked = "? Do you wait?\n- [ok] Yes => You wait. {SEEN}\n- [ok] No => You go.\n"
        assertEquals(listOf(alone), told(changed(third, "$asked% IF SEEN | A way round\n$third% END\n", SCRIPT)))
    }

    /** The page lays a room beside his. What has none gets no key, and his own recording lies there already. */
    @Test
    fun aWrongRoomHasARoomAndIsNotHisOwn() {
        val lost = "'The third' is not another recording with a room to hear, so nobody can give this answer"
        assertEquals(listOf(lost), refusals(title(changed("recording(porch)", "recording(attic)"))))
        val hum = "[[bench.mark]]\nid = \"hum\"\nfrom = 0\nto = 14\nlayer = \"ROOM\"\ntext = \"Only a thin hiss\"\n"
        val bare = title(changed(hum, ""))
        val sheet = bare.titleDir.resolve("assets/audio/bench/e1/porch-layers.bench.json")
        val whole = sheet.readText()
        val cut = whole.replace(Regex("""\{"kind":"ROOM"[^}]*\},"""), "")
        assertNotEquals(whole, cut)
        sheet.writeText(cut)
        val (alone, option) = refusals(bare).also { assertEquals(2, it.size, "$it") }
        assertContains(alone, "Only the right recording has surely come")
        assertEquals(lost, option)
    }

    /** He says no the first time and yes the second. The same words above two blocks are not the same road. */
    @Test
    fun whatHePassedByIsNotShownBecauseHeSaysYesLater() {
        val third = "16:23 Nell: [voice note, 0.14]\n16:23 Nell: \"Nobody is here.\"\n"
        val asked = "? TAPE · Which one" + SCRIPT.substringAfter("? TAPE · Which one").substringBefore("K |")
        val once = "? Do you wait?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        val again = "? Do you wait now?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        val twice =
            changed(third, "$once% IF LATE | A way round\n$third% END\n", SCRIPT)
                .replace(asked, "$again% IF LATE | A way round\n$asked% END\n")
        assertEquals(emptyList(), refusals(title(script = twice.replace(again, ""))), "He waited, so he has it")
        assertContains(refusals(title(script = twice)).single(), "Only the right recording has surely come")
    }

    /** The last of three is held to it as well as the first one. */
    @Test
    fun everyWrongOptionIsLookedAt() {
        val third = "- [x] The third => No.\n"
        val script = changed(third, "$third- [x] Nobody => No.\n", SCRIPT)
        val binding = "$BINDING[[choice.option]]\nat = \"Nobody\"\ntargets = [\"time(16.12, 16.12)\"]\n"
        val fault = faults(script, binding).single { it.severity == Severity.ERROR }
        assertContains(fault.message, "'Nobody' answers in another way")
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
        val hint = faults(binding = asked).single { it.severity == Severity.WARNING }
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
}
