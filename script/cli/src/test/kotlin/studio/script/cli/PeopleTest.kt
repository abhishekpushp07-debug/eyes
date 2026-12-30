package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.Doubt
import studio.script.cli.story.LooseSeason
import studio.script.cli.story.People
import studio.script.compiler.read.ManifestReader
import studio.script.model.Cast
import studio.script.model.Vocab
import java.nio.file.Path
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
class PeopleTest {
    @get:Rule val temporary = TemporaryFolder()
    private val big = Path.of(System.getProperty("user.dir")).resolve("../../titles/_fixtures/big").normalize()

    private fun people(
        body: String,
        cast: Cast = Cast(emptyList()),
    ): People {
        val file = temporary.newFile().toPath()
        file.writeText("= EP 1 | Name | 3 Mar 2031 | What happens\n$body\n! The end\n")
        val vocab = Vocab(quotedSpeech = true)
        return People(LooseSeason.read(listOf(ChapterFile(1, file)), vocab).chapters, vocab, cast)
    }

    @Test
    fun theLongestDayHasFourteenTurnsEachWithItsOwner() {
        val source = assertNotNull(ManifestReader.read(big).getOrNull())
        val vocab = source.manifest.vocab
        val people =
            People(LooseSeason.read(listOf(ChapterFile(1, big.resolve("seasons/s1/e1.story"))), vocab).chapters, vocab)
        val said =
            big
                .resolve("seasons/s1/e1.story")
                .toFile()
                .readLines()
                .withIndex()
                .filter { it.value.startsWith("# PHONE: ") }
                .map { (index, line) -> index.inc() to line.removePrefix("# PHONE: ").substringBefore(',') }
        // The first one opens the day, then the phone changes hands fourteen times.
        assertEquals(14, people.turns.size.dec())
        assertEquals(said, people.turns.map { it.ref.line to it.who })
        assertEquals(listOf("Olin", "Bram", "Tess").toSet(), people.owners.toSet())
        assertEquals(emptyList(), people.doubts())
    }

    @Test
    fun twoSpellingsOfOneNameAreAQuestionWithBothLines() {
        val doubt = people("@ GROUP · All\n10:00 Wendel: One.\n10:01 Wendell: Two.").doubts().single()
        assertEquals(Doubt(ProblemCode.STORY_NAME_ALIKE.name, SourceRef("e1.txt", 4), SourceRef("e1.txt", 3)), doubt)
    }

    @Test
    fun peopleWhoOnlyLookAlikeAreLeftAlone() {
        val body =
            "@ GROUP · All\n10:00 Ann: 1.\n10:01 Abe: 2.\n10:02 Guard 1: 3.\n10:03 Guard 2: 4.\n" +
                "10:04 +10 ••001: 5.\n10:05 +10 ••002: 6."
        assertEquals(emptyList(), people(body).doubts())
    }

    @Test
    fun theFirstOfTwoNamesAndAnotherCaseAreAsked() {
        val first = people("@ GROUP · All\n10:00 Wendel Roe: One.\n10:01 Wendel: Two.")
        assertEquals(listOf(4), first.doubts().map { it.ref.line })
        val case = people("@ GROUP · All\n10:00 Ann: One.\n10:01 ANN: Two.")
        assertEquals(listOf(ProblemCode.STORY_NAME_ALIKE.name), case.doubts().map { it.code })
    }

    @Test
    fun aPhoneNobodyKnowsIsAskedOnce() {
        val body = "# PHONE: Zorba\n@ Rue\n10:00 Rue: 1.\n# PHONE: Rue\n@ Ann\n10:01 Ann: 2.\n# PHONE: Zorba"
        val asked = people(body).doubts()
        assertEquals(listOf(ProblemCode.STORY_PHONE_OWNER.name to 2), asked.map { it.code to it.ref.line })
    }

    @Test
    fun whoIsInTheCastIsNoQuestion() {
        val source = assertNotNull(ManifestReader.read(big).getOrNull())
        val known = people("# PHONE: Olin\n@ Tess\n10:00 Tess: One.", source.cast)
        assertEquals(emptyList(), known.fresh)
        assertEquals(emptyList(), known.doubts())
        val near = people("@ GROUP · All\n10:00 Nora: One.\n10:01 Norah: One.", source.cast).doubts().single()
        assertEquals("cast.toml", near.also?.file)
    }
}
