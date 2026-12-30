package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.ask
import studio.script.compiler.emit.Emitter
import studio.script.compiler.report.MediaEpisode
import studio.script.compiler.report.MediaFound
import studio.script.compiler.report.MediaGate
import studio.script.compiler.report.MediaReport
import studio.script.compiler.report.MediaWeights
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TEXTS = """{"path":"title.pack","size":70,"sha256":"text"}"""
private const val STRANGER = """{"path":"assets/unknown","size":70,"sha256":"unknown"}"""

/** `media.json` by the rules of its reader, `tools/book3/season_reports.py`: these fields and no others, all plain names. */
@Suppress("MagicNumber") // Kilobytes of the sample.
internal class MediaCountTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val plain = Regex("[A-Za-z0-9][A-Za-z0-9_.:/#-]*")
    private val engine = Hash.sha256("engine".encodeToByteArray()).hex

    private fun JsonObject.name(key: String): String =
        getValue(key).jsonPrimitive.also { assertTrue(it.isString && plain.matches(it.content), "$key: $it") }.content

    private fun JsonObject.number(key: String): Long =
        getValue(key).jsonPrimitive.also { assertTrue(!it.isString && plain.matches(key), "$key: $it") }.long

    private fun JsonObject.faults(): List<String> =
        getValue("faults").jsonArray.map { it.jsonObject }.map { fault ->
            assertEquals(setOf("kind", "id", "episode", "what"), fault.keys)
            "${fault.name("kind")} ${fault.name("id")} ${fault.number("episode")} ${fault.name("what")}"
        }

    private fun read(
        json: String,
        index: ByteArray,
    ): JsonObject {
        val report = Json.parseToJsonElement(json).jsonObject
        assertEquals(setOf("report", "title", "hash", "engine", "seen", "faults", "numbers"), report.keys)
        assertEquals("media", report.name("report"))
        assertEquals(listOf(Hash.sha256(index).hex, engine), listOf(report.name("hash"), report.name("engine")))
        report.faults()
        report.getValue("numbers").jsonObject.run { keys.forEach { number(it) } }
        return report
    }

    private fun sample(
        change: Map<String, Int> = emptyMap(),
        pack: EpisodePack = MediaSample.pack(),
        yes: SecondYes = SecondYes(emptyList()),
    ): JsonObject {
        val files = MediaSample.files(change)
        val rows = files.map { """{"path":"assets/${it.sha256}","size":${it.size},"sha256":"${it.sha256}"}""" } + TEXTS
        val index = """{"title":"sample","files":$rows}""".encodeToByteArray()
        val report = MediaReport.of(listOf(MediaEpisode(pack, emptyList(), emptyList())), MediaWeights(files), yes)
        val digests = files.map { it.sha256 }.toSet() + "text"
        return read(
            report.json(index, engine, digests),
            index,
        ).also { assertEquals(rows.size, it.number("seen").toInt()) }
    }

    /** The title as the compiler lays it down for a phone, and its own index. */
    @Test
    fun theFixtureSaysNamesAndNumbersOnlyAndHasSeenEveryFile() {
        val source = CartTitle.lay(temporary.newFolder().toPath(), after = false)
        val report = checkNotNull(MediaReport.of(source).getOrNull())
        val out = checkNotNull(Emitter.emit(source, temporary.newFolder().toPath()).getOrNull())
        val index = Files.readAllBytes(out.resolve("index.json"))
        val files =
            Json
                .parseToJsonElement(index.decodeToString())
                .jsonObject
                .getValue("files")
                .jsonArray
        val digests = checkNotNull(Emitter.look(source).getOrNull()).digests
        val said = read(report.json(index, engine, digests), index)
        assertEquals("p69" to files.size, said.name("title") to said.number("seen").toInt())
        assertEquals(emptyList(), said.faults())
        assertTrue(said.getValue("numbers").jsonObject.number("text_bytes") > 0)
        val more = JsonObject(mapOf("files" to JsonArray(files + Json.parseToJsonElement(STRANGER))))
        val stranger = more.toString().encodeToByteArray()
        assertEquals(
            files.size,
            read(report.json(stranger, engine, digests), stranger).number("seen").toInt(),
            "not ours",
        )
    }

    @Test
    fun aFilmHasBothItsWeightsInTheFixture() {
        val built = CartTitle.build(CartTitle.lay(temporary.newFolder().toPath(), after = true))
        val packs =
            built.files.filterKeys { it != "title.pack" }.values.map {
                checkNotNull(
                    PackCodec.V1.decode(it).getOrNull(),
                )
            }
        val weights = MediaWeights(built.assets.files)
        val shares = MediaFound(packs, weights, MediaGate(weights).faults(packs)).shares()
        val first = packs.first().header.episode
        assertTrue(shares.getValue("films_small_bytes_$first") in 1..shares.getValue("films_large_bytes_$first"))
    }

    @Test
    fun everyEpisodeHasItsWeightsAndEveryWeightItsLimit() {
        val numbers = sample().getValue("numbers").jsonObject
        val weights = mapOf("episode_bytes" to 3_210, "films_small_bytes" to 1_600, "films_large_bytes" to 4_500)
        val limits = mapOf("episode_bytes" to 12_000, "films_small_bytes" to 8_000, "films_large_bytes" to 24_000)
        assertEquals(weights, weights.keys.associateWith { (numbers.number("${it}_3") / 1_000).toInt() })
        assertEquals(limits, limits.keys.associateWith { (numbers.number("limit_$it") / 1_000).toInt() })
    }

    @Test
    fun whatIsWrongIsNamedWithItsThingAndItsEpisode() {
        assertEquals(emptyList(), sample().faults())
        val found =
            mapOf(
                "place room 3 too_heavy" to sample(mapOf("place/room.glb" to 2_621)),
                "film cart 3 too_heavy" to sample(mapOf("clip/e3/cart.large.mp4" to 13_000)),
                "episode episode_bytes 3 too_heavy" to sample(mapOf("img/e3/photo.webp" to 14_000)),
                "place room 3 absent_file" to sample(mapOf("place/room-door.webp" to -1)),
                "file assets/place/cellar_two.glb 0 idle_file" to sample(mapOf("place/cellar two.glb" to 9)),
                "model box 3 not_answerable" to sample(pack = MediaSample.pack(side = "back")),
            )
        for ((fault, report) in found) assertEquals(listOf(fault), report.faults())
        val drawn = MediaSample.header(true, listOf(AssetRef("photo", "image", true)))
        assertTrue("image photo 3 placeholder" in sample(pack = MediaSample.pack(header = drawn)).faults())
        val torn = JsonObject(mapOf("films" to JsonObject(mapOf("films" to JsonPrimitive("?")))))
        val unread = MediaSample.pack().withTables(emptyMap(), mapOf("films" to torn))
        assertTrue("table films 3 unreadable" in sample(pack = unread).faults())
        val stale = MediaSample.pack().ask("s1.e3.q1").copy(story = "older", answer = "yes", why = "Seen")
        assertEquals(listOf("look s1.e3.q1 3 second_look"), sample(yes = SecondYes(listOf(stale))).faults())
    }
}
