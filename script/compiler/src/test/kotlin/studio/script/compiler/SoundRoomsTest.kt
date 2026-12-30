package studio.script.compiler

import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.read.ManifestReader
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What he has in front of him when he is asked, on every road that leads there: the keys of the phone are made of that. */
internal class SoundRoomsTest : SoundFaults() {
    @Test
    fun anAnswerWithTwoRecordingsCanBeGivenAsLongAsOneIsThere() {
        fun names(other: String) = changed("recording(porch)", "recording(porch)\", \"recording($other)")
        assertEquals(emptyList(), told(changed("K |", "${FOURTH}K |", SCRIPT), names("cellar")))
        val late = changed(THIRD, FOURTH, SCRIPT).replace("K |", "${THIRD}K |")
        assertEquals(listOf(NO_THIRD), told(late, names("attic")), "What lies in front of him already is no key")
    }

    /** Whoever waited has the third one, and only who did not wait is asked. */
    @Test
    fun whatIsSaidOnTheOtherRoadOnlyNeverComes() {
        fun only(
            note: String,
            before: String = "",
        ) = changed(note, before + WAITS + on("LATE", note), SCRIPT).replace(ROOMS, on("-LATE", ROOMS))
        assertEquals(listOf(NO_THIRD), told(only(THIRD, FOURTH)))
        assertEquals(listOf(NOT_SECOND, NOT_SECOND), told(only(SECOND)))
        assertEquals(emptyList(), told(changed(ROOMS, on("NEVER", ROOMS), SCRIPT)), "Nobody is ever asked")
    }

    /** What he answered on an earlier evening decides what he gets on this one. */
    @Test
    fun theRoadBeginsWithTheFirstEvening() {
        val script = changed(SECOND, on("-LATE", SECOND), SCRIPT).replace(ROOMS, on("LATE", ROOMS))
        val root = title(BINDING, script).titleDir
        val evenings = root.resolve("title.toml")
        val first = evenings.readText().lines().single { "e1.story" in it }
        evenings.writeText(
            evenings.readText().replace(
                first,
                first + first.replace("e1", "e2").replace("number=1", "number=2"),
            ),
        )
        for (file in listOf("story", "bind.toml")) {
            root.resolve("seasons/s1/e1.$file").moveTo(root.resolve("seasons/s1/e2.$file"))
        }
        root.resolve("seasons/s1/e2.story").writeText(script.replace("EP 1", "EP 2").replace("28 Feb", "29 Feb"))
        root
            .resolve(
                "seasons/s1/e1.story",
            ).writeText(SCRIPT.substringBefore("16:20") + WAITS + "! 16:40" + SCRIPT.substringAfter("! 16:40"))
        assertEquals(listOf(NOT_SECOND, NOT_SECOND), refusals(assertNotNull(ManifestReader.read(root).getOrNull())))
    }

    /** So many answers that nobody can go every road: then nothing is sure, and nothing is called impossible. */
    @Test
    fun whatCannotBeCountedIsNotSure() {
        val flags = List(ROADS) { "F$it" }
        val asked = flags.joinToString("") { WAITS.replace("Do you wait", "Do you wait at $it").replace("LATE", it) }
        assertEquals(listOf(ALONE), told(changed(THIRD, asked + on(flags.joinToString("+"), THIRD), SCRIPT)))
    }

    /** A flag that a wrong answer gives is a flag as well, and what he may leave open he can answer later. */
    @Test
    fun aYesThatComesLaterShowsNothingWhoeverGaveIt() {
        fun asked(again: String) =
            SCRIPT.replace(SECOND, WAITS + on("LATE", SECOND)).replace(
                ROOMS,
                again + on("LATE", ROOMS),
            )
        val clock = listOf(NOT_SECOND)
        assertEquals(clock, told(asked("? Do you go on?\n- [ok] Yes => You go on.\n")), "He waited, so he has it")
        val wrong = "? Do you wait now?\n- [x] Yes => You wait. {LATE}\n- [ok] No => You go. {GONE}\n"
        assertEquals(clock + NOT_SECOND, told(asked(wrong)))
        val open = "[[choice]]\nat = \"Do you wait\"\nresolve = \"optional\"\n"
        assertEquals(clock + NOT_SECOND, told(asked("? Do you go on?\n- [ok] Yes => You go on.\n"), open + BINDING))
    }

    /** What is said to those who stayed stands under a condition of its own each time, as in a call. */
    @Test
    fun whoIsStillThereWasThereBefore() {
        val stays = "? Do you stay?\n- [ok] Yes => You stay.\n- [ok] No => You go. {LATE}\n"
        val twice = changed(THIRD, WAITS + on("-LATE", THIRD), SCRIPT).replace(ROOMS, stays + on("-LATE", ROOMS))
        assertEquals(emptyList(), told(twice))
    }

    @Test
    fun anotherKeyOnEachRoadIsEnough() {
        val roads = WAITS + on("LATE", THIRD) + on("-LATE", FOURTH)
        val either = changed("recording(porch)", "recording(porch)\", \"recording(cellar)")
        assertEquals(emptyList(), told(changed(THIRD, roads, SCRIPT), either))
        assertEquals(listOf(ALONE), told(changed(THIRD, WAITS + on("LATE", THIRD), SCRIPT)))
    }

    /** A room that came to him on one road only is read there all the same, and at no other question. */
    @Test
    fun theWordsOfARoomAreReadWhereItLiesBesideHis() {
        val some = changed(THIRD, WAITS + on("LATE", THIRD), SCRIPT)
        val told = told(some, changed("Only a thin hiss", "The third hiss"))
        assertContains(told.single { it != ALONE }, "'hum' of 'porch' is read beside this recording")
        assertEquals(emptyList(), told(binding = changed("Only a thin hiss", "A hiss, louder near the end")))
    }

    private fun on(
        flags: String,
        text: String,
    ) = "% IF $flags | A way round\n$text$END"

    /** With a fourth recording where the script brings it. */
    private fun told(
        script: String = SCRIPT,
        binding: String = BINDING,
    ): List<String> {
        val bench =
            BINDING
                .substringAfter(
                    "[[art]]\nat = 'message(nell, 16:23",
                ).substringAfter("[[bench]]\nnote = \"porch\"")
        val cellar = "[[bench]]\nnote = \"cellar\"" + bench.substringBefore("[[hour]]")
        val art = "[[art]]\nat = 'message(nell, 16:24, \"[voice note\")'\nassets = [\"cellar\"]\n"
        val more = if (FOURTH in script) art + binding.replace("[[hour]]", "$cellar[[hour]]") else binding
        val source = title(more, script)
        BenchFixture(source.titleDir, "cellar").write()
        return refusals(assertNotNull(ManifestReader.read(source.titleDir).getOrNull()))
    }

    private companion object {
        const val ROADS = 60
        const val SECOND = "16:22 Nell: [voice note, 0.14]\n16:22 Nell: \"I am down here.\"\n"
        const val THIRD = "16:23 Nell: [voice note, 0.14]\n16:23 Nell: \"Nobody is here.\"\n"
        const val FOURTH = "16:24 Nell: [voice note, 0.14]\n16:24 Nell: \"It drips here.\"\n"
        const val WAITS = "? Do you wait?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        const val END = "% END\n"
        const val NO_THIRD = "'The third' has not come by then, so nobody can give this answer"
        const val NOT_SECOND = "The player has not surely got 'stair' at this question"
        const val ALONE = "Only the right recording has surely come, so its key is the answer. Send one more"
        val ROOMS = "? TAPE · Which one" + SCRIPT.substringAfter("? TAPE · Which one").substringBefore("K |")
    }
}
