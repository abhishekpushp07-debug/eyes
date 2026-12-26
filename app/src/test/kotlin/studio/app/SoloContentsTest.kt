package studio.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class SoloContentsTest {
    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun compiledFilesNeedNoDirectoryEntries() {
        val file = archive(required + "assets/other/file.bin")
        val opened = mutableSetOf<String>()
        val (catalog, title) =
            verifySoloContents(file, SELECTED) { path ->
                val name = "assets/$path"
                opened.add(name)
                bytes(name).inputStream()
            }
        assertEquals(required.toSet(), opened)
        assertArrayEquals(bytes(CATALOG), catalog)
        assertArrayEquals(bytes(TITLE), title)
    }

    @Test
    fun oneChangedByteInAMountedEpisodeFails() {
        reject(required, mismatch = EPISODE)
    }

    @Test
    fun catalogIndexTitleAndEpisodeAreIndividuallyRequired() {
        for (file in required) reject(required - file)
        reject(required - EPISODE + "$EPISODE.bak")
        reject(required - EPISODE + "$BASE/s1/e1.pack")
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
        for (extra in extras) reject(required + extra)
    }

    private fun reject(
        names: List<String>,
        mismatch: String? = null,
    ) {
        val file = archive(names)
        val error =
            assertThrows(IllegalStateException::class.java) {
                verifySoloContents(file, SELECTED) { path ->
                    val name = "assets/$path"
                    val data = bytes(name)
                    if (name == mismatch) data[data.lastIndex] = data.last().inc()
                    data.inputStream()
                }
            }
        val message = error.message.orEmpty()
        assertFalse(SELECTED in message || "rogue" in message || ROOT in message)
    }

    private fun archive(names: List<String>): File {
        val file = files.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                if (!name.endsWith('/')) zip.write(bytes(name))
                zip.closeEntry()
            }
        }
        return file
    }

    private fun bytes(name: String): ByteArray =
        when (name) {
            CATALOG -> "$SELECTED\n".encodeToByteArray()
            TITLE -> "fixture-title".encodeToByteArray()
            else -> "fixture".encodeToByteArray()
        }

    private companion object {
        const val ROOT = "assets/titles"
        const val SELECTED = "solo-fixture"
        const val BASE = "$ROOT/$SELECTED"
        const val CATALOG = "$ROOT/catalog"
        const val TITLE = "$BASE/title.pack"
        const val EPISODE = "$BASE/s1/e01.pack"
        val required = listOf(CATALOG, "$BASE/index.json", TITLE, EPISODE)
    }
}
