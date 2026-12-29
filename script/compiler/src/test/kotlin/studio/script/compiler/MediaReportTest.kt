package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.MediaEpisode
import studio.script.compiler.report.MediaReport
import studio.script.compiler.report.MediaWeights
import studio.script.compiler.report.secondLook
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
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
        for (item in listOf("film call", "camera wall north", "place room", "model box", "e3.b3", "line 4")) {
            assertContains(page, item)
        }
        assertContains(page, "Films, small phone <b>1,600 KB</b> of 8,000 KB")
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

    @Test
    fun aQuestionIsWrittenDownOnceAndLeavesThePageWithANo() {
        val title = Files.createTempDirectory("report")
        val file = Files.createDirectories(title.resolve("book")).resolve("second-look.toml")
        Files.writeString(file, report(SecondYes(emptyList())).questions)
        assertContains(Files.readString(file), "item = \"e3.b3\"")
        val asked = report(read(title))
        assertEquals("", asked.questions)
        assertContains(asked.page, "e3.b3")
        val no =
            Files
                .readString(
                    file,
                ).replace("answer = \"\"", "answer = \"no\"")
                .replace("why = \"\"", "why = \"Good as it is\"")
        Files.writeString(file, no)
        assertFalse("e3.b3" in report(read(title)).page)
        title.toFile().deleteRecursively()
    }

    @Test
    fun aWholeTitleGoesThroughTheCompilerFirst() {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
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
    }

    private fun read(title: Path): SecondYes = checkNotNull(SecondYes.read(title).getOrNull())
}
