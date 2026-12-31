package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Two evenings by a tester who tries to lose a picture, and to find one that is not there. */
@Suppress("MagicNumber") // The evenings are counted.
class PictureRoadsTest {
    /** The gallery has forgotten it, but he sent it himself on this evening, and what lies in his chat is in his hand. */
    @Test
    fun aPictureThatHeSendsTonightMakesUpForTheOneThatIsGone() {
        val art = "[[art]]\nat = 'message(tove, \"This is the gate\")'\nassets = [\"gate\"]\n"
        val before = "23:50 ME: This is the gate. [photo]\n00:10 Tove: And now?\n$ASK"
        assertEquals(emptyList(), find(before to art + DYING))
        val after = "23:50 Tove: Hello.\n00:10 Tove: And now?\n$ASK\n@ Tove\n00:12 ME: This is the gate. [photo]"
        val late = find(after to art + DYING).single()
        assertTrue("comes later or not at all" in late, late)
    }

    /** No minute passes while the question waits, so the midnight behind it takes nothing away. */
    @Test
    fun theMidnightBehindTheQuestionTakesNothingAway() {
        val night = "23:50 Tove: Look at the gate.\n$ASK\n@ Tove\n00:10 Tove: Good."
        assertEquals(emptyList(), find(night to DYING))
    }

    /**
     * A film stays in the chat of the evening that sent it, and he can point at a second of it. In a chat it has no page for
     * what stands about it, so he can hand that in only from the gallery.
     */
    @Test
    fun aFilmOfTheEveningBeforeStaysInItsChat() {
        val sent =
            "06:09 Tove: [video, 0.12]" to "[[art]]\nat = 'message(tove, \"[video, 0.12]\")'\nassets = [\"gate\"]\n"
        assertEquals(emptyList(), find(sent, ASK to QUESTION.replace("detail(gate, made)", "moment(gate, 310, 4)")))
        for (evenings in listOf(
            arrayOf(sent, ASK to QUESTION),
            arrayOf("${sent.first}\n$ASK" to sent.second + QUESTION),
        )) {
            val told = find(*evenings).single()
            assertTrue("the picture gate comes on no page that he can open, write its [[photo]]" in told, told)
        }
        assertEquals(emptyList(), find(sent, ASK to ROW + QUESTION))
    }

    /**
     * What stands about a picture he hands in on its own page, in a chat or in the gallery. The still of a film has no such
     * page, so the film of tonight does not make up for the message of yesterday, and a picture of the film alone has none.
     */
    @Test
    fun aStillOfTonightsFilmHasNoPageOfItsOwn() {
        val art = "[[art]]\nat = 'message(tove, \"The gate\")'\nassets = [\"gate\"]\n"
        val sent = find("06:09 Tove: The gate. [photo]" to art, ASK to QUESTION + FILM).single()
        assertTrue("the picture gate comes only in another episode, write its [[photo]] in this one too" in sent, sent)
        val never = find(ASK to QUESTION + FILM).single()
        assertTrue("the picture gate comes on no page that he can open, write its [[photo]]" in never, never)
        assertEquals(emptyList(), find(ASK to ROW + QUESTION + FILM))
    }

    /** A scan and a screenshot are pictures as a photo is: the old chat keeps their words and not them. */
    @Test
    fun aScanOfTheEveningBeforeHasToBeRepeatedToo() {
        for (kind in listOf("photo", "screenshot", "scan")) {
            val told = find("06:09 Tove: The gate. [$kind]" to art("\"gate\""), ASK to QUESTION).single()
            assertTrue(ELSEWHERE in told, "$kind: $told")
        }
    }

    /** Two pictures come with one message, and he is asked about the second one. */
    @Test
    fun bothPicturesOfOneMessageHaveCome() {
        val two = art("\"yard\", \"gate\"") + QUESTION
        val message = "06:09 Tove: The gate. [2 photos]"
        assertEquals(emptyList(), find("$message\n$ASK" to two))
        val late = find("$ASK\n@ Tove\n$message" to two).single()
        assertTrue("the picture gate comes later or not at all" in late, late)
    }

