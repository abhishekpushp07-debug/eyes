package studio.engine.save
import kotlinx.serialization.json.Json
import studio.kernel.Outcome
internal object SaveCodec {
    fun encode(file: SaveFile) = Json.encodeToString(SaveFile.serializer(), file).encodeToByteArray()
    fun decode(bytes: ByteArray) = Outcome.Ok(Json.decodeFromString(SaveFile.serializer(), bytes.decodeToString()))
}
