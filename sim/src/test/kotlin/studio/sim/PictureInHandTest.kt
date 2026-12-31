package studio.sim

import studio.kernel.ProblemCode
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A question about a picture counts only what lies on the phone tonight, for the writer's check, the robot and the phone. */
@Suppress("MagicNumber")
internal class PictureInHandTest : TwoEvenings() {
    /** The phone forgets a deleted picture at midnight, and nobody can point at what his phone has forgotten. */
    @Test
    fun aPictureWhoseDaysEndAtMidnightIsNotInHandAfterIt() {
        fun asked(minute: String): PlaytestResult {
            val late = "@ Nell\n23:50 Nell: Look at my gate.\n$minute Nell: Now tell me.\n$FIND"
            return play("'always'", late, binding = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n"))
        }
        assertEquals(ended, asked("23:55").stops.first(), "its last day")
        val gone = asked("00:10")
        assertEquals(still, gone.stops.first())
        assertEquals(20, gone.found.single().without)
    }

    /** Tonight's gallery holds what tonight's rows bring, and an old conversation keeps only the words of a picture. */
    @Test
    fun aPictureOfTheEveningBeforeIsNotInHandTonight() {
        for ((first, row) in listOf(HELLO to photo(), "$HELLO [photo]" to SENT)) {
            val once = play("'always'", first, FIND, binding = MADE, papers = PAPERS + row)
            assertEquals(listOf(ended, still), once.stops, row)
            assertEquals("s1.e2:3", once.found.single().place)
            val again = play("'always'", first, FIND, binding = MADE + photo(), papers = PAPERS + row)
            assertEquals(listOf(ended, ended), again.stops, row)
        }
    }

    /**
     * The evening comes to its question at five to midnight, and the picture has this one day left. No minute of the story
     * passes while a question waits, so he may read as long as he likes and be wrong as often as he likes.
     */
    @Test
    fun whatHeIsAskedAboutStaysWhileHeReads() {
        val night = "@ Nell\n23:55 Nell: Look at my gate.\n$FIND\n@ Nell\n00:05 Nell: Good."
        val dying = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n")
        val made = EmittedTitle(title("'always'", night, HELLO, dying, PAPERS), folder.newFolder().toPath())
        made.inputs.atItsQuestion(FIRST) {
            repeat(TRIES) {
                read(NIGHT_AND_DAY)
                answer(NOBODY)
                assertTrue(asks && shows("gate"), "after $it tries")
            }
            answer(LORNE)
            assertFalse(asks, "and then he finds it")
            assertFalse(shows("gate"), "after midnight it is gone")
        }
    }

    /** The writer's check, the robot and the phone in his hand say the same of one picture, whether it is there or not. */
    @Test
    fun writerRobotAndPhoneAgreeOnEveryPicture() {
        val night = "@ Nell\n23:50 Nell: Look at my gate.\n%s Nell: Now tell me.\n$FIND"
        val dying = MADE + photo("deleted = \"1 Feb 2031, 10.00\"\n")
        val late = MADE + photo("at = 'message(nell, \"I send you\")'\n")
        val there =
            listOf(
                shown("$HELLO\n$FIND", binding = MADE + photo()),
                shown("$HELLO\n$LIST\n$FIND", binding = late),
                shown("$HELLO [photo]\n$FIND", binding = MADE + SENT),
                shown(night.format("23:55"), binding = dying),
                shown(HELLO, FIND, MADE + photo(), PAPERS + photo()),
            )
        val away =
            listOf(
                shown("$HELLO\n$FIND\n$LIST", binding = late),
                shown(night.format("00:10"), binding = dying),
                shown(HELLO, FIND, MADE, PAPERS + photo()),
                shown("$HELLO [photo]", FIND, MADE, PAPERS + SENT),
            )
        assertEquals(List(there.size) { Triple(true, true, true) }, there, "writer, robot, phone")
        assertEquals(List(away.size) { Triple(false, false, false) }, away, "writer, robot, phone")
    }

    /**
     * The picture of yesterday is called like a word of tonight's bindings, or tonight's film has it among its stills. Neither
     * lays it on the phone, and only on its own page there can he say when it was made.
     */
    @Test
    fun aWordOrAStillOfTonightIsNoPictureInHisHand() {
        fun String.called(name: String) = replace("(gate,", "($name,").replace("\"gate\"", "\"$name\"")
        for (row in listOf(photo(), SENT)) {
            val first = if (row == SENT) "$HELLO [photo]" else HELLO
            for (word in listOf("retry", "resolve")) {
                val away = shown(first, FIND, MADE.called(word), PAPERS + row.called(word), picture = word)
                assertEquals(Triple(false, false, false), away, "$word: writer, robot, phone")
            }
            assertEquals(Triple(false, false, false), shown(first, FIND, MADE + FILM, PAPERS + row), "a still")
            assertEquals(Triple(true, true, true), shown(first, FIND, MADE + FILM + photo(), PAPERS + row), "and a row")
        }
        assertEquals(Triple(false, false, false), shown(HELLO, FIND, MADE + FILM), "only a still")
    }

    /** The card of a clue shows its picture and says nothing about the file. */
    @Test
    fun aPictureOnACardHasNoPageThatSaysWhenItWasMade() {
        val card = "[[art]]\nat = \"pin(P01)\"\nassets = [\"gate\"]\nalt = \"A gate.\"\n"
        val taken = "$HELLO\n+ P01 | The gate | Who has a key.\n$FIND"
        assertEquals(Triple(false, false, false), shown(taken, binding = MADE + card), "writer, robot, phone")
        assertEquals(Triple(true, true, true), shown(taken, binding = MADE + card + photo()), "and a row")
    }

    /** Whether the check lets the question pass, whether the robot can answer it, and whether the picture lies on the phone. */
    private fun shown(
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String,
        papers: String = PAPERS,
        picture: String = "gate",
    ): Triple<Boolean, Boolean, Boolean> {
        val root = title("'always'", first, second, binding, papers)
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        val told = checkSeason(source, source.manifest.seasons.single()).problems
        val made = EmittedTitle(root, folder.newFolder().toPath())
        val robot = Playtest(made.inputs.title, made.episodes, emptyList()).run(20, 1).stops
        val evening = if ("FIND" in second) 1 else 0
        return Triple(
            told.none { it.code == ProblemCode.STORY_ANSWER_ABSENT },
            robot[evening] == ended,
            made.inputs.atItsQuestion(evening) { shows(picture) },
        )
    }

    private companion object {
        const val FIRST = 0
        const val LORNE = 0
        const val NOBODY = 1
        const val TRIES = 3
        const val NIGHT_AND_DAY = 24 * 60
    }
}
