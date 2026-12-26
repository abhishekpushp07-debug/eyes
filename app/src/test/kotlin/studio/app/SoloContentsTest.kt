package studio.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class SoloContentsTest {
    @get:Rule
    val files = TemporaryFolder()

    private val ordinary = "fixture".encodeToByteArray()
    private val payloads =
        mapOf(
            "$BASE/catalog.days" to "days".encodeToByteArray(),
            TITLE to "fixture-title".encodeToByteArray(),
            EPISODE to ordinary,
        )
    private val required = indexed(payloads)

    @Test
    fun compiledFilesNeedNoDirectoryEntries() {
        val file = archive(required + ("assets/other/file.bin" to ordinary))
        val opened = mutableSetOf<String>()
        val (catalog, title) =
            verifySoloContents(file, SELECTED) { path ->
                val name = "assets/$path"
                opened.add(name)
                required.getValue(name).inputStream()
            }
        assertEquals(required.keys, opened)
        assertArrayEquals(required.getValue(CATALOG), catalog)
        assertArrayEquals(required.getValue(TITLE), title)
    }

    @Test
    fun oneChangedByteInAMountedEpisodeFails() {
        reject(required, mismatch = EPISODE)
    }

    @Test
    fun catalogIndexTitleAndEpisodeAreIndividuallyRequired() {
        for (file in required.keys) reject(required - file)
        reject(required - EPISODE + ("$EPISODE.bak" to ordinary))
        reject(required - EPISODE + ("$BASE/s1/e1.pack" to ordinary))
    }

    @Test
    fun unlistedSiblingsAndTraversalCannotHideBehindTheCatalog() {
        val extras =
            listOf(
                "$ROOT/rogue/s1/e01.pack",
                "$BASE-copy/title.pack",
                "$ROOT/rogue/",
                "$ROOT/rogue.pack",
                "$BASE/../rogue/index.json",
                "$BASE/s1\\..\\rogue.pack",
            )
        for (extra in extras) reject(required + (extra to ordinary))
    }

    @Test
    fun offTreePacksAndMisplacedTitleTreesAreRejected() {
        reject(required + ("assets/other/rogue.pack" to ordinary))
        reject(required + ("base/$ROOT/rogue/index.json" to ordinary))
    }

    @Test
    fun renamedPackOutsideTheTitleTreeIsRejected() {
        reject(required + ("assets/other/rogue.bin" to envelope()))
    }

    @Test
    fun matchingAssetDigestCannotHideAPack() {
        val pack = envelope()
        reject(indexed(payloads + (assetName(pack) to pack)))
    }

    @Test
    fun ordinaryAssetsCanStartWithPackMagic() {
        val short = "STPK".encodeToByteArray()
        val plain = "STPK plain text".encodeToByteArray()
        val entries = indexed(payloads + (assetName(short) to short) + (assetName(plain) to plain))
        val file = archive(entries)
        val (_, title) = verifySoloContents(file, SELECTED) { entries.getValue("assets/$it").inputStream() }
        assertArrayEquals(entries.getValue(TITLE), title)
    }

    @Test
    fun extraPacksCannotUseTheSelectedDirectory() {
        reject(required + ("$BASE/s1/e02.pack" to ordinary))
        reject(indexed(payloads + ("$BASE/rogue.pack" to ordinary)))
    }

    @Test
    fun mountedBytesCannotExcuseAWrongDigestSizeOrDuplicateIndexRecord() {
        reject(required + (EPISODE to "fixturE".encodeToByteArray()))
        val index = required.getValue(INDEX).decodeToString()
        val wrong = index.replaceFirst("\"size\":${ordinary.size}", "\"size\":${ordinary.size.inc()}")
        reject(required + (INDEX to wrong.encodeToByteArray()))
        reject(indexed(payloads, payloads.keys.toList() + EPISODE))
    }

    private fun reject(
        entries: Map<String, ByteArray>,
        mismatch: String? = null,
    ) {
        val file = archive(entries)
        val error =
            assertThrows(IllegalStateException::class.java) {
                verifySoloContents(file, SELECTED) { path ->
                    val name = "assets/$path"
                    val data = entries.getValue(name).copyOf()
                    if (name == mismatch) data[data.lastIndex] = data.last().inc()
                    data.inputStream()
                }
            }
        val message = error.message.orEmpty()
        assertFalse(SELECTED in message || "rogue" in message || ROOT in message)
    }

    private fun archive(entries: Map<String, ByteArray>): File {
        val file = files.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                if (!name.endsWith('/')) zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun indexed(
        entries: Map<String, ByteArray>,
        names: Collection<String> = entries.keys,
    ): Map<String, ByteArray> {
        val rows =
            names.sorted().joinToString(",") { name ->
                val path = name.removePrefix("$BASE/")
                val bytes = entries.getValue(name)
                """{"path":"$path","sha256":"${Hash.sha256(bytes).hex}","size":${bytes.size}}"""
            }
        val index = """{"engineApi":1,"files":[$rows],"title":"$SELECTED","version":1}"""
        return entries + (INDEX to index.encodeToByteArray()) + (CATALOG to "$SELECTED\n".encodeToByteArray())
    }

    private fun assetName(bytes: ByteArray) = "$BASE/assets/${Hash.sha256(bytes).hex}"

    private fun envelope(): ByteArray {
        val output = ByteArrayOutputStream()
        output.write("STPK\u0001".encodeToByteArray())
        GZIPOutputStream(output).use { it.write("{}".encodeToByteArray()) }
        return output.toByteArray()
    }

    private companion object {
        const val ROOT = "assets/titles"
        const val SELECTED = "solo-fixture"
        const val BASE = "$ROOT/$SELECTED"
        const val CATALOG = "$ROOT/catalog"
        const val TITLE = "$BASE/title.pack"
        const val EPISODE = "$BASE/s1/e01.pack"
        const val INDEX = "$BASE/index.json"
    }
}
