package studio.app.book3

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import studio.app.MINI_ID
import studio.kernel.AppDispatchers
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.platform.seal.DoorKeys
import studio.platform.seal.TitleSeal
import studio.script.model.CanonicalJson
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import studio.script.model.seal.BuildMark
import studio.script.model.seal.Door
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.Invitation
import studio.script.model.seal.KeyRing
import studio.script.model.seal.PackSignature
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealedPack
import studio.script.model.seal.TrustedKeys
import studio.testkit.Fixtures
import java.io.File
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec

/** The compiled practice title as an invited player gets it, sealed for one door. All keys are made here and thrown away. */
internal class SealedMini(
    private val app: Context,
    private val replies: String,
) {
    private val random = SecureRandom()
    private val signer =
        KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
    private val index = Json.parseToJsonElement(bytesOf("index.json").decodeToString()).jsonObject
    private val rows = index.getValue("files").jsonArray
    private val paths =
        rows.map {
            it.jsonObject
                .getValue("path")
                .jsonPrimitive.content
        }
    private val days = paths.filter { it.endsWith(PACK) && it != "title.pack" }.map { it.removeSuffix(PACK) }
    private val ring = KeyRing((days + TITLE).associateWith { some(SealedPack.KEY_BYTES) })
    private val door = DoorPlace(MINI_ID, ONE, BuildMark.create(some(BuildMark.LENGTH)))
    val mark get() = door.mark
    val invitation = Invitation.create(ONE, some(Invitation.RANDOM_BYTES))

    private fun some(size: Int) = ByteArray(size).also(random::nextBytes)

    private fun bytesOf(path: String) = Fixtures.bytes("build/titles/mini/$path")

    /** Puts the sealed folder where a delivered title lies, and gives the phone that trusts its studio. */
    fun install(dispatchers: AppDispatchers): AssetPackSource {
        val note = replies.encodeToByteArray()
        val row =
            buildJsonObject {
                put("path", REPLIES)
                put("size", note.size)
                put("sha256", Hash.sha256(note).hex)
            }
        val text = index + ("files" to JsonArray(rows + row))
        val list = CanonicalJson.encode(JsonObject.serializer(), JsonObject(text))
        val inside = paths.associateWith(::bytesOf) + mapOf(REPLIES to note, "index.json" to list)
        val sealed = inside.entries.associate { (path, bytes) -> ring.place(path) to sealed(path, bytes) }
        for ((path, bytes) in sealed) write(path, bytes)
        val doors = listOf(ring.wrap(door, invitation.keyFor(door), some(SealedPack.NONCE)))
        val statement = statement(MINI_ID, sealed, doors)
        write("seal.json", statement)
        write("seal.sig", PackSignature.sign(statement, signer).encode())
        val trusted = TrustedKeys.read(checkNotNull(TrustedKeys.line(signer.public)))
        return AssetPackSource(app, dispatchers, release = false, seal = TitleSeal({ trusted }, DoorKeys(app)))
    }

    /** A second title of the same studio in the same build, signed and open to everybody. */
    fun beside(id: TitleId) {
        val old = checkNotNull(TitlePack.decode(bytesOf("title.pack")).getOrNull())
        val manifest = with(old.manifest) { TitleManifest(id, name, version, engineApi, seasons = seasons) }
        val pack = old.copy(manifest = manifest, catalog = CatalogEntry.from(manifest)).encode()
        val files = paths.associateWith(::bytesOf) + ("title.pack" to pack)
        val rows =
            files.map { (path, bytes) ->
                buildJsonObject {
                    put("path", path)
                    put("size", bytes.size)
                    put("sha256", Hash.sha256(bytes).hex)
                }
            }
        val text = index + mapOf("title" to JsonPrimitive(id.value), "files" to JsonArray(rows))
        val list = CanonicalJson.encode(JsonObject.serializer(), JsonObject(text))
        val inside = files + ("index.json" to list)
        val statement = statement(id, inside)
        val signature = PackSignature.sign(statement, signer).encode()
        val all = inside + mapOf("seal.json" to statement, "seal.sig" to signature)
        for ((path, bytes) in all) write(path, bytes, id)
    }

    private fun statement(
        id: TitleId,
        files: Map<String, ByteArray>,
        doors: List<Door> = emptyList(),
    ): ByteArray {
        val index = Hash.sha256(files.getValue("index.json")).hex
        return SealStatement(id, ONE, index, Hash.sha256(SealStatement.list(files)).hex, days, LANGUAGE, doors).encode()
    }

    private fun sealed(
        path: String,
        bytes: ByteArray,
    ): ByteArray {
        val slot = path.removeSuffix(PACK).takeIf { it in days } ?: TITLE
        return SealedPack.seal(bytes, slot, checkNotNull(ring[slot]), some(SealedPack.NONCE), MINI_ID, path)
    }

    private fun write(
        path: String,
        bytes: ByteArray,
        id: TitleId = MINI_ID,
    ) = File(app.filesDir, "titles/$id/$path").apply { parentFile?.mkdirs() }.writeBytes(bytes)

    companion object {
        /** Not the language of the title, so that a test sees whose words stand at the door. */
        const val LANGUAGE = "hi-Latn"
        private const val ONE = 1
        private const val PACK = ".pack"
        private const val TITLE = "title"
        private const val REPLIES = "panel.json"
    }
}
