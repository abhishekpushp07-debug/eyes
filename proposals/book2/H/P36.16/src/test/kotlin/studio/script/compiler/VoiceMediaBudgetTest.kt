package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset
import studio.script.model.ir.VoicePeaks
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.GZIPInputStream
import kotlin.io.path.invariantSeparatorsPathString

/** Run this class with JUnitCore against the compiler and MediaBudget. All inputs live in a temporary folder. */
internal class VoiceMediaBudgetTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun changingOnlyPeaksChangesOneSameSizePackWithoutChargingTheEnvelope() {
        val root = temporary.newFolder().toPath()
        val path = "assets/audio/voice/e1/tone.ogg"
        val audio = Files.createDirectories(root.resolve(path).parent)
        val ogg = oggHeader()
        Files.write(root.resolve(path), ogg)
        val expected = Asset(path, "voice", ogg.size.toLong(), sha256(ogg))
        val source = fixture(root)
        val out = temporary.newFolder().toPath()

        fun emit(offset: Int): Map<String, ByteArray> {
            val peaks = List(64) { (it + offset) % 64 }
            val raw = """{"durationMs":1000,"peaks":$peaks}"""
            Files.writeString(audio.resolve("tone.peaks.json"), raw)
            val clip = AssetManifest.collect(source).files.single()
            check(clip.facts.waveform == VoicePeaks(1000, peaks))
            val result = Emitter.emit(source, out)
            check(result.problemsOrEmpty().isEmpty()) { result.problemsOrEmpty() }
            val dir = checkNotNull(result.getOrNull())
            val files = verifyIndex(dir, expected.sha256, raw)
            check(files.getValue("assets/${expected.sha256}").contentEquals(ogg))
            val title = checkNotNull(TitlePack.decode(files.getValue("title.pack")).getOrNull())
            check(title.assets == mapOf("tone" to expected.sha256))

            val episodes = listOf("s1/e01.pack", "s1/e02.pack").map { name ->
                checkNotNull(PackCodec.V1.decode(files.getValue(name)).getOrNull()).header
            }
            check(episodes.map { it.episode } == listOf(1, 2))
            check(episodes.first().assetRefs.single().waveform == clip.facts.waveform)
            val budget = MediaBudget(episodes.associate { episode ->
                episode.episode to episode.assetRefs.map { ref ->
                    check(!ref.placeholder && ref.id == clip.id && ref.kind == clip.kind && ref.hash == clip.sha256)
                    Asset(clip.path, clip.kind, clip.size, clip.sha256)
                }
            })
            val (first, second) = budget.rows
            check(first.uses == setOf(expected) && first.assets == listOf(expected))
            check(first.audio == 47L && second.uses.isEmpty() && second.audio == 0L && budget.total == 47L)
            check("1\t0\t0\t47\t0\t47\n2\t0\t0\t0\t0\t0\nseason average 23 + 1/2 bytes\n" in budget.report())
            return files
        }

        // Fixed rotations with equal compressed lengths on the pinned JVM. Reuse the same output directory.
        val before = emit(0)
        val after = emit(2)
        val changed = "s1/e01.pack"
        check(before.getValue(changed).size == after.getValue(changed).size)
        check(sha256(before.getValue(changed)) != sha256(after.getValue(changed)))
        for (name in before.keys - changed) check(before.getValue(name).contentEquals(after.getValue(name))) { name }
    }

    private fun verifyIndex(dir: Path, digest: String, raw: String): Map<String, ByteArray> {
        val names = setOf("title.pack", "s1/e01.pack", "s1/e02.pack", "catalog.days", "assets/$digest")
        val disk = Files.walk(dir).use { paths ->
            paths.filter { Files.isRegularFile(it) }.map { dir.relativize(it).invariantSeparatorsPathString }.toList()
        }
        check(disk.toSet() == names + "index.json") { disk }
        val files = names.associateWith { Files.readAllBytes(dir.resolve(it)) }
        val expected = files.toSortedMap().map { (path, bytes) ->
            if (path.endsWith(".pack")) {
                // V1 has a five-byte STPK/version prefix. Inspect the uncompressed payload for raw sidecar leaks.
                val text = GZIPInputStream(bytes.inputStream(5, bytes.size - 5)).bufferedReader().use { it.readText() }
                check(".peaks.json" !in text && raw !in text)
            }
            buildJsonObject {
                put("path", path)
                put("size", bytes.size)
                put("sha256", sha256(bytes))
            }
        }
        val index = Files.readString(dir.resolve("index.json"))
        check(".peaks.json" !in index && raw !in index)
        check(Json.parseToJsonElement(index).jsonObject.getValue("files").jsonArray == expected) { index }
        println(index)
        return files
    }

    private fun sha256(bytes: ByteArray) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun fixture(root: Path): TitleSource {
        Files.writeString(root.resolve("title.toml"), """
            id="wave"
            name="Wave"
            version=1
            engineApi=1
            [[seasons]]
            id="s1"
            name="S1"
            episodes=[{id="e1", number=1, file="e1.story"}, {id="e2", number=2, file="e2.story"}]
        """.trimIndent())
        Files.writeString(root.resolve("cast.toml"), """
            contacts=[{id="me", name="Me", kind="ME"}, {id="a", name="A"}]
            threads=[{id="a", written="A", kind="CHAT", title="A", host="chat", members=["me","a"]}]
        """.trimIndent())
        val season = Files.createDirectories(root.resolve("seasons/s1"))
        Files.writeString(season.resolve("e1.story"),
            "= EP 1 | E1 | 1 Jan 2026 | 1 2 3 4 5 6 7 8\n@ A\n10:00 A: [voice note, 0.01]\n10:00 A: \"0\"\n! 1\n")
        Files.writeString(season.resolve("e2.story"), "= EP 2 | E2 | 2 Jan 2026 | 1 2 3 4 5 6 7 8\n! 2\n")
        Files.writeString(season.resolve("e1.bind.toml"), """
            [[art]]
            at='message(a,10:00,"[voice note, 0.01]")'
            assets=["tone"]
        """.trimIndent())
        val result = ManifestReader.read(root)
        return checkNotNull(result.getOrNull()) { result.problemsOrEmpty() }
    }

    // Header-only Ogg from VoiceSidecarsTest. No audio decoder is used.
    private fun oggHeader(): ByteArray = ByteBuffer.allocate(47).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("OggS".encodeToByteArray())
        putLong(6, 48_000L)
        put(26, 1)
        put(27, 19)
        position(28)
        put("OpusHead".encodeToByteArray())
        put(37, 1)
    }.array()
}
