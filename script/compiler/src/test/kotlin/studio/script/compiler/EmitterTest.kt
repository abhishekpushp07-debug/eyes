package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.digest
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class EmitterTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun consecutiveEmitsVerifyAndRemoveObsoleteFiles() {
        for (id in listOf("tareekh", "_fixtures/mini")) {
            val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$id")).getOrNull())
            val out = folder.root.toPath()
            val first = assertNotNull(Emitter.emit(source, out).getOrNull())
            val hashes = verify(first)
            val obsolete = Files.createFile(first.resolve("obsolete"))
            val second = assertNotNull(Emitter.emit(source, out).getOrNull())
            assertFalse(Files.exists(obsolete))
            assertEquals(hashes, verify(second))
        }
    }

    private fun verify(root: Path): Map<String, String> {
        val title = assertNotNull(TitlePack.decode(Files.readAllBytes(root.resolve("title.pack"))).getOrNull())
        val index = Files.readAllBytes(root.resolve("index.json"))
        val records =
            Json
                .parseToJsonElement(index.decodeToString())
                .jsonObject
                .getValue("files")
                .jsonArray
        val hashes =
            records.associate { record ->
                val item = record.jsonObject
                val path = item.getValue("path").jsonPrimitive.content
                val bytes = Files.readAllBytes(root.resolve(path))
                assertEquals(item.getValue("size").jsonPrimitive.long, bytes.size.toLong())
                val hash = digest(bytes)
                assertEquals(item.getValue("sha256").jsonPrimitive.content, hash)
                path to hash
            }
        assertTrue("title.pack" in hashes)
        assertTrue("catalog.days" in hashes)
        val dayBytes = title.manifest.seasons.sumOf { it.episodes.size } * Int.SIZE_BYTES
        assertEquals(dayBytes.toLong(), Files.size(root.resolve("catalog.days")))
        val dayRecord =
            records.single {
                it.jsonObject
                    .getValue("path")
                    .jsonPrimitive.content == "catalog.days"
            }
        assertEquals(DAY_RECORD_BYTES + dayBytes.toString().length, dayRecord.toString().length)
        assertEquals(
            title.manifest.seasons.sumOf { it.episodes.size },
            hashes.keys.count {
                it.endsWith(".pack") &&
                    it != "title.pack"
            },
        )
        return hashes + ("index.json" to digest(index))
    }

    private companion object {
        // Fixed canonical JSON record length excluding the decimal size and separating comma.
        const val DAY_RECORD_BYTES = 107
    }
}
