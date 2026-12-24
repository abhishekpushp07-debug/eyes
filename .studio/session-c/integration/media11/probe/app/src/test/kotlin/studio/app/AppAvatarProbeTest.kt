package studio.app

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.assertFalse
import studio.script.model.ir.AssetRef
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.session.PackSource
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.media.image.PackImageStore
import studio.media.image.PackedImage
import java.util.concurrent.atomic.AtomicInteger
import studio.platform.AssetPackSource
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Synthetic pack versions, generated WebP dimensions and sampled pixels.
class AppAvatarProbeTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()
    private val id = TitleId("imagery")
    private val asset = AssetId("sample")


    @Test
    fun aVerifiedAvatarWithoutAnOperationUsesTheRequestedSizesAndExactMemoryKey() {
        val key = install(1, Color.BLUE)
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            val dispatchers = AppDispatchers(worker, worker, worker)
            val real: PackSource = AssetPackSource(app, dispatchers, release = true)
            val calls = AtomicInteger()
            val packs = object: PackSource by real {
                override fun openAsset(title:TitleId, asset:AssetId) = real.openAsset(title,asset).also {
                    calls.incrementAndGet()
                }
            }
            val title = assertNotNull(runBlocking { packs.title(id).getOrNull() })
            val declared = assertNotNull(title.cast.contacts.first { it.avatar != null }.avatar)
            val digest = assertNotNull(title.assets[declared.value])
            val ref = AssetRef(declared.value, "image", false, hash = digest)
            assertNull(ref.op)
            PackImageStore(app, packs::openAsset,worker,true).use { store ->
                runBlocking {
                    for(side in listOf(96,80,96)) {
                        val decoded = assertNotNull(store.load(key,side,side))
                        assertEquals(side,decoded.width)
                        assertEquals(side,decoded.height)
                    }
                    assertEquals(2,calls.get())
                    store.close()
                    assertNull(store.load(key,96,96))
                    assertEquals(2,calls.get())
                }
            }
            AppImages(app,packs,worker,true).use { owner ->
                val slot = owner.forTitle(title).images
                val selected = mutableStateOf(ref)
                val side = mutableStateOf(96)
                withShell(content = {
                    val size = side.value
                    slot.Image(selected.value,IntSize(size,size),Modifier.size(size.dp),"avatar-$size")
                }) { view ->
                    fun shown(size:Int) = view.shellNodes().any {
                        "avatar-$size" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                    }
                    for(size in listOf(96,80,96)) {
                        side.value = size
                        view.settleShell()
                        assertFalse(shown(if(size==96)80 else 96))
                        for(frame in 1..250) {
                            if(shown(size)) break
                            view.settleShell()
                            Thread.sleep(4L)
                        }
                        assertTrue(shown(size))
                    }
                    assertEquals(4,calls.get())
                    selected.value = ref.copy(hash = "c".repeat(64))
                    view.settleShell()
                    assertFalse(shown(96))
                    assertEquals(4,calls.get())
                }
            }
        }
    }

    private fun install(
        version: Int,
        color: Int,
    ): PackedImage {
        val data = webp(color)
        val hash = Hash.sha256(data)
        val manifest = TitleManifest(id, "Images", version, EngineApi.CURRENT, seasons = emptyList())
        val catalog = CatalogEntry.from(manifest)
        val cast = Cast(listOf(Contact(ContactId("player"), "Player", kind = ContactKind.ME),Contact(ContactId("contact"), "Contact", avatar=asset)))
        val title = TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), mapOf(asset.value to hash.hex), true)
        val encoded = title.encode()
        val root = File(app.filesDir, "titles/${id.value}")
        File(root, "assets").mkdirs()
        val path = "assets/${hash.hex}"
        File(root, path).writeBytes(data)
        File(root, "title.pack").writeBytes(encoded)
        val index =
            buildJsonObject {
                put("title", id.value)
                put("version", version)
                put("engineApi", EngineApi.CURRENT)
                put(
                    "files",
                    buildJsonArray {
                        add(entry("title.pack", encoded))
                        add(entry(path, data))
                    },
                )
            }
        File(root, "index.json").writeBytes(CanonicalJson.encode(JsonObject.serializer(), index))
        return PackedImage(id, asset, hash)
    }

    private fun entry(
        path: String,
        bytes: ByteArray,
    ) = buildJsonObject {
        put("path", path)
        put("size", bytes.size)
        put("sha256", Hash.sha256(bytes).hex)
    }

    private fun webp(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out))
            bitmap.recycle()
            out.toByteArray()
        }
    }

}
