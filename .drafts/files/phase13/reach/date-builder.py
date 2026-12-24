from pathlib import Path
root=Path('../host')
target=Path('reach/date')
def edit(path, changes):
    text=(root/path).read_text()
    for old,new in changes:
        if old not in text: raise ValueError((path,old))
        text=text.replace(old,new,1)
    save(path,text)
def save(path,text):
    dest=target/path
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text(text)
compiler='script/compiler/src/main/kotlin/studio/script/compiler/emit/'
platform='platform/src/main/kotlin/studio/platform/'
app='app/src/hub/kotlin/studio/app/'
edit(compiler+'TitleDirectory.kt',[
('import java.nio.file.Files','import java.nio.ByteBuffer\nimport java.nio.file.Files'),
('import java.nio.file.StandardCopyOption.ATOMIC_MOVE','import java.nio.file.StandardCopyOption.ATOMIC_MOVE\nimport java.time.LocalDate'),
('        Files.createDirectories(stage.resolve("assets"))','''        val dates = catalogDays(source, prepared)
        Files.write(stage.resolve(CATALOG_DAYS), dates)
        files.add(entry(CATALOG_DAYS, dates))
        Files.createDirectories(stage.resolve("assets"))'''),
('private fun entry(','''/** Match catalog order even when episode numbering restarts in the next season. */
private fun catalogDays(
    source: TitleSource,
    prepared: PreparedTitle,
): ByteArray {
    val headers = prepared.seasons.flatMap { season -> season.episodes.map { it.pack.header } }
    val dates = headers.associate { (it.season to it.episode) to it.date }
    val buffer = ByteBuffer.allocate(headers.size * Int.SIZE_BYTES)
    for (season in source.manifest.seasons) {
        for (episode in season.episodes) {
            val date = dates.getValue(season.id to episode.number)
            buffer.putInt(LocalDate.of(date.year, date.month, date.day).toEpochDay().toInt())
        }
    }
    return buffer.array()
}

private const val CATALOG_DAYS = "catalog.days"

private fun entry(''')])
edit(platform+'PackIndex.kt',[
('import java.io.InputStream','import java.io.InputStream\nimport java.nio.ByteBuffer\nimport java.time.LocalDate'),
('    fun pack(','''    /** A missing companion denotes a legacy installation. Never fall back to a different directory. */
    fun catalogDays(
        count: Int,
        open: (String) -> InputStream,
    ): List<LocalDate> {
        val days = entries[CATALOG_DAYS] ?: return emptyList()
        require(days.size == count * Int.SIZE_BYTES)
        val buffer = ByteBuffer.wrap(pack(CATALOG_DAYS, open))
        return List(count) {
            LocalDate.ofEpochDay(buffer.int.toLong()).also { date ->
                require(date.year in FIRST_YEAR..LAST_YEAR)
            }
        }
    }

    fun pack('''),
('private const val DIGITS =','''private const val CATALOG_DAYS = "catalog.days"
private const val FIRST_YEAR = 1
private const val LAST_YEAR = 9999
private const val DIGITS =''')])
edit(platform+'AssetPackSource.kt',[
('import studio.kernel.ContentHash','import studio.kernel.ContentHash\nimport studio.kernel.EpisodeId'),
('import studio.kernel.Severity','import studio.kernel.Severity\nimport studio.kernel.StoryDate'),
('import studio.script.model.ir.EpisodePack','import studio.script.model.CatalogEntry\nimport studio.script.model.ir.EpisodePack'),
('import java.security.MessageDigest','import java.security.MessageDigest\nimport java.time.LocalDate'),
('    private val verified =','    private val calendars = ConcurrentHashMap<TitleId, Calendar>()\n    private val verified ='),
('        withContext(dispatchers.io) { select(id).map { it.title } }','''        withContext(dispatchers.io) {
            select(id).map { source ->
                val entry = source.title.catalog
                val count = entry.seasons.sumOf { it.episodes.size }
                val days = checked { Outcome.Ok(source.index.catalogDays(count, source.open)) }.getOrNull().orEmpty()
                calendars[id] = Calendar(entry, days)
                source.title
            }
        }

    /** Only expose reached dates from the exact catalog selected on the IO dispatcher. */
    public fun episodeDates(
        entry: CatalogEntry,
        through: Int,
    ): Map<EpisodeId, String> {
        val calendar = calendars[entry.id] ?: return emptyMap()
        if (calendar.entry !== entry || calendar.days.isEmpty()) return emptyMap()
        val episodes = entry.seasons.flatMap { it.episodes }
        return buildMap {
            episodes.take(through.coerceAtLeast(ZERO)).forEachIndexed { index, episode ->
                val date = calendar.days[index]
                put(episode.id, StoryDate(date.year, date.monthValue, date.dayOfMonth).format())
            }
        }
    }'''),
('    private class Source(','''    private class Calendar(
        val entry: CatalogEntry,
        val days: List<LocalDate>,
    )

    private class Source(''')])
