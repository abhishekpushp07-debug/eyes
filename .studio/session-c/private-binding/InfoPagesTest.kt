package studio.script.compiler.privateproof

import studio.script.compiler.*

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.*
import studio.script.compiler.bind.*
import studio.script.compiler.emit.*
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.*
import studio.script.compiler.report.CheckReport
import studio.script.compiler.resolve.*
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ir.*
import studio.script.model.pack.*
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.*

internal class InfoPagesTest {
    @get:Rule val temp = TemporaryFolder()
    private val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }.first { Files.isDirectory(it.resolve("private-info")) }
    private val proposals = root.resolve("private-info")
    private val info = proposals.resolve("e1.bind.toml")
    private val catalog = root.resolve("script/model/src/test/fixtures/catalog-ids.txt")
    private val title = root.resolve("titles").resolve(Files.readAllLines(catalog).first())

    private fun expanded(original: TitleSource): TitleSource {
        val dir = temp.newFolder().toPath()
        for (input in TitleWalker.files(title)) {
            val file = dir.resolve(title.relativize(input))
            Files.createDirectories(file.parent)
            Files.copy(input, file)
        }
        val addition = Files.readString(proposals.resolve("cast.fragment.toml"))
        Files.writeString(dir.resolve("cast.toml"), "\n" + addition, StandardOpenOption.APPEND)
        val episodeBinding = dir.resolve("seasons/s1/e1.bind.toml")
        Files.copy(info, episodeBinding)
        val extended = assertNotNull(ManifestReader.read(dir).getOrNull())
        assertTrue(episodeBinding in extended.bindings)
        assertTrue(extended.scripts.size == original.scripts.size)
        val added = extended.cast.contacts.last()
        assertTrue(extended.cast.contacts.dropLast(1) == original.cast.contacts)
        assertTrue(extended.cast.threads == original.cast.threads)
        assertTrue(added.id.value == Slug.of(added.name))
        assertTrue(original.cast.resolve(added.name) == null)
        return extended
    }

    @Test
    fun episodeOneRevealsBothPinsAndPastMembersOnTheMeasuredBoundary() {
        val original = assertNotNull(ManifestReader.read(title).getOrNull())
        assertTrue(original.bindings.none { it.fileName.toString() == "e1.bind.toml" })
        val source = expanded(original)
        val season = source.manifest.seasons.first()
        val unbound = SeasonAssembler.assemble(source, season)
        val bindings = assertNotNull(Binder.read(source, unbound).getOrNull())
        val file = assertNotNull(bindings[1])
        val block = file.blocks("info").single()
        val tree = Binder.apply(unbound, bindings)
        assertTrue(tree.problems == unbound.problems)
        val episode = tree.episodes.single { it.number == 1 }
        assertTrue(episode.ast != null && episode.bindings.overrides.choices.isEmpty())
        val record = assertNotNull(tree.pins.pins[PinId(assertNotNull(block["pin"]))])
        assertTrue(record.episode == 1)
        assertTrue(InfoPages.forEpisode(original.cast, tree, episode).getOrNull() == null)
        val projection = InfoPages.forEpisode(source.cast, tree, episode)
        assertTrue(projection.problemsOrEmpty().isEmpty())
        val page = assertNotNull(projection.getOrNull()).values.single()
        assertTrue(record.context == Context.InThread(page.thread))
        assertTrue(source.cast.threads.single { it.id == page.thread }.kind == ThreadKind.GROUP)
        verifyAgainstPin(record.pin.description, page, source.cast, original.cast)
        verifyTargets(file, page)
        val lowered = assertNotNull(Lowering.lower(source, tree, episode).getOrNull())
        val checked = CheckedSeason(tree, listOf(lowered), CheckReport.run(source, tree), tree.problems)
        val emitted = Placeholders.resolve(source, checked, AssetManifest.collect(source))
        val pack = assertNotNull(emitted.getOrNull()).single()
        assertTrue(pack.infoPages.single() == page)
        val bytes = PackCodec.V1.encode(pack)
        val expect = PackExpectation(source.manifest.id, season.id, 1, source.cast)
        assertTrue(PackReader.read(bytes, expect.copy(cast = original.cast)).getOrNull() == null)
        val verified = assertNotNull(PackReader.read(bytes, expect).getOrNull())
        assertTrue(verified.infoPages.single() == page)
        verifyTargets(file, verified.infoPages.single())
        val result = Emitter.prepare(source, CompileOptions())
        assertTrue(result.compilation.problems.none { it.severity == Severity.ERROR })
        val catalogBytes = assertNotNull(result.files["title.pack"])
        val actual = assertNotNull(result.files["s1/e01.pack"])
        val catalog = assertNotNull(TitlePack.decode(catalogBytes).getOrNull())
        assertTrue(catalog.cast == source.cast)
        val compiled = assertNotNull(PackReader.read(actual, expect).getOrNull())
        assertTrue(compiled.infoPages.single() == page)
        verifyTargets(file, compiled.infoPages.single())
        Files.write(proposals.resolve("compiled.pack"), actual)
        Files.write(proposals.resolve("title.pack"), catalogBytes)
        assertTrue(PackCodec.V1.encode(verified).contentEquals(bytes))
    }

    private fun verifyTargets(file: BindingFile, page: InfoPage) {
        val ids = listOf("created", "pinned-1", "pinned-2", "member-1", "member-2")
        assertTrue(page.description.isEmpty())
        val grants = Files.readAllLines(proposals.resolve("reveals")).map(String::toLong)
        assertTrue(grants.isNotEmpty() && grants.all { it >= page.visibleFrom })
        assertTrue(page.visibleFrom == grants.min())
        val before = page.visibleFrom - 1
        assertTrue(page.reveal(before, emptyMap(), emptyList()) == null)
        val visible = assertNotNull(page.reveal(page.visibleFrom, emptyMap(), emptyList()))
        for (row in ids) {
            val parsed = infoTarget(file, "${page.thread.value}, $row")
            assertTrue(parsed == InfoTarget(page.thread, row))
            assertTrue(page.target(row, before) == null)
            assertTrue(parsed == visible.target(row))
        }
        assertTrue(infoTarget(file, "${page.thread.value}, description") == null)
        assertTrue(visible.target("unwritten") == null)
    }

    private fun checkStamp(stamp: StoryInstant, date: String, clock: String? = null) {
        val day = listOf("d MMMM uuuu", "d MMM uuuu").firstNotNullOf { pattern ->
            runCatching { LocalDate.parse(date, DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)) }.getOrNull()
        }
        val time = clock?.replace('.', ':')?.split(':')?.map(String::toInt)
        val minute = if (time == null) 0 else time[0] * 60 + time[1]
        assertTrue(stamp.epochMinute == day.toEpochDay() * 1440L + minute)
    }

    private fun verifyAgainstPin(description: String, page: InfoPage, cast: Cast, original: Cast) {
        val date = """(\d{1,2} \w+ \d{4})"""
        val creator = assertNotNull(Regex("""(?i)Created by\s*~?\s*([^·]+?)\s*·\s*$date""").find(description))
        assertTrue(original.resolve(creator.groupValues[1].trim())?.id == page.createdBy)
        checkStamp(page.createdOn, creator.groupValues[2])
        val pins = Regex("""(?i)\bpinned\b[^:]*:\s*"([^"]+)"""").findAll(description).toList()
        assertTrue(pins.size == 2 && pins.map { it.groupValues[1] } == page.pinnedEntries.map { it.text })
        val pattern = Regex("""(?i)[:.]\s*([^,.]+?),\s*added\s+$date,\s*removed\s+$date\s+\w+\s*(\d{1,2}[:.]\d{2})""")
        val people = pattern.findAll(description).toList()
        assertTrue(people.size == 2 && page.pastMembers.size == people.size)
        people.zip(page.pastMembers).forEachIndexed { index, (match, member) ->
            val name = match.groupValues[1].trim()
            assertTrue(cast.resolve(name)?.id == member.member)
            assertTrue((original.resolve(name)?.id == member.member) == (index == 1))
            checkStamp(member.added, match.groupValues[2])
            checkStamp(member.removed, match.groupValues[3], match.groupValues[4])
            assertTrue(page.createdOn <= member.added && member.added <= member.removed)
        }
    }
}
