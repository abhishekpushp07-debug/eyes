package studio.platform

import android.content.Context
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.platform.seal.TitleSeal
import studio.script.model.CanonicalJson
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.pack.PackReader
import studio.script.model.seal.BuildMark
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.KeyRing
import studio.script.model.seal.PackSignature
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealedPack
import studio.script.model.seal.TrustedKeys
import java.io.File
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import kotlin.test.assertNotNull

/** The bundled practice title with one picture more, plain or sealed. All keys are made here and thrown away. */
internal class PracticeFolder(
    private val app: Context,
) {
    private val random = SecureRandom()
    private val signer =
        KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
    private val trusted = TrustedKeys.read(assertNotNull(TrustedKeys.line(signer.public)))
    private val ring = KeyRing(listOf("title", "s1/e01", "s1/e02").associateWith { bytes(SealedPack.KEY_BYTES) })
    private val mark = BuildMark.create(bytes(BuildMark.LENGTH))
    val doorKey = bytes(SealedPack.KEY_BYTES)

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    fun seal(key: ByteArray? = doorKey) = TitleSeal({ trusted }) { _, _ -> key }

    fun plain(version: Int): Map<String, ByteArray> {
        val picture = "assets/${Hash.sha256(PICTURE).hex}"
        val days = listOf("s1/e01.pack", "s1/e02.pack", "catalog.days").associateWith { bundled(it) }
        val pack = assertNotNull(PackReader.readTitle(bundled("title.pack"), ID, release = false).getOrNull())
        val old = pack.manifest
        val manifest = TitleManifest(ID, old.name, version, old.engineApi, seasons = old.seasons)
        val assets = mapOf(CLIP.value to picture.substringAfter('/'))
        val title = pack.copy(manifest = manifest, catalog = CatalogEntry.from(manifest), assets = assets)
        val files = days + mapOf("title.pack" to title.encode(), picture to PICTURE)
        return files + ("index.json" to index(files, version, manifest.engineApi))
    }

    private fun bundled(path: String) = app.assets.open("titles/mini/$path").use { it.readBytes() }

    fun signed(files: Map<String, ByteArray>) = files + statement(files, null)

    fun sealed(files: Map<String, ByteArray>): Map<String, ByteArray> {
        val locked =
            files.mapValues { (path, bytes) ->
                val slot = path.removeSuffix(".pack").takeIf { it in ring.slots } ?: "title"
                val key = assertNotNull(ring[slot])
                if (path == "index.json") bytes else SealedPack.seal(bytes, slot, key, bytes(NONCE), ID, path)
            }
        return locked + statement(files, DoorPlace(ID, DOOR, mark))
    }

    private fun statement(
        files: Map<String, ByteArray>,
        place: DoorPlace?,
    ): Map<String, ByteArray> {
        val doors = listOfNotNull(place?.let { ring.wrap(it, doorKey, bytes(NONCE)) })
        val index = Hash.sha256(files.getValue("index.json")).hex
        val text = SealStatement(ID, DOOR, index, listOf("s1/e01", "s1/e02"), doors).encode()
        return mapOf("seal.json" to text, "seal.sig" to PackSignature.sign(text, signer).encode())
    }

    /** Puts these files, and nothing else, where a delivered title lies. */
    fun install(files: Map<String, ByteArray>) {
        val folder = File(app.filesDir, "titles/mini").apply { deleteRecursively() }
        for ((path, bytes) in files) File(folder, path).apply { parentFile?.mkdirs() }.writeBytes(bytes)
    }

    private fun index(
        files: Map<String, ByteArray>,
        version: Int,
        engineApi: Int,
    ): ByteArray {
        val rows =
            buildJsonArray {
                for ((path, bytes) in files) {
                    add(
                        buildJsonObject {
                            put("path", path)
                            put("size", bytes.size)
                            put("sha256", Hash.sha256(bytes).hex)
                        },
                    )
                }
            }
        val index =
            buildJsonObject {
                put("title", ID.value)
                put("version", version)
                put("engineApi", engineApi)
                put("files", rows)
            }
        return CanonicalJson.encode(JsonObject.serializer(), index)
    }

    companion object {
        val ID = TitleId("mini")
        val CLIP = AssetId("clip")
        val PICTURE = "a photograph".encodeToByteArray()
        const val DOOR = 1
        private const val NONCE = SealedPack.NONCE
    }
}
