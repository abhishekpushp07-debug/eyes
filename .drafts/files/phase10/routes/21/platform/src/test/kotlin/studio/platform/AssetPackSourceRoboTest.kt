package studio.platform

import android.content.Context
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.File
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AssetPackSourceRoboTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val mini = TitleId("mini")
    private val asset = AssetId("sample")
    private val payload = "test media".encodeToByteArray()

    @Test
    fun readsApkTitlesAndSelectsTheHighestInstalledVersion() =
        runTest {
            Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { io ->
                val source = AssetPackSource(context, io, release = false)
                val installed = source.titles()
                val reference = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
                assertTrue(installed.containsAll(listOf(mini, TitleId(reference))))
                val key = EpisodeKey(mini, SeasonId("s1"), FIRST)
                assertEquals(FIRST, assertNotNull(source.episode(key).getOrNull()).header.episode)
                val bundled = assertNotNull(source.title(mini).getOrNull())
                val folder = File(context.filesDir, "titles/${mini.value}")
                try {
                    val file = upgrade(folder, bundled)
                    val preferred = assertNotNull(source.title(mini).getOrNull())
                    assertEquals(bundled.manifest.version.inc(), preferred.manifest.version)
                    val bytes = assertNotNull(source.openOnIo(mini, asset).getOrNull()).use { it.readBytes() }
                    assertContentEquals(payload, bytes)
                    file.writeBytes(byteArrayOf())
                    val damaged = assertIs<Outcome.Err>(source.openOnIo(mini, asset))
                    assertEquals(ProblemCode.ASSET_INVALID, damaged.problems.single().code)
                } finally {
                    folder.deleteRecursively()
                }
            }
        }

    @Test
    fun firstAssetReadRejectsIncorrectContentOfTheRightLength() =
        runTest {
            Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { io ->
                val source = AssetPackSource(context, io, release = false)
                val folder = File(context.filesDir, "titles/${mini.value}")
                try {
                    val file = upgrade(folder, assertNotNull(source.title(mini).getOrNull()))
                    file.writeBytes(ByteArray(payload.size))
                    val problem = assertIs<Outcome.Err>(source.openOnIo(mini, asset)).problems.single()
                    assertEquals(ProblemCode.PACK_HASH_MISMATCH, problem.code)
                } finally {
                    folder.deleteRecursively()
                }
            }
        }

    private fun upgrade(
        folder: File,
        original: TitlePack,
    ): File {
        val old = original.manifest
        val manifest = TitleManifest(old.id, old.name, old.version.inc(), old.engineApi, seasons = old.seasons)
        val hash = Hash.sha256(payload).hex
        val bytes = original.copy(manifest = manifest, assets = mapOf(asset.value to hash)).encode()
        val relative = "assets/$hash"
        val file = File(folder, relative)
        checkNotNull(file.parentFile).mkdirs()
        file.writeBytes(payload)
        File(folder, TITLE).writeBytes(bytes)
        val files = JSONArray().put(record(TITLE, bytes)).put(record(relative, payload))
        val index =
            JSONObject()
                .put("title", mini.value)
                .put("version", manifest.version)
                .put("engineApi", manifest.engineApi)
                .put("files", files)
        File(folder, "index.json").writeText(index.toString())
        return file
    }

    private fun record(
        path: String,
        bytes: ByteArray,
    ): JSONObject = JSONObject().put("path", path).put("size", bytes.size).put("sha256", Hash.sha256(bytes).hex)

    private companion object {
        const val FIRST = 1
        const val TITLE = "title.pack"
    }
}