edit(app+'HubBridge.kt',[
('import kotlinx.collections.immutable.toPersistentList','import kotlinx.collections.immutable.toPersistentList\nimport kotlinx.collections.immutable.toPersistentMap'),
('import studio.script.model.CatalogEntry','import studio.platform.AssetPackSource\nimport studio.script.model.CatalogEntry'),
('        return HubState.Ready(items.map { HubTitle(it) }.toPersistentList(), lastOpened)','''        return HubState.Ready(items.map { HubTitle(it).withDates(packs) }.toPersistentList(), lastOpened)'''),
('internal val canResetTitles:', '''internal fun HubTitle.withDates(packs: PackSource): HubTitle {
    val source = packs as? AssetPackSource ?: return this
    val days = source.episodeDates(entry, reached)
    return if (days.isEmpty()) this else copy(dates = days.toPersistentMap())
}

internal val canResetTitles:''')])
testcompiler='script/compiler/src/test/kotlin/studio/script/compiler/'
testplatform='platform/src/test/kotlin/studio/platform/'
testapp='app/src/hubTest/kotlin/studio/app/'
edit(testcompiler+'CompiledPackReaderTest.kt',[
('import studio.script.model.pack.PackExpectation','import studio.script.model.pack.PackCodec\nimport studio.script.model.pack.PackExpectation'),
('import java.nio.file.Files','import java.nio.ByteBuffer\nimport java.nio.file.Files\nimport java.time.LocalDate'),
('import kotlin.test.assertEquals','import kotlin.test.assertContentEquals\nimport kotlin.test.assertEquals'),
('            val catalog = assertNotNull(TitlePack.decode(Files.readAllBytes(root.resolve("title.pack"))).getOrNull())','''            val titleBytes = Files.readAllBytes(root.resolve("title.pack"))
            val catalog = assertNotNull(TitlePack.decode(titleBytes).getOrNull())
            assertContentEquals(titleBytes, catalog.encode())
            val days = ByteBuffer.wrap(Files.readAllBytes(root.resolve("catalog.days")))
            assertEquals(catalog.manifest.seasons.sumOf { it.episodes.size } * Int.SIZE_BYTES, days.remaining())'''),
('                    assertNotNull(PackReader.read(bytes, expected).getOrNull())','''                    val pack = assertNotNull(PackReader.read(bytes, expected).getOrNull())
                    assertContentEquals(bytes, PackCodec.V1.encode(pack))
                    val date = pack.header.date
                    assertEquals(LocalDate.of(date.year, date.month, date.day).toEpochDay(), days.int.toLong())''')])
edit(testcompiler+'EmitterTest.kt',[
('        assertTrue("title.pack" in hashes)','''        assertTrue("title.pack" in hashes)
        assertTrue("catalog.days" in hashes)
        val dayBytes = title.manifest.seasons.sumOf { it.episodes.size } * Int.SIZE_BYTES
        assertEquals(dayBytes.toLong(), Files.size(root.resolve("catalog.days")))
        val dayRecord = records.single { it.jsonObject.getValue("path").jsonPrimitive.content == "catalog.days" }
        assertEquals(DAY_RECORD_BYTES + dayBytes.toString().length, dayRecord.toString().length)'''),
('        return hashes + ("index.json" to digest(index))\n    }','''        return hashes + ("index.json" to digest(index))
    }

    private companion object {
        // Fixed canonical JSON record length excluding the decimal size and separating comma.
        const val DAY_RECORD_BYTES = 107
    }''')])
