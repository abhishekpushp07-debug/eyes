package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.kernel.Hash
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.StructureHash
import studio.script.model.seal.TrustedKeys
import java.nio.ByteBuffer
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ReleasedTitleTest {
    private val whole = PracticeTitle.folder
    private val first = whole.releasedThrough("s1/e1")

    @Test
    fun nothingOfALaterEpisodeIsInAnyByte() {
        val before = whole.everything()
        val after = first.folder.everything()
        assertEquals(emptyList(), PracticeTitle.later.filterNot { it in before }, "the practice title must have it")
        assertEquals(emptyList(), PracticeTitle.later.filter { it in after }, "a released title must not")
        assertFalse(PracticeTitle.digest("vault-door") in after)
        assertFalse(Hash.sha256(whole.files.getValue("s1/e02.pack")).hex in after)
        val days = ByteBuffer.wrap(first.folder.files.getValue(CATALOG_DAYS))
        assertEquals(LocalDate.parse("2028-02-28").toEpochDay(), days.int.toLong())
        assertFalse(days.hasRemaining())
    }

    @Test
    fun thePhoneReadsWhatIsLeft() {
        val root = Files.createTempDirectory("released-")
        PracticeTitle.write(first.folder, root)
        val read = TitleFolder.read(root)
        val title =
            checkNotNull(PackReader.readTitle(read.files.getValue(TITLE_PACK), whole.pack.manifest.id).getOrNull())
        val episodes = title.manifest.seasons.flatMap { season -> season.episodes.map { season.id to it.number } }
        assertEquals(listOf("s1/1"), episodes.map { (season, number) -> "$season/$number" })
        assertEquals(
            title.manifest.seasons.sumOf { it.episodes.size },
            title.catalog.seasons.sumOf { it.episodes.size },
        )
        for ((season, number) in episodes) {
            val expect = PackExpectation(title.manifest.id, season, number, title.cast)
            assertTrue(PackReader.read(read.files.getValue("$season/e0$number.pack"), expect).getOrNull() != null)
        }
        assertEquals(setOf("lobby-map", "door-stamp", "wall-photo"), title.assets.keys)
        assertTrue(title.assets.values.all { "$ASSETS$it" in read.files })
        assertEquals(
            setOf("wall"),
            title.files
                ?.files
                ?.map { it.id.value }
                ?.toSet(),
        )
        assertEquals(listOf("desk"), title.files?.folders?.map { it.id })
        val old = checkNotNull(title.seeds)
        assertEquals("-2,-1", old.entries.joinToString(",") { "${it.seq}" })
        assertTrue(old.earlier.isEmpty())
    }

    @Test
    fun aPictureTakesTheKeyOfTheFirstEpisodeThatNamesIt() {
        val both = whole.releasedThrough("s1/e02")

        fun slot(id: String) = both.slots[ASSETS + PracticeTitle.digest(id)]
        assertEquals(listOf("s1/e01", "s1/e01", "s1/e02", "s1/e02"), PICTURES.map(::slot))
        assertEquals("title", slot("wall-photo"))
        assertEquals("title", both.slots[TITLE_PACK])
        assertEquals("title", both.slots[CATALOG_DAYS])
        for (evening in both.episodes) {
            assertEquals(
                evening,
                both.slots["$evening.pack"],
                "each evening has its own key",
            )
        }
        assertEquals(both.folder.files.keys, both.slots.keys)
        assertEquals(listOf("s1/e01", "s1/e02"), both.episodes)
    }

    @Test
    fun aWholeTitleStaysAsItIs() {
        val both = whole.releasedThrough("s1/e02")
        assertEquals(whole.files.keys, both.folder.files.keys)
        for ((path, bytes) in whole.files) assertContentEquals(bytes, both.folder.files[path], path)
        assertTrue(both.notes.isEmpty())
    }

    @Test
    fun aSaveOfTheFirstEpisodeGoesOnWhenTheSecondArrives() {
        val short = first.folder.episode("s1/e01")
        val full = whole.episode("s1/e01")
        assertEquals(StructureHash.of(full), short.header.structureHash)
        assertEquals(full.pins.map { it.id }, short.pins.map { it.id })
        assertEquals(full.pins - full.pins.last(), short.pins - short.pins.last())
        assertEquals(full.ops, short.ops)
    }

    /** The compiler no longer writes a later pin into an earlier evening. A folder compiled before that still holds it. */
    @Test
    fun aPinOfALaterEveningKeepsItsPlaceAndLosesItsWords() {
        val pins = whole.episode("s1/e02").pins
        val old =
            with(whole.episode("s1/e01")) {
                EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
            }
        val folder = TitleFolder(whole.pack, whole.files + ("s1/e01.pack" to PackCodec.V1.encode(old)))
        val short =
            folder
                .releasedThrough("s1/e01")
                .folder
                .episode("s1/e01")
                .pins
        assertEquals(pins.map { it.id }, short.map { it.id })
        assertEquals(pins - pins.last(), short - short.last())
        assertEquals("" to "", short.last().run { title to description })
    }

    /** The studio opens each build once before it goes out. That it opens is not enough. */
    @Test
    fun aBuildThatHoldsAnotherFileThanTheTitleIsNotTheTitle() {
        val sealed = SealedPractice()
        val trusted = checkNotNull(TrustedKeys.read(checkNotNull(TrustedKeys.line(sealed.signer.public))))
        assertTrue(sealed.released.opensAgain(sealed.build, SealedPractice.guest, trusted))
        val folder = sealed.released.folder.run { TitleFolder(pack, files + (CATALOG_DAYS to byteArrayOf())) }
        val other = sealed.released.run { ReleasedTitle(folder, slots, episodes, notes) }
        assertFalse(other.opensAgain(sealed.build, SealedPractice.guest, trusted))
    }

    /** What names a released evening belongs to it, whatever later thing stands in the same row. */
    @Test
    fun aRowOfAReleasedEveningStaysWithALaterPictureInIt() {
        val rows = LaterRows(Names(setOf("s1/e01"), setOf("s1/e02")), Names(KEPT, GONE))
        val table = Json.parseToJsonElement("""{"walls": {"rows": [{"at": "s1/e01", "picture": "vault-door"}]}}""")
        assertEquals(table, rows.tables(table))
    }

    @Test
    fun theWriterIsToldInCountsWhatNoRuleCanDecide() {
        assertEquals(
            listOf(
                "Left out: episodes 1, pictures and sounds 3, places 1, files 2, old messages 1, rows of tables 0",
                "Please look: 1 people of the cast are named by no released episode, and their names are in the build",
                "Please look: 1 threads of the cast are named by no released episode, and their titles are in the build",
            ),
            first.notes,
        )
    }

    @Test
    fun anOldMessageOfALaterDayGoes() {
        val old = checkNotNull(whole.pack.seeds)
        val late = old.entries.last().run { copy(at = at + TWO_YEARS) }
        val rows = listOf(old.entries.first(), late)
        val pack =
            whole.pack.copy(
                seeds =
                    studio.script.model.ir
                        .SeedHistory(rows, old.earlier),
            )
        val cut =
            whole
                .with(pack)
                .releasedThrough("s1/e01")
                .folder.pack.seeds
        assertEquals(listOf(old.entries.first().text), cut?.entries?.map { it.text })
    }

    @Test
    fun whatNobodyNamesIsRefusedByName() {
        val pack = whole.pack.copy(assets = whole.pack.assets + ("stray-shot" to PracticeTitle.digest("lobby-map")))
        val refusal = assertFailsWith<Refusal> { whole.with(pack).releasedThrough("s1/e01") }
        assertEquals("No episode and nothing in the title names: stray-shot", refusal.message)
        assertFailsWith<Refusal> { whole.releasedThrough("s1/e09") }
    }

    @Test
    fun aTableNobodyKnowsIsCutRowByRow() {
        val rows = LaterRows(Names(setOf("s1/1", "s1/e01"), setOf("s1/2", "s1/e02", "Renewal")), Names(KEPT, GONE))
        val cut = rows.tables(Json.parseToJsonElement(TABLES)).jsonObject
        assertEquals(Json.parseToJsonElement(EXPECTED), cut)
        assertEquals(CUT_ROWS, rows.cut)
        // The origin in the field `until` and the key `files`, which could be a name.
        assertEquals(LEFT_NAMES, rows.left(cut.words()))
        // A style, a title and a text without any name: whose they are only the writer knows.
        assertEquals(mapOf("albums" to UNSURE), cut.mapValues { rows.unsure(it.value) }.filterValues { it > NOTHING })
    }

    @Test
    fun wordsAreHeardInsideReferencesAndNotInsideSentences() {
        val row =
            """{"a":"photo(gate-2, \"the hatch\")", "b":"Meet Kit at P04.",
                "assets/x/door.webp":[{"season":"s1","episode":3}]}"""
        val words = Json.parseToJsonElement(row).words()
        assertTrue(words.containsAll(listOf("photo", "gate-2", "P04", "door", "s1/3", "Meet Kit at P04.")))
        assertTrue(words.none { it in setOf("Kit", "hatch", "Meet") })
        assertNull(Json.parseToJsonElement("""{"files":1}""").words(plainKeys = false).firstOrNull())
    }

    private fun TitleFolder.episode(slot: String): EpisodePack =
        checkNotNull(PackCodec.V1.decode(files.getValue("$slot.pack")).getOrNull())

    private companion object {
        const val TWO_YEARS = 2L * 366 * 24 * 60
        const val CUT_ROWS = 7
        const val LEFT_NAMES = 2
        const val UNSURE = 3
        const val NOTHING = 0
        val PICTURES = listOf("lobby-map", "door-stamp", "vault-door", "vault-door.depth")
        val KEPT = setOf("nell", "ash", "lobby-map", "P01")
        val GONE = setOf("porter", "vault-door", "P04", "files")
        const val TABLES = """{
            "phones": {"rows": [
                {"id": "one", "from": {"season": "s1", "episode": 1}, "until": {"season": "s1", "episode": 2}, "owner": "nell"},
                {"id": "two", "from": {"season": "s1", "episode": 2}, "owner": "nell", "lines": [{"text": "Hers."}]}]},
            "people": {"nell": {"bio": "At the desk.", "knows": ["ash", "porter"], "notes": [{"at": "s1/e02", "text": "He knew."}]},
                "porter": {"bio": "Nobody saw him."}},
            "albums": {"style": "dark", "rows": [{"title": "A", "pictures": ["lobby-map", "vault-door"]},
                {"title": "B", "sheets": [{"front": "vault-door"}]}, {"title": "C"}], "files": [{"text": "kept"}]},
            "late": {"P01": "ok", "P04": "no", "opening": "s1/e01"}, "count": 3}"""
        const val EXPECTED = """{
            "phones": {"rows": [
                {"id": "one", "from": {"season": "s1", "episode": 1}, "until": {"season": "s1", "episode": 2}, "owner": "nell"}]},
            "people": {"nell": {"bio": "At the desk.", "knows": ["ash"], "notes": []}},
            "albums": {"style": "dark", "rows": [{"title": "A", "pictures": ["lobby-map"]}, {"title": "C"}],
                "files": [{"text": "kept"}]},
            "late": {"P01": "ok", "opening": "s1/e01"}, "count": 3}"""
    }
}
