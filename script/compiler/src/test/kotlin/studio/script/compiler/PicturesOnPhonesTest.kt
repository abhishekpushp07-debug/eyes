package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Ash's phone and Kit's phone, and a picture that lies on one of them, on both or in a file. The question is asked on Kit's. */
@Suppress("MagicNumber") // Lines of the script.
internal class PicturesOnPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    /** Ash has had it since the morning. On Kit's phone it comes one line behind the question, and that one counts. */
    @Test
    fun hersDoesNotCountWhereHisComesLater() {
        val late = told(MADE, photo("ash") + photo("kit", "at = 'message(kit-crew, \"Bye\")'\n")).single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT, late.code)
        assertContains(late.message, "the picture gate comes later or not at all")
        assertEquals(
            emptyList(),
            told(MADE, photo("ash") + photo("kit", "at = 'message(kit-crew, \"I am here\")'\n")),
        )
        val hers = photo("ash", "at = 'message(kit-crew, \"I am here\")'\n")
        val both = told(MADE, hers + photo("kit", "at = 'message(kit-crew, \"Bye\")'\n")).single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT, both.code, "hers has come, and his has not")
    }

    /** The writer hears once that it lies on the other phone, and not in the next line that it never comes. */
    @Test
    fun whatLiesOnTheOtherPhoneIsToldOnce() {
        assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD), told(MADE, photo("ash")).map { it.code })
    }

    /** The papers of the phone app lie on every phone, so he opens the picture there. */
    @Test
    fun aPictureThatIsAFileTooIsReadOnEveryPhone() {
        val file =
            "[[folder]]\nid = \"box\"\nname = \"Box\"\n[[file]]\nid = \"page\"\nfolder = \"box\"\nname = \"Gate\"\n" +
                "kind = \"image\"\ndate = \"1 Jan 2030\"\nimage = \"gate\"\nvisibleFrom = 'always'\n"
        assertEquals(emptyList(), told(MADE, photo("ash"), files = file))
    }

    /** A place in a picture is bound to the phone where the picture came. A comparison lays its two pictures there itself. */
    @Test
    fun aPlaceIsBoundToItsPhoneAndAComparisonIsNot() {
        val art = art("Where", "gate", "4:3") + art("At the gate", "yard", "8:6") + region("left") + region("right")
        val place = "hotspot(yard, left)" to "hotspot(yard, right)"
        val told = told(place.first, art, wrong = place.second).single()
        assertEquals(ProblemCode.STORY_PHONE_NOT_HELD, told.code)
        assertContains(told.message, "lies on 'ash', and the question is asked on 'kit'")
        val compare = "compare\"\nform = \"overlay\"\nearlier = \"gate\"\nlater = \"yard\"\ntapOn = \"yard"
        assertEquals(emptyList(), told(place.first, art, wrong = place.second, tool = compare))
    }

    private fun photo(
        phone: String,
        more: String = "",
    ) = "[[photo]]\nasset = \"gate\"\nphone = \"$phone\"\n${more}made = \"1 Jan 2030, 08.02\"\n"

    private fun art(
        words: String,
        asset: String,
        aspect: String,
    ) = "[[art]]\nat = 'message(ash-kit, \"$words\")'\nassets = [\"$asset\"]\naspect = \"$aspect\"\n"

    private fun region(id: String) =
        "[[art.regions]]\nid = \"$id\"\naltLabel = \"$id\"\ncoords = [${if (id == "left") 0.1 else 0.6}, 0.1, 0.2, 0.2]\n"

    /** What the writer hears of this answer: that it lies on the other phone, or that it is not there yet. */
    private fun told(
        right: String,
        rows: String,
        wrong: String = "message(kit-crew, 09:22, \"Good\")",
        tool: String = "search",
        files: String? = null,
    ): List<Problem> {
        val sent = if ("[[art]]" in rows) " [photo]" else ""
        val hour =
            PhoneRig.HOUR
                .replace("Where?", "Where?$sent")
                .replace("ME: At the gate.", "ME: At the gate.$sent")
                .replace("09:22 Nana: Good.", "09:22 Nana: Good.\n$QUESTION\n09:23 Nana: Bye.")
        val choice =
            "[[choice]]\nat = \"Which one?\"\npresent = \"tool\"\ntool = \"$tool\"\n" +
                "[[choice.option]]\nat = \"This\"\ntargets = ['$right']\n" +
                "[[choice.option]]\nat = \"That\"\ntargets = ['$wrong']\n"
        val root = rig.source(hour, bind = choice + rows).titleDir
        if (files != null) {
            root.resolve("files.toml").writeText(files)
            val images = root.resolve("assets/img/e1").createDirectories()
            Fixtures.repoRoot().resolve("titles/_fixtures/box/box-front.webp").copyTo(images.resolve("gate.webp"))
        }
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val found = Emitter.prepare(source, CompileOptions()).compilation.problems
        assertEquals(emptyList(), found.filter { it.code.name.startsWith("BIND") }, "every row is understood")
        return found.filter { it.code in listOf(ProblemCode.STORY_PHONE_NOT_HELD, ProblemCode.STORY_ANSWER_ABSENT) }
    }

    private companion object {
        const val MADE = "detail(gate, made)"
        const val QUESTION = "? Which one?\n- [ok] This => You look.\n- [x] That => You wait."
    }
}
