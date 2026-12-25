package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.writeTitle
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class TitleDirectoryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun identicalPicturesShareOneIndexedFileAndRemovedContentDisappears() {
        val source = fixture()
        val out = temporary.newFolder().toPath()
        val original = source.titleDir.resolve(COVER)
        val duplicate = Files.copy(original, original.resolveSibling("second.webp"))
        val expected = Files.readAllBytes(original)
        val hash = sha(expected)
        val emitted = Emitter.emit(source, out)
        assertTrue(emitted.problemsOrEmpty().any { it.code == ProblemCode.ASSET_DUPLICATE })
        val root = assertNotNull(emitted.getOrNull())
        assertEquals(setOf(hash), children(root.resolve("assets")))
        assertContentEquals(expected, Files.readAllBytes(root.resolve("assets/$hash")))
        assertEquals(mapOf("assets/$hash" to (hash to expected.size.toLong())), indexedMedia(root))
        val title = assertNotNull(TitlePack.decode(Files.readAllBytes(root.resolve("title.pack"))).getOrNull())
        assertEquals(hash, title.assets["square"])
        assertEquals(hash, title.assets["second"])

        Files.delete(duplicate)
        Files.delete(original)
        val replacement = install(source.titleDir, "assets/audio/cue/tone.ogg")
        val audio = Files.readAllBytes(replacement)
        val current = sha(audio)
        assertEquals(root, Emitter.emit(source, out).getOrNull())
        assertFalse(Files.exists(root.resolve("assets/$hash")))
        assertEquals(setOf(current), children(root.resolve("assets")))
        assertEquals(mapOf("assets/$current" to (current to audio.size.toLong())), indexedMedia(root))
        assertContentEquals(audio, Files.readAllBytes(root.resolve("assets/$current")))
    }

    @Test fun failedReleaseKeepsThePreviousTreeByteForByte() {
        val source = fixture()
        val out = temporary.newFolder().toPath()
        val root = assertNotNull(Emitter.emit(source, out).getOrNull())
        val before = snapshot(root)
        Files.delete(source.titleDir.resolve(COVER))
        val result = assertIs<Outcome.Err>(Emitter.emit(source, out, CompileOptions(release = true)))
        assertTrue(
            result.problems.any {
                it.code == ProblemCode.ASSET_MISSING && it.severity == Severity.ERROR && "square" in it.message
            },
        )
        assertEquals(before, snapshot(root))
        assertEquals(setOf(source.manifest.id.value), children(out))
    }

    @Test fun contentChangedAfterValidationAbortsStagingAndCleansTemporaryFiles() {
        val source = fixture()
        val out = temporary.newFolder().toPath()
        val root = assertNotNull(Emitter.emit(source, out).getOrNull())
        val before = snapshot(root)
        val staged = Emitter.prepare(source, CompileOptions())
        val cover = source.titleDir.resolve(COVER)
        Files.write(cover, Files.readAllBytes(cover).reversedArray())
        assertFailsWith<IOException> { writeTitle(source, out, staged) }
        assertEquals(before, snapshot(root))
        assertEquals(setOf(source.manifest.id.value), children(out))
    }

    private fun fixture(): TitleSource {
        val base = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val root = temporary.newFolder().toPath()
        // Each test installs the only picture or sound of its title.
        val media = listOf("img", "audio").map { base.resolve("assets/$it") }
        for (file in TitleWalker.files(base).filter { media.none(it::startsWith) }) {
            val dest = root.resolve(base.relativize(file))
            Files.createDirectories(dest.parent)
            Files.copy(file, dest)
        }
        val manifest = root.resolve("title.toml")
        Files.writeString(manifest, "cover = \"square\"\n" + Files.readString(manifest))
        install(root, COVER)
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun install(
        root: Path,
        path: String,
    ): Path {
        val file = root.resolve(path)
        Files.createDirectories(file.parent)
        assertNotNull(javaClass.getResourceAsStream("/media/${file.fileName}")).use { Files.copy(it, file) }
        return file
    }

    private fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()

    private fun children(path: Path): Set<String> =
        Files.newDirectoryStream(path).use { entries -> entries.map { it.fileName.toString() }.toSet() }

    private fun indexedMedia(root: Path): Map<String, Pair<String, Long>> {
        val index = Json.parseToJsonElement(Files.readString(root.resolve("index.json"))).jsonObject
        return index
            .getValue("files")
            .jsonArray
            .associate { row ->
                val file = row.jsonObject
                val path = file.getValue("path").jsonPrimitive.content
                val size = file.getValue("size").jsonPrimitive.long
                val hash = file.getValue("sha256").jsonPrimitive.content
                path to (hash to size)
            }.filterKeys { it.startsWith("assets/") }
    }

    private fun snapshot(root: Path): Map<String, String> =
        buildMap {
            fun record(dir: Path) {
                for (name in children(dir)) {
                    val file = dir.resolve(name)
                    val key = root.relativize(file).invariantSeparatorsPathString
                    if (Files.isDirectory(file)) {
                        put(key, "directory")
                        record(file)
                    } else {
                        put(key, sha(Files.readAllBytes(file)))
                    }
                }
            }
            record(root)
        }

    private companion object {
        const val COVER = "assets/img/e1/square.webp"
    }
}
