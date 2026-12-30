package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.bind.SecondWord
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.ask
import studio.script.compiler.bind.storyMark
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.MediaEpisode
import studio.script.compiler.report.MediaReport
import studio.script.compiler.report.MediaWeights
import studio.script.compiler.report.secondLook
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Lines and kilobytes of the sample.
internal class MediaReportTest {
    private val log = "21.04 a <cart>\n21.19 nobody\n21.32 the cart again"
    private val pack =
        with(MediaSample.pack()) {
            val told = ops + Op.Say(ContactId("desk"), Body.Text(log))
            EpisodePack(header, told, interactions, direction = direction)
        }
    private val lines = List(pack.ops.size) { SourceRef("seasons/s1/e3.txt", it * 2) }

    private fun report(
        yes: SecondYes,
        change: Map<String, Int> = emptyMap(),
    ): MediaReport {
        val open = pack.secondLook().filter { yes.isOpen(pack, it.item) }
        return MediaReport.of(listOf(MediaEpisode(pack, lines, open)), MediaWeights(MediaSample.files(change)), yes)
    }

    @Test
    fun thePageHoldsEveryRowAndEveryProposal() {
        val page = report(SecondYes(emptyList())).page
        for (item in listOf("film call", "camera wall north", "place room", "model box", "s1.e3.b3", "line 4")) {
            assertContains(page, item)
        }
        assertContains(page, "Films, small phone <b>1,600 KB</b> of 8,000 KB")
        assertContains(page, "Everything else <b>3,210 KB</b> of 12,000 KB")
        assertContains(page, "21.04 a &lt;cart&gt;")
        assertFalse("<cart>" in page)
        assertContains(page, "Everything fits")
    }

    @Test
    fun whatIsWrongStandsOnTopInItsOwnWords() {
        val report = report(SecondYes(emptyList()), mapOf("place/room.glb" to 9_000))
        assertContains(report.page, "1 to mend")
        assertContains(report.page, report.faults.single())
    }

    /** Whoever lays a film beside its stills reads both weights in one card, and hears of a full house before it is one. */
    @Test
    fun aFilmStandsBesideItsStillsAndWhatIsNearlyFullIsNamed() {
        val quiet = report(SecondYes(emptyList())).page
        val card = quiet.substringAfter("film call</h3>").substringBefore("</section>")
        assertContains(card, "<dt>Weighs<dd>2,760 KB<dt>Without it<dd>260 KB in 2 pictures")
        assertContains(quiet, "with the room tones of the title, an episode on average")
        assertFalse("Nearly full" in quiet)
        val near = report(SecondYes(emptyList()), mapOf("img/e3/photo.webp" to 6_690))
        assertContains(near.page, "Nearly full</h2><p>s1.e3: what else it installs weighs 9,600 KB of 12,000 KB,")
        assertEquals(emptyList(), near.faults, "it holds nobody back")
    }

    @Test
    fun aQuestionIsWrittenDownOnceAndLeavesThePageWithANo() {
        val file = report(SecondYes(emptyList())).questions
        assertContains(file, "item = \"s1.e3.b3\"")
        val asked = report(read(file))
        assertEquals("", asked.questions)
        assertContains(asked.page, "s1.e3.b3")
        val no = file.replace("answer = \"\"", "answer = \"no\"").replace("why = \"\"", "why = \"Good as it is\"")
        assertFalse("s1.e3.b3" in report(read(no)).page)
    }

    @Test
    fun aYesThatIsOutOfDateIsNamedAndAskedAgain() {
        val stale = pack.ask("s1.e3.b3").copy(story = "older", answer = "yes", why = "Seen")
        val report = report(SecondYes(listOf(stale)))
        assertContains(report.faults.single(), "s1.e3.b3 has a yes for a story that has changed since. Ask again.")
        assertContains(report.page, report.faults.single())
        assertContains(report.questions, pack.storyMark())
        val bound = pack.ask("s1.e3.q1")
        val before = listOf(listOf(Target.Pick(0)), listOf(Target.Pick(1)))
        val was = SecondWord.ask(bound.item, bound.story, before)
        val old = was.copy(story = "older", answer = "yes", why = "Seen")
        val again = was.toToml()
        assertContains(report(SecondYes(listOf(old))).questions, again)
        assertFalse("s1.e3.q1" in report(SecondYes(listOf(old, was))).questions)
    }

    @Test
    fun aWholeTitleGoesThroughTheCompilerFirst() {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val target = Files.createTempDirectory("mini").resolve("mini")
        val source = checkNotNull(ManifestReader.read(mini).getOrNull())
        val report = assertIs<Outcome.Ok<MediaReport>>(MediaReport.of(source)).value
        assertEquals(emptyList(), report.faults)
        assertTrue(
            source.manifest.seasons
                .first()
                .episodes
                .isNotEmpty(),
        )
        assertContains(report.page, "Episode 1")
        val stale = mini.toFile().copyRecursively(target.toFile()).let { target.resolve("book/second-look.toml") }
        Files.createDirectories(stale.parent)
        val head = "[[look]]\nitem = \"s1.e1.q1\"\nanswer = \"yes\"\nwhy = \"Seen\"\n"
        val row = "${head}story = \"older\"\nearlier = \"[]\"\n"
        Files.writeString(stale, row)
        val again = checkNotNull(ManifestReader.read(target).getOrNull())
        assertContains(assertIs<Outcome.Ok<MediaReport>>(MediaReport.of(again)).value.faults.single(), "Ask again")
        target.toFile().deleteRecursively()
    }

    private fun read(text: String): SecondYes = checkNotNull(secondLook(text).getOrNull())
}
