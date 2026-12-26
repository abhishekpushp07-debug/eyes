package studio.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.Hash
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class SoloEpisodesTest {
    @get:Rule
    val files = TemporaryFolder()

    private val selected = TitleId("sample")
    private val season = SeasonId("s1")
    private val player = ContactId("self")
    private val catalog = "sample\n".encodeToByteArray()
    private val complete = mapOf("s1/e01.pack" to episode(FIRST), SECOND_PATH to episode(SECOND))

    @Test
    fun bothDeclaredEpisodesReachTheMountedReader() {
        val read = proof(complete)
        assertArrayEquals(catalog, read())
    }

    @Test
    fun aCorrectInventoryCannotExcuseTheWrongEpisodeHeader() {
        reject(complete + (SECOND_PATH to episode(SECOND, title = TitleId("other"))))
        reject(complete + (SECOND_PATH to episode(SECOND, group = SeasonId("s2"))))
        reject(complete + (SECOND_PATH to episode(FIRST)))
    }

    @Test
    fun aMatchingHeaderStillRequiresTheInstalledCast() {
        reject(complete + (SECOND_PATH to episode(SECOND, sender = ContactId("unknown"))))
    }

    @Test
    fun reindexingCannotRemoveOrAddDeclaredSlots() {
        reject(complete - SECOND_PATH)
        reject(complete + ("s1/e03.pack" to episode(THIRD)))
    }

    @Test
    fun indexVersionsMustMatchTheRoot() {
        val wrongApi = proof(complete, api = EngineApi.CURRENT.inc())
        val wrongVersion = proof(complete, version = FIRST.inc())
        assertThrows(IllegalStateException::class.java) { assertArrayEquals(catalog, wrongApi()) }
        assertThrows(IllegalStateException::class.java) { assertArrayEquals(catalog, wrongVersion()) }
    }

    private fun episode(
        number: Int,
        title: TitleId = selected,
        group: SeasonId = season,
        sender: ContactId = player,
    ): ByteArray {
        val header = PackHeader(title, group, number, "Entry", StoryDate(YEAR, FIRST, number), "")
        val ops = listOf(Op.Enter(OpContext.InScene), Op.Say(sender, Body.Text("Hello")), Op.Lock("End", true))
        return PackCodec.V1.encode(EpisodePack(header, ops))
    }

    private fun title(): ByteArray {
        val slots = listOf(FIRST, SECOND).map { EpisodeRef(EpisodeId("e$it"), it, "e$it.txt") }
        val seasons = listOf(SeasonDef(season, "Season", slots))
        val manifest = TitleManifest(selected, "Sample", FIRST, EngineApi.CURRENT, seasons = seasons)
        val cast = Cast(listOf(Contact(player, "Player", kind = ContactKind.ME)))
        val catalog = CatalogEntry.from(manifest)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), false).encode()
    }

    private fun reject(episodes: Map<String, ByteArray>) {
        val read = proof(episodes)
        assertThrows(IllegalStateException::class.java) { assertArrayEquals(catalog, read()) }
    }

    // Require the original byte and index checks to succeed before testing the declared episode slots.
    private fun proof(
        episodes: Map<String, ByteArray>,
        api: Int = EngineApi.CURRENT,
        version: Int = FIRST,
    ): () -> ByteArray {
        val payload = episodes + ("title.pack" to title()) + ("catalog.days" to "days".encodeToByteArray())
        val rows =
            payload.toSortedMap().entries.joinToString(",") { (path, bytes) ->
                """{"path":"$path","sha256":"${Hash.sha256(bytes).hex}","size":${bytes.size}}"""
            }
        val index = """{"engineApi":$api,"files":[$rows],"title":"sample","version":$version}"""
        val contents = (payload + ("index.json" to index.encodeToByteArray())).mapKeys { "titles/sample/${it.key}" }
        val mounted = contents + ("titles/catalog" to catalog)
        val file = files.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((path, bytes) in mounted) {
                zip.putNextEntry(ZipEntry("assets/$path"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val open = { path: String -> mounted.getValue(path).inputStream() }
        verifySoloContents(file, selected.value, open)
        return { verifySoloEpisodes(file, selected, open) }
    }

    private companion object {
        const val SECOND_PATH = "s1/e02.pack"
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val YEAR = 2026
    }
}
