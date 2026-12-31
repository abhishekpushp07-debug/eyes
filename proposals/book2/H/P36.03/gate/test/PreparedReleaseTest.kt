package studio.script.compiler

import kotlinx.serialization.json.*
import studio.script.model.TitleManifest
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.*
import studio.script.model.ir.Op
import studio.script.model.pack.*
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
class PreparedReleaseTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun emitterAloneCannotDetectEditedCredits() {
        val fixture = Path.of(requireNotNull(System.getProperty("image.fixture")))
        val root = temp.newFolder().toPath()
        Files.walk(fixture).use { paths ->
            paths.forEach { file ->
                val target = root.resolve(fixture.relativize(file))
                if (Files.isDirectory(file)) Files.createDirectories(target) else Files.copy(file, target)
            }
        }
        val side = root.resolve("provenance/img/e2/sample.asset.toml")
        val clean = Files.readString(side)
        val lock = hash(Files.readAllBytes(Path.of(requireNotNull(System.getProperty("image.lock")))))
        val source = checkNotNull(ManifestReader.read(root).getOrNull())
        val roster = episodeRoster(source.manifest.seasons.flatMap { s -> s.episodes.map { s.id.value to it.number } })
        val build = temp.newFolder().toPath()
        var baseline = emptyMap<String, ByteArray>()
        fun test(expected: String?) {
            val result = Emitter.prepare(source, CompileOptions(release = true))
            check(result.compilation.problems.none { it.severity == Severity.ERROR })
            if (expected == null) baseline = result.files
            check(result.files.keys == baseline.keys)
            check(result.files.all { (key, bytes) -> bytes.contentEquals(baseline.getValue(key)) })
            val title = checkNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
            check(title.release && title.assets.size == 3)
            val rows = result.assets.files.map {
                AssetsLedger.Image(it.path, "fixture", it.size, it.facts.width, it.facts.height, it.sha256, true, false, false)
            }
            val evidence = mutableMapOf<String, EpisodeEvidence>()
            for ((key, bytes) in result.files) {
                if (key == "title.pack") continue
                val pack = checkNotNull(PackCodec.V1.decode(bytes).getOrNull())
                val s = result.seasons.single { it.tree.season.id == pack.header.season }
                val ep = s.tree.episodes.single { it.number == pack.header.episode }
                val lowered = s.episodes.single { it.pack.header.episode == ep.number }
                val events = mutableMapOf<Int, Pair<String, Map<String, String>>>()
                val choices = mutableMapOf<Int, Pair<Int, String>>()
                for ((pc, op) in lowered.pack.ops.withIndex()) {
                    if (op is Op.Sys && "date" in op.event.fields) events[pc] = op.event.kind to op.event.fields
                    if (op is Op.Ask) {
                        val tool = ep.bindings.overrides.choices[lowered.sources.refs[pc]]?.block?.data?.get("tool")
                        if (tool != null) choices[pc] = op.interaction to tool.jsonPrimitive.content
                    }
                }
                evidence[key] = EpisodeEvidence(lowered.pack.interactions.map { it.tool }, events, choices)
            }
            fun issues(output: PreparedTitle, images: List<AssetsLedger.Image> = rows) =
                output.releaseImageProblems(source, build, images, lock, emptyMap(), evidence)
            val problems = issues(result)
            if (expected == null) {
                check(problems.isEmpty())
                val raw = Json.encodeToJsonElement(TitleManifest.serializer(), title.manifest).jsonObject
                val season = raw.getValue("seasons").jsonArray.single().jsonObject
                val first = season.getValue("episodes").jsonArray.first()
                val shortened = JsonObject(season + ("episodes" to JsonArray(listOf(first))))
                val stale = JsonObject(raw + ("seasons" to JsonArray(listOf(shortened))))
                val manifest = Json.decodeFromJsonElement(TitleManifest.serializer(), stale)
                val bytes = title.copy(manifest = manifest).encode()
                check(TitlePack.decode(bytes).getOrNull()?.manifest == manifest)
                check(issues(result.copy(files = result.files + ("title.pack" to bytes))).isNotEmpty())
                check(issues(result.copy(files = result.files - roster.first())).isNotEmpty())
                check(issues(result, rows.drop(1)).isNotEmpty())
                val preview = Emitter.prepare(source, CompileOptions())
                check(preview.files.size == 3 && issues(preview).isNotEmpty())
            } else {
                val p = problems.single()
                check(p.message == expected && p.severity == Severity.ERROR && p.ref?.file == "assets/img/e2/sample.webp")
            }
        }
        test(null)
        Files.delete(side)
        test("ASSET_PROVENANCE_MISSING")
        val output = Regex("output_sha256 = \"[a-f0-9]{64}\"")
        Files.writeString(side, clean.replace(output, "output_sha256 = \"" + "0".repeat(64) + "\""))
        test("ASSET_CHECKSUM_MISMATCH")
        Files.writeString(side, "")
        test("ASSET_PROVENANCE_INVALID")
    }
}
