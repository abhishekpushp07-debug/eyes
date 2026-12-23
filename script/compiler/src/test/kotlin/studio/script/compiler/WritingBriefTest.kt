package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.WritingBrief
import studio.script.compiler.resolve.SeasonAssembler
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class WritingBriefTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun listsEverySpeakerAndNoMissingTranscript() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val seasons = source.manifest.seasons.map { SeasonAssembler.assemble(source, it) }
        val speakers = seasons.flatMap { it.resolved.speakers.values }.toSet()
        val rows = WritingBrief.write(source, seasons, temporary.root.toPath())
        assertEquals(speakers.size, rows.count { "brush-off lines" in it })
        assertEquals(emptyList(), rows.filter { "voice transcript" in it })
    }
}
