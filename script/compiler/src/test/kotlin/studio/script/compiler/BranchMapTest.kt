package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.FlagId
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.lower.StoryData
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.BranchMap
import studio.script.compiler.report.flagsAsked
import studio.script.model.PhoneProfile
import studio.script.model.StatusIndicator
import studio.script.model.story.EndingTable
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import kotlin.io.path.createDirectories
import kotlin.io.path.readLines
import kotlin.io.path.writeLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
internal class BranchMapTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun aPassageBehindAFlagNobodySetsAndAFlagNobodyAsksForStandAtTheirLines() {
        val root = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val script = root.resolve("seasons/s1/e2.story")
        val plain = script.readLines()
        // One question sets either flag and never both.
        script.writeLines(plain.map { it.replace("% IF LOCKED |", "% IF LOCKED+OPEN |") })
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val map = BranchMap.of(checkSeason(source, source.manifest.seasons.single()).episodes)

        val closed = map.roads.single { !it.open }
        assertFalse(closed.taken)
        assertEquals(plain.indexOfFirst { it.startsWith("% IF LOCKED") }.inc(), closed.ref.line)
        assertEquals(2, closed.at.episode)

        val unread = map.flags.filterValues { it.read.isEmpty() }
        assertEquals(setOf(FlagId("LEFT")), unread.keys)
        val first = root.resolve("seasons/s1/e1.story").readLines()
        assertEquals(
            "? What do you do with the receipt?",
            first[
                unread.values
                    .single()
                    .set
                    .single()
                    .line
                    .dec(),
            ],
        )
        assertEquals(2, map.ends.size)
    }

    @Test
    fun aFlagThatOnlyAnEndingOrThePhoneAsksForIsNotCalledUnread() {
        val root = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val endings = StoryTable(EndingTable.TABLE, EndingTable.serializer())
        root.resolve("book").createDirectories().resolve("endings.toml").writeText(
            """
            after = 2
            [[endings]]
            id = "gone"
            name = "Gone"
            whenAny = ["LEFT", "KEPT-OPEN"]
            [[endings]]
            id = "stayed"
            name = "Stayed"
            whenAny = ["-LEFT"]
            """.trimIndent(),
        )
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season =
            finishSeasons(
                source,
                listOf(checkSeason(source, source.manifest.seasons.single())),
                listOf(WriterTable(endings)),
            ).single()
        assertNotNull(season.books.of(endings), "${season.problems}")
        val asked = season.flagsAsked(source.manifest.phone)
        assertEquals(setOf(FlagId("LEFT"), FlagId("KEPT"), FlagId("OPEN")), asked.keys)

        fun unread(map: BranchMap) = map.flags.filterValues { it.read.isEmpty() }.keys
        assertEquals(setOf(FlagId("LEFT")), unread(BranchMap.of(season.episodes)))
        assertEquals(emptySet(), unread(BranchMap.of(season.episodes, asked)))

        val lamp = StatusIndicator(AssetId("icons/lamp"), "Lamp", "LEFT")
        val phone = PhoneProfile(indicators = listOf(lamp))
        assertEquals(setOf(FlagId("LEFT")), season.copy(books = StoryData()).flagsAsked(phone).keys)
    }
}
