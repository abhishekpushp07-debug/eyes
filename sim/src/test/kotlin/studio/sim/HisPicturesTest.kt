package studio.sim

import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pictures by a tester who tries to lose them: on the other phone, in a shut album, on a page of a file, in a film. */
@Suppress("MagicNumber")
internal class HisPicturesTest : TwoEvenings() {
    /** The gallery shows the phone that he has in his hand, and a chat lies on one phone. The other one is not in his hand. */
    @Test
    fun aPictureOnTheOtherPhoneIsNotInHisHand() {
        val shown =
            listOf(
                "" to photo("phone = \"ash\"\n"),
                " [photo]" to SENT.replace("message(nell", "message(ash-nell"),
            )
        val hers = shown.map { (words, row) -> onTwoPhones(words, row, asked = "ash") }
        assertEquals(List(2) { Triple(true, true, true) }, hers, "asked on her phone: writer, robot, phone")
        // Asked on his phone it is refused, so no robot and no phone ever comes there.
        assertEquals(List(2) { false }, shown.map { (words, row) -> passes(twoPhones(words, row, asked = "kit")) })
    }

    /** His clock runs out before the album is open. He gets on, and still the picture was never in his hand. */
    @Test
    fun aPictureInAnAlbumThatStayedShutIsNotInHisHand() {
        val lock = "? UNLOCK · What opens it?\n- [ok] The day => It opens. {OPEN}\n- [x] Leave it => Not now."
        val album = "[[album]]\nid = \"old\"\nname = \"Old\"\n" + photo("album = \"old\"\n")
        val timed = MADE.replace("\"retry\"", "\"commit\"\ndeadline = 60") + "onTimeout = true\n"
        val shut = LOCK.replace("folder = \"shed\"", "album = \"old\"")
        val behind = play("'always'", "$MOVED\n$lock\n$FIND", binding = timed + shut + album)
        assertEquals(ended, behind.stops.first())
        assertEquals(listOf("s1.e1:4, answer 2"), behind.found.single().road)
    }

    /** He can point at the handle once the picture has come, and not a line before. */
    @Test
    fun aPlaceInAPictureComesWithTheMessageThatSendsIt() {
        val handle = "[[art.regions]]\nid = \"handle\"\naltLabel = \"The handle\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n"
        val art = SENT.replace("Look at", "I send you") + handle
        val ask = ASK.replace("line(keys, 2)", "hotspot(gate, handle)")
        assertEquals(true to true, said("$HELLO\n$LIST [photo]\n$FIND", binding = ask + art))
        assertEquals(false to false, said("$HELLO\n$FIND\n@ Nell\n$LIST [photo]", binding = ask + art))
    }

    /** A file that is a picture has a page, and on it stands when it was made. */
    @Test
    fun thePageOfAnOpenFileShowsItsPicture() {
        fun page(gate: String) =
            "'always'\n[[file]]\nid = \"page\"\nfolder = \"shed\"\nname = \"Gate\"\nkind = \"image\"\n" +
                "date = \"3 Mar 2031\"\nimage = \"gate\"\nvisibleFrom = $gate"
        assertEquals(true to true, said("$HELLO\n$FIND", gate = page("'always'")))
        assertEquals(true to true, said("$HELLO\n$LIST\n$FIND", gate = page(AT_LINE)))
        assertEquals(false to false, said("$HELLO\n$FIND\n@ Nell\n$LIST", gate = page(AT_LINE)))
    }

    /** A film keeps its message. What stands about it is asked here, and its message of last evening has no page for that. */
    @Test
    fun writerAndRobotSayTheSameOfAFilmOfTheEveningBefore() {
        val (writer, robot) = said("$HELLO [video, 0.12]", FIND, MADE, PAPERS + SENT)
        assertEquals(robot, writer, "the robot stands still, and the writer hears nothing")
    }

    /** The film of tonight lies in the chat above the question. There too it has no page that says when it was made. */
    @Test
    fun aFilmOfTonightHasNoPageInItsChat() =
        assertEquals(false to false, said("$HELLO [video, 0.12]\n$FIND", binding = MADE + SENT), "writer and robot")

    /** Whether the check lets the question pass, and whether the robot can answer it. */
    private fun said(
        first: String,
        second: String = "10:00 Nell: Good night.",
        binding: String = MADE,
        papers: String = PAPERS,
        gate: String = "'always'",
    ): Pair<Boolean, Boolean> {
        val root = title(gate, first, second, binding, papers)
        val images = root.resolve("assets/img/e1").createDirectories()
        Fixtures.repoRoot().resolve("titles/_fixtures/box/box-front.webp").copyTo(images.resolve("gate.webp"))
        val evening = if ("FIND" in second) 1 else 0
        return passes(root) to
            EmittedTitle(root, folder.newFolder().toPath())
                .let { Playtest(it.inputs.title, it.episodes, emptyList()).run(20, 1).stops[evening] == ended }
    }

    private fun passes(root: Path): Boolean {
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        return checkSeason(source, source.manifest.seasons.single()).problems.none { it.code in absent }
    }

    /** Writer, robot and phone, where the question is asked. */
    private fun onTwoPhones(
        words: String,
        row: String,
        asked: String,
    ): Triple<Boolean, Boolean, Boolean> {
        val root = twoPhones(words, row, asked)
        val made = EmittedTitle(root, folder.newFolder().toPath())
        val robot = Playtest(made.inputs.title, made.episodes, emptyList()).run(20, 1).stops.first() == ended
        return Triple(
            passes(root),
            robot,
            made.inputs.atItsQuestion(0, listOf(ThreadId("$asked-nell"))) { shows("gate") },
        )
    }

    /** Ash's phone and Kit's phone. Nell writes [words] to Ash, and the question about the picture is asked on phone [asked]. */
    private fun twoPhones(
        words: String,
        row: String,
        asked: String,
    ): Path {
        val (hers, his) = if (asked == "ash") "\n$FIND" to "" else "" to "\n$FIND"
        val both =
            "# PHONE: Ash, from 09:50\n$HELLO$words$hers\n# PHONE: Kit, from 11:00\n@ Nell\n11:05 Nell: Now tell me.$his"
        val root =
            title("'always'", both, "# PHONE: Ash, from 09:00\n@ Nell\n10:00 Nell: Good night.", MADE + row, PAPERS)
        root.resolve("cast.toml").writeText(OWNERS)
        root
            .resolve("book")
            .createDirectories()
            .resolve("phones.toml")
            .writeText(PHONES)
        root.resolve("seasons/s1/e2.story").apply { writeText(toFile().readText().replace("Two\n@ Nell\n", "Two\n")) }
        return root
    }

    private companion object {
        val absent = listOf(ProblemCode.STORY_ANSWER_ABSENT, ProblemCode.STORY_PHONE_NOT_HELD)
        const val OWNERS = """
contacts = [{ id = "me", name = "ME", kind = "ME" }, { id = "ash", name = "Ash" }, { id = "kit", name = "Kit" }, { id = "nell", name = "Nell" }]
threads = []
"""
        const val PHONES = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n[[phone]]\nid = \"kit\"\nowner = \"kit\"\n"
    }
}