    /**
     * A film lay in the gallery of the evening before, and tonight nobody shows it. The question names it and shows him
     * nothing, and a still of tonight that has its name is another thing.
     */
    @Test
    fun aFilmOfYesterdaysGalleryHasToBeRepeated() {
        val film = "[[photo]]\nasset = \"gate\"\nkind = \"clip\"\n"
        val question = QUESTION.replace("detail(gate, made)", "moment(gate, 310, 4)")
        val first = "06:09 Tove: Look into your gallery." to film
        for (tonight in listOf(question, question + FILM)) {
            val told = find(first, ASK to tonight).single()
            assertTrue(ELSEWHERE in told, told)
            assertEquals(emptyList(), find(first, ASK to film + tonight))
        }
        val shown = FILM.replace("yard", "gate").replace("still = \"gate\"\n", "")
        assertEquals(
            emptyList(),
            find(first, ASK to question.replace("310", "60") + shown),
            "tonight's own file declares the film",
        )
    }

    /** The picture on the card of a clue has places too, and they come with the clue. */
    @Test
    fun aPlaceOnACardComesWithTheCard() {
        val card = "[[art]]\nat = \"pin(P01)\"\nassets = [\"gate\"]\nalt = \"A gate.\"\n$HANDLE"
        val place = card + QUESTION.replace("detail(gate, made)", "hotspot(gate, handle)")
        val clue = "+ P01 | The gate | It is open."
        assertEquals(emptyList(), find("$clue\n$ASK" to place))
        val late = find("$ASK\n@ Tove\n$clue" to place).single()
        assertTrue("the picture gate comes later or not at all" in late, late)
    }

    /** The clue shows the picture on its card before he is asked, and the message that marks its places comes after that. */
    @Test
    fun thePictureOnTheCardOfAClueHasComeWithTheClue() {
        val marked = art("\"gate\"").trimEnd() + "\nalt = \"A gate.\"\n" + HANDLE
        val rows = "[[pin]]\nid = \"P01\"\ncard = \"gate\"\n" + marked
        val place = rows + QUESTION.replace("detail(gate, made)", "hotspot(gate, handle)")
        val message = "06:09 Tove: The gate. [photo]"
        assertEquals(emptyList(), find("+ P01 | The gate | It is open.\n$ASK\n@ Tove\n$message" to place))
        val late = find("$ASK\n@ Tove\n+ P01 | The gate | It is open.\n$message" to place).single()
        assertTrue("the picture gate comes later or not at all" in late, late)
    }

    private fun art(files: String) = "[[art]]\nat = 'message(tove, \"The gate\")'\nassets = [$files]\n"

    private fun find(vararg evenings: Pair<String, String>): List<String> {
        val title = SmallTitle(*evenings.map { "@ Tove\n${it.first}" }.toTypedArray())
        evenings.forEachIndexed { index, (_, rows) -> title.bind(index.inc(), rows) }
        val found = title.with().problems
        assertEquals(emptyList(), found.filter { it.severity == Severity.ERROR })
        return found.filter { it.code == ProblemCode.STORY_ANSWER_ABSENT }.map { "${it.ref?.line} ${it.message}" }
    }

    private companion object {
        const val ELSEWHERE = "the picture gate comes only in another episode, write its [[photo]] in this one too"
        const val HANDLE =
            "[[art.regions]]\nid = \"handle\"\naltLabel = \"The handle\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n"
        const val ASK = "? What came?\n- [ok] The van => Yes.\n- [x] A bus => No."
        const val QUESTION =
            "[[choice]]\nat = \"What came\"\npresent = \"tool\"\ntool = \"search\"\n" +
                "[[choice.option]]\nat = \"The van\"\ntargets = ['detail(gate, made)']\n" +
                "[[choice.option]]\nat = \"A bus\"\ntargets = ['text(\"bus\")']\n"

        // Its thirtieth midnight is the first one of this evening.
        const val DYING =
            "[[photo]]\nasset = \"gate\"\ndeleted = \"30 Jan 2031, 05.02\"\nmade = \"29 Jan 2031, 05.02\"\n$QUESTION"
        const val ROW = "[[photo]]\nasset = \"gate\"\nmade = \"1 Mar 2031, 05.02\"\n"
        const val FILM = """
[[film]]
id = "yard"
size = { frames = 105, fps = 15 }
poster = "yard-poster"
strip = { sheet = "yard-strip", columns = 4, rows = 6, count = 24 }
opening = true
[[film.seen]]
from = 2.0
to = 5.5
text = "The gate stands open."
still = "gate"
"""
    }
}