edit(testplatform+'AssetPackSourceRoboTest.kt',[
('    @Test\n    public fun digestGuardsAnEpisodeAcrossAnInstall()', '''    @Test
    public fun catalogRevealsOnlyReachedDaysFromTheSameSelection(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val installed = assertNotNull(source.catalog().getOrNull())
            for (entry in installed) {
                val first = entry.seasons.first()
                val episode = first.episodes.first()
                val visible = source.episodeDates(entry, FIRST)
                assertEquals(setOf(episode.id), visible.keys)
                assertTrue(source.episodeDates(entry, ZERO).isEmpty())
                val key = EpisodeKey(entry.id, first.id, episode.number)
                val pack = assertNotNull(source.episode(key).getOrNull())
                assertEquals(pack.header.date.format(), visible[episode.id])
            }
        }

    @Test
    public fun optionalDaysNeverRequireEpisodeFilesOrMixInstalledAndBundledCatalogs(): Unit =
        runTest {
            val app = RuntimeEnvironment.getApplication()
            val source = AssetPackSource(app, TestDispatchers(testScheduler).dispatchers, release = false)
            val bundled = assertNotNull(source.title(MINI).getOrNull())
            val count = bundled.catalog.seasons.sumOf { it.episodes.size }
            val days = ByteArray(count * Int.SIZE_BYTES)
            install(app, bundled, days)
            val updated = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(bundled.catalog, FIRST).isEmpty())
            assertEquals(count, source.episodeDates(updated.catalog, count).size)
            assertIs<Outcome.Err>(source.episode(firstEpisode(updated)))

            val companion = File(app.filesDir, "titles/mini/catalog.days")
            companion.writeBytes(days.copyOf().also { it[FIRST] = FIRST.toByte() })
            val damaged = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(damaged.catalog, count).isEmpty())
            assertTrue(companion.delete())
            val missing = assertNotNull(source.title(MINI).getOrNull())
            assertTrue(source.episodeDates(missing.catalog, count).isEmpty())
        }

    @Test
    public fun digestGuardsAnEpisodeAcrossAnInstall()'''),
('            assertEquals(bundled.manifest.version.inc(), updated.manifest.version)','''            assertEquals(bundled.manifest.version.inc(), updated.manifest.version)
            assertTrue(source.episodeDates(updated.catalog, FIRST).isEmpty())'''),
('        bundled: TitlePack,\n    ): File {','        bundled: TitlePack,\n        days: ByteArray? = null,\n    ): File {'),
('        File(destination, "title.pack").writeBytes(title)','''        File(destination, "title.pack").writeBytes(title)
        if (days != null) File(destination, "catalog.days").writeBytes(days)'''),
('                        add(entry("assets/$hash", DATA))','''                        add(entry("assets/$hash", DATA))
                        if (days != null) add(entry("catalog.days", days))'''),
('        const val FIRST = 1','        const val ZERO = 0\n        const val FIRST = 1')])
save(testapp+'HubCatalogDatesTest.kt','''package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.catalog
import studio.kernel.Outcome
import studio.platform.AssetPackSource
import studio.testkit.TestDispatchers
import studio.ui.hub.HubProgress
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class HubCatalogDatesTest {
    @Test
    fun startupCatalogExposesOnlyTheReachedPrefix() =
        runTest {
            val dispatchers = TestDispatchers(testScheduler).dispatchers
            val packs = AssetPackSource(RuntimeEnvironment.getApplication(), dispatchers, release = false)
            val catalog = assertNotNull(packs.catalog().getOrNull())
            val ready = assertIs<HubState.Ready>(HubBridge(packs, Outcome.Ok(catalog)).load())
            val title = ready.titles.single { it.id == MINI_ID }
            assertEquals(setOf(title.episodes.first().id), title.dates.keys)
            val current = HubTitle(title.entry, HubProgress(currentEpisode = SECOND)).withDates(packs)
            assertEquals(current.episodes.take(SECOND).map { it.id }.toSet(), current.dates.keys)
        }

    private companion object {
        const val SECOND = 2
    }
}
''')
def refine(path,changes):
    p=target/path
    s=p.read_text()
    for old,new in changes:
        if old not in s: raise ValueError(old)
        s=s.replace(old,new,1)
    p.write_text(s)
refine(platform+'AssetPackSource.kt',[
('import java.security.MessageDigest','import java.lang.ref.WeakReference\nimport java.security.MessageDigest'),
('if (calendar.entry !== entry || calendar.days.isEmpty())','if (calendar.entry.get() !== entry || calendar.days.isEmpty())'),
('        val entry: CatalogEntry,\n        val days: List<LocalDate>,\n    )','''        entry: CatalogEntry,
        val days: List<LocalDate>,
    ) {
        val entry = WeakReference(entry)
    }''')])
refine(testplatform+'AssetPackSourceRoboTest.kt',[
('val companion = File','val calendarFile = File'),
('companion.writeBytes','calendarFile.writeBytes'),
('companion.delete()','calendarFile.delete()')])
refine(compiler+'TitleDirectory.kt',[
('    val buffer = ByteBuffer.allocate(headers.size * Int.SIZE_BYTES)','''    if (headers.size != source.manifest.seasons.sumOf { it.episodes.size }) throw IOException("Missing catalog days")
    val buffer = ByteBuffer.allocate(headers.size * Int.SIZE_BYTES)'''),
('val date = dates.getValue(season.id to episode.number)','val date = dates[season.id to episode.number] ?: throw IOException("Missing catalog day")')])
from textwrap import indent
path=target/(compiler+'TitleDirectory.kt')
original=path.read_text()
start=original.index('        val files =')
end=original.index('        Files.createDirectories(stage.resolve("assets"))',start)
body=original[start:end]
anchor='/** Match catalog order'
updated=original[:start]+'        val files = writePacks(stage, source, prepared)\n'+original[end:]
helper='''private fun writePacks(
    stage: Path,
    source: TitleSource,
    prepared: PreparedTitle,
): MutableList<JsonObject> {
'''+''.join(line[4:] for line in body.splitlines(keepends=True))+'''    return files
}

'''
path.write_text(updated.replace(anchor,helper+anchor))
refine(platform+'AssetPackSource.kt',[
('        val episodes = entry.seasons.flatMap { it.episodes }','''        val episodes = entry.seasons.flatMap { it.episodes }
        if (episodes.distinctBy { it.id }.size != episodes.size) return emptyMap()''')])
