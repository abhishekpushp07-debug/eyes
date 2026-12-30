package studio.script.compiler

import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.SoundTitle.Companion.season
import studio.script.model.story.SoundTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What is written about a sound is all that somebody has who does not hear it. */
@Suppress("MagicNumber")
internal class SoundMarksTest : SoundFaults() {
    @Test
    fun aMarkLiesInsideTheRecordingAndInALayerItHas() {
        refused("'late' ends at 14.02 s, and 'attic' at 14.0 s", "late", mark("late", 13.0, 14.02, "BEHIND"))
        refused("'attic' has no layer VOICE without a side", "third", mark("third", 13.0, 13.5, "VOICE"))
        refused("'attic' has no layer ROOM on the LEFT side", "third", mark("third", 1.0, 2.0, "ROOM\"\nside = \"LEFT"))
        val open = "layer = \"ROOM\"\ntext = \"A knock\""
        val nowhere = mark("third", 1.0, 2.0, "ROOM").replace(open, open.replace("layer = \"ROOM\"", "side = \"LEFT\""))
        refused("'attic' has no layer for a sound on the LEFT side", "third", nowhere)
    }

    /** Swapped by hand both voices still have a layer, a side and an answer: only the sound itself knows better. */
    @Test
    fun aVoiceIsWrittenOnTheSideFromWhichItComes() {
        val swapped = BINDING.replace("LEFT", "OTHER").replace("RIGHT", "LEFT").replace("OTHER", "RIGHT")
        val faults = faults(binding = swapped)
        val told = listOf("low" to "RIGHT", "high" to "LEFT")
        assertEquals(
            told.map { (id, side) -> "'$id' is written on the $side side of 'attic', but from" },
            faults.map { it.message.substringBefore(" from") + " from" },
        )
        val lines = faults.map { swapped.lines()[assertNotNull(it.ref).line - 1] }
        assertEquals(told.map { (id, _) -> "id = \"$id\"" }, lines)
    }

    /** Two may talk at once for a moment. After that whoever reads would still meet the one who is gone. */
    @Test
    fun aVoiceDoesNotGoOnWhereOnlyTheOtherOneSpeaks() {
        for (end in listOf("7.0", "7.6")) assertEquals(emptyList(), faults(binding = changed("to = 6.1", "to = $end")))
        refused("but from 6.6 to 7.7 s the RIGHT one is louder", "low", changed("to = 6.1", "to = 7.7"))
        // Each of the two has its own side for the longer time.
        refused("but from 6.6 to 11.9 s the RIGHT one is louder", "low", changed("to = 6.1", "to = 11.9"))
        val high = changed("from = 6.6\nto = 13.0", "from = 0\nto = 14")
        refused("but from 0.5 to 5.9 s the LEFT one is louder", "high", high)
        val aside = mark("aside", 2.0, 2.8, "VOICE\"\nside = \"RIGHT")
        refused("but from 2.0 to 2.8 s the LEFT one is louder", "aside", aside)
    }

    @Test
    fun aWordFromTheOtherOneDoesNotCutAVoiceInTwo() {
        fun talked(vararg until: Int) =
            (listOf(500) + until.toList()).zipWithNext().mapIndexed { index, (from, to) ->
                Triple(from, to, if (index % 2 == 0) "LEFT" else "RIGHT")
            } + Triple(6_600, 13_000, "RIGHT")
        assertEquals(emptyList(), faults(voices = talked(2_000, 2_900, 4_000, 5_000, 5_900)))
        val fault = faults(voices = talked(2_000, 2_900, 4_000, 5_100, 5_900)).single()
        assertContains(fault.message, "but from 4.0 to 5.1 s the RIGHT one is louder")
    }

    /** One mark that the phone cannot take costs the player the whole recording, and nobody tells him. */
    @Test
    fun aMarkLastsLongEnoughToBeReadAndThePhoneTakesWhatPasses() {
        for (end in listOf(
            1.0004,
            1.019,
        )) {
            refused("'blink' is over in less than 0.02 s", "blink", mark("blink", 1.0, end, "BEHIND"))
        }
        for ((from, to) in listOf(0.0 to 0.02, 1.0 to 1.0196, 13.98 to 14.0, 13.98 to 14.0004)) {
            val binding = mark("blink", from, to, "BEHIND")
            assertEquals(emptyList(), faults(binding = binding), "$from to $to")
            val benches = SoundTable.of(season(title(binding)).episodes.single().pack).benches
            assertEquals(listOf("attic", "stair", "porch"), benches.map { it.note.value }, "$from to $to")
        }
    }

    @Test
    fun aMarkNeverSaysTheAnswer() {
        val telling = changed("A long high tone", "Near the END, a tone")
        refused("'whistle' says the answer 'Near the end'", "whistle", telling)
        assertEquals(emptyList(), faults(binding = changed("A long high tone", "Near the endless wind, a tone")))
    }

    /** Two rooms lie beside each other with the words of both, while the options name one of them. */
    @Test
    fun noRoomThatCanBeLaidBesideItSaysTheAnswer() {
        refused(
            "'jump' of 'stair' is read beside this recording and says the answer 'The second'",
            "jump",
            changed("The hum trips and goes on", "The second hum trips"),
        )
        val third = changed("Only a thin hiss", "The third hiss")
        refused("'hum' of 'porch' is read beside this recording and says the answer 'The third'", "hum", third)
        assertEquals(emptyList(), faults(binding = changed("Somebody talks fast", "The second one talks fast")))
        val porch = "16:23 Nell: [voice note, 0.14]\n16:23 Nell: \"Nobody is here.\"\n"
        val later = changed(porch, "", SCRIPT).replace("K |", "${porch}K |")
        val told = faults(later, third).map { it.message }
        val beside = told.filter { "is read beside" in it }
        assertEquals(emptyList(), beside, "What comes only after the question lies beside nothing")
        // There is a hole in such a question all the same, and it is told for itself.
        assertEquals(2, told.size, "$told")
    }

    @Test
    fun whatIsHeardHasWordsThatCanBecomeClear() {
        val rain = Regex("""\[\[bench.mark]]\nid = "rain"(\n\w.*)+""")
        refused("The layer BEHIND of 'porch' has no words", "porch", BINDING.replaceFirst(rain, ""))
        val mute = BINDING.replaceFirst(Regex("""\[\[bench.mark]]\nid = "talk"(\n\w.*)+"""), "")
        refused("No mark says when somebody speaks in 'stair'", "stair", mute)
    }

    @Test
    fun aBreakInTheHumIsPutIntoWords() {
        refused("The hum of 'stair' breaks at 6.4 s", "stair", changed("from = 6.4\n", "from = 6.501\n"))
        assertEquals(emptyList(), faults(binding = changed("from = 6.4\n", "from = 6.5\n")))
    }
}
