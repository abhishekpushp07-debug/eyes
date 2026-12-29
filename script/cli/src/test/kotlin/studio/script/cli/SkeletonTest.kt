package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.LooseSeason
import studio.script.cli.story.Skeleton
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.Vocab
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SkeletonTest {
    @get:Rule val temporary = TemporaryFolder()
    private val titles = Path.of(System.getProperty("user.dir")).resolve("../../titles").normalize()
    private val root: Path by lazy { temporary.newFolder("lamp").toPath() }
    private val plain = Vocab(quotedSpeech = true)

    /** Moves chapters into a new title the way the command does: the sealed bytes, then what is missing beside them. */
    private fun moveIn(
        chapters: List<Path>,
        vocab: Vocab = plain,
    ): LooseSeason {
        val season = root.resolve("seasons/s1").createDirectories()
        val files = chapters.mapIndexed { index, file -> ChapterFile(index + 1, file) }
        files.forEach { it.file.copyTo(season.resolve(it.name), overwrite = true) }
        return LooseSeason.read(files, vocab)
    }

    private fun write(files: Map<String, String>) =
        files.forEach { (path, text) ->
            root.resolve(path).also { it.parent.createDirectories() }.writeText(text)
        }

    private fun read(): TitleSource = ManifestReader.read(root).let { assertNotNull(it.getOrNull(), "$it") }

    private fun errors(): List<String> {
        val source = read()
        val season = checkSeason(source, source.manifest.seasons.single())
        // The chapters may be anybody's, so a failing test names codes and places only.
        return season.problems
            .filter {
                it.severity == Severity.ERROR
            }.map { "${it.code} ${it.ref?.file}:${it.ref?.line}" }
    }

    private fun chapter(
        number: Int,
        body: String,
    ): Path =
        temporary.newFile("c$number.txt").toPath().also {
            it.writeText("= EP $number | Name | 3 Mar 2031 | What happens\n\n$body\n\n! The end\n")
        }

    @Test
    fun thePracticeChaptersCompileWithNothingWrittenByHand() {
        val practice = assertNotNull(ManifestReader.read(titles.resolve("tareekh")).getOrNull())
        val chapters = (1..6).map { titles.resolve("tareekh/seasons/s1/e$it.txt") }
        val season = moveIn(chapters, practice.manifest.vocab)
        write(Skeleton.of(season, TitleId("lamp")))
        assertEquals(emptyList(), errors())
        assertEquals(emptyMap<String, String>(), Skeleton.missing(read(), season))
    }

    @Test
    fun theLongestDayGetsItsPhonesAndTheirOwners() {
        val season = moveIn(listOf(titles.resolve("_fixtures/big/seasons/s1/e1.story")), big().manifest.vocab)
        val files = Skeleton.of(season, TitleId("lamp"))
        write(files)
        assertEquals(emptyList(), errors())
        assertEquals(3, files.getValue("book/phones.toml").lines().count { it == "[[phone]]" })
        assertEquals(emptyMap<String, String>(), Skeleton.missing(read(), season))
    }

    private fun big() = assertNotNull(ManifestReader.read(titles.resolve("_fixtures/big")).getOrNull())

    @Test
    fun aNewSenderInANewChapterIsOneRowAndNothingElseMoves() {
        val first = chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.")
        write(Skeleton.of(moveIn(listOf(first)), TitleId("lamp")))
        val typed =
            root.resolve("cast.toml").readText().replace("name = \"Rue\"", "name = \"Rue\" # my own hand") +
                "# and my own end"
        root.resolve("cast.toml").writeText(typed)
        val second = chapter(2, "@ Rue\n\n10:00 Rue: Me again.\n10:01 Wendel: And me.")
        val added = Skeleton.missing(read(), moveIn(listOf(first, second)))
        assertEquals(setOf("title.toml", "cast.toml", "seasons/s1/e2.bind.toml"), added.keys)
        assertTrue(added.getValue("cast.toml").startsWith(typed + "\n"))
        val rows = added.getValue("cast.toml").removePrefix(typed)
        assertEquals(1, rows.lines().count { it.startsWith("[[") })
        assertTrue("name = \"Wendel\"" in rows)
        val before = root.resolve("title.toml").readBytes().decodeToString()
        assertEquals(
            "[[seasons.episodes]]",
            added
                .getValue("title.toml")
                .removePrefix(before)
                .trim()
                .lines()
                .first(),
        )
        write(added)
        assertEquals(emptyList(), errors())
        assertEquals(
            2,
            read()
                .manifest.seasons
                .single()
                .episodes.size,
        )
    }

    @Test
    fun whatOnlyTheWriterKnowsIsAskedUntilTheMarkIsGone() {
        val files =
            Skeleton.of(
                moveIn(listOf(chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi."))),
                TitleId("lamp"),
            )
        val open = Skeleton.open(files)
        assertEquals(setOf(ProblemCode.STORY_TITLE_OPEN.name), open.map { it.code }.toSet())
        assertEquals(mapOf("title.toml" to 3, "cast.toml" to 1), open.groupingBy { it.ref.file }.eachCount())
        val line = open.first().ref
        assertTrue(files.getValue(line.file).lines()[line.line - 1].startsWith("name = \"Lamp\""))
        val answered = files.mapValues { (_, text) -> text.replace(Regex(" # \\?.*"), "") }
        assertEquals(emptyList(), Skeleton.open(answered))
    }

    @Test
    fun namesThatMakeTheSameIdStayTwoPeople() {
        val body = "@ GROUP · All\n\n10:00 Rue: One.\n10:01 Rue!: Two.\n10:02 रूए: Three.\n10:03 ME: Four."
        write(Skeleton.of(moveIn(listOf(chapter(1, body))), TitleId("lamp")))
        val cast = read().cast
        assertEquals(
            4,
            cast.contacts
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(
            4,
            cast.threads
                .single()
                .members.size,
        )
        assertEquals(emptyList(), errors())
    }
}
