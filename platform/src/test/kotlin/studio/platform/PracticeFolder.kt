package studio.platform

import android.content.Context
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.AssetId
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.platform.seal.DoorKeys
import studio.platform.seal.TitleSeal
import studio.platform.seal.Vault
import studio.script.model.CanonicalJson
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.pack.PackReader
import studio.script.model.seal.BuildMark
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.Invitation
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

    /** What an app that trusts this studio carries as its list. */
    val list = assertNotNull(TrustedKeys.line(signer.public))
    private val trusted = TrustedKeys.read(list)
    private val ring = KeyRing(listOf("title", "s1/e01", "s1/e02").associateWith { bytes(SealedPack.KEY_BYTES) })
    private val mark = BuildMark.create(bytes(BuildMark.LENGTH))
    private val door = DoorPlace(ID, DOOR, mark)
    val invitation = Invitation.create(DOOR, bytes(Invitation.RANDOM_BYTES))
    private val doorKey = invitation.keyFor(door)

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    /** A phone that trusts this studio, and knows this key for the door unless it is null. */
    fun seal(
        key: ByteArray? = doorKey,
        doors: DoorKeys = DoorKeys(File(app.cacheDir, "doors${bytes(ONE).toHexString()}"), PracticeVault()),
    ): TitleSeal {
        if (key != null) doors.keep(ID, ring.wrap(door, key, bytes(NONCE)), key)
        return TitleSeal({ trusted }, doors)
    }

    private fun doorOf(number: Int) = DoorPlace(ID, number, BuildMark.create(bytes(BuildMark.LENGTH)))

    val wrongKey: ByteArray get() = doorKey.reversedArray()

    fun plain(
        version: Int,
        more: Map<String, ByteArray> = emptyMap(),
    ): Map<String, ByteArray> {
        val picture = "assets/${Hash.sha256(PICTURE).hex}"
        val days = listOf("s1/e01.pack", "s1/e02.pack", "catalog.days").associateWith { bundled(it) }
        val pack = assertNotNull(PackReader.readTitle(bundled("title.pack"), ID, release = false).getOrNull())
        val old = pack.manifest
        val manifest = TitleManifest(ID, old.name, version, old.engineApi, seasons = old.seasons)
        val film = "assets/${Hash.sha256(FILM).hex}"
        val assets = mapOf(CLIP.value to picture.substringAfter('/'), FILM_ID.value to film.substringAfter('/'))
        val title = pack.copy(manifest = manifest, catalog = CatalogEntry.from(manifest), assets = assets)
        val files =
            days + mapOf("title.pack" to title.encode(), picture to PICTURE, film to FILM, NOTE to PICTURE) + more
        return files + ("index.json" to index(files, version, manifest.engineApi))
    }

    fun bundled(path: String) = app.assets.open("titles/mini/$path").use { it.readBytes() }

    fun signed(files: Map<String, ByteArray>) = files + statement(files)

    /** Where a file of the plain folder lies in the sealed one. */
    fun place(path: String) = ring.place(path)

    /** @param neighbour another guest of the same build, whose door stands before his. */
    fun sealed(
        files: Map<String, ByteArray>,
        neighbour: Boolean = false,
    ): Map<String, ByteArray> {
        val locked =
            files.entries.associate { (path, bytes) ->
                val slot = path.removeSuffix(".pack").takeIf { it in ring.slots } ?: "title"
                place(path) to SealedPack.seal(bytes, slot, assertNotNull(ring[slot]), bytes(NONCE), ID, path)
            }
        return locked +
            statement(locked, *listOfNotNull(NEIGHBOUR.takeIf { neighbour }?.let(::doorOf), door).toTypedArray())
    }

    private fun statement(
        files: Map<String, ByteArray>,
        vararg places: DoorPlace,
    ): Map<String, ByteArray> {
        val doors = places.map { ring.wrap(it, if (it == door) doorKey else wrongKey, bytes(NONCE)) }
        val index = Hash.sha256(files.getValue("index.json")).hex
        val list = Hash.sha256(SealStatement.list(files)).hex
        val text = SealStatement(ID, DOOR, index, list, listOf("s1/e01", "s1/e02"), "en", doors).encode()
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
        val FILM_ID = AssetId("film")
        val FILM = ByteArray(FILM_SIZE) { (it / Byte.SIZE_BITS).toByte() }
        const val DOOR = 1
        private const val NEIGHBOUR = 2
        private const val FILM_SIZE = 5 * 1024 * 1024
        const val NOTE = "note.json"
        private const val ONE = 8
        private const val NONCE = SealedPack.NONCE
    }
}

/** The key store of a phone, as a test needs it: it can be another phone's, and it can be out of order. */
internal class PracticeVault(
    var phone: Byte = 1,
    var works: Boolean = true,
) : Vault {
    override fun close(
        plain: ByteArray,
        name: String,
    ): ByteArray? = if (works) byteArrayOf(phone) + name.encodeToByteArray() + plain.reversedArray() else null

    override fun open(
        closed: ByteArray,
        name: String,
    ): ByteArray? {
        val start = byteArrayOf(phone) + name.encodeToByteArray()
        val mine = closed.size > start.size && closed.copyOf(start.size).contentEquals(start)
        return if (works && mine) closed.copyOfRange(start.size, closed.size).reversedArray() else null
    }
}
