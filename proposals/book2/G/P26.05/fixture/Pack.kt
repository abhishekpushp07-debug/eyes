package studio.script.model.ir

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.PackFormat
import studio.script.model.pack.PackEnvelope

data class PackHeader(
    val formatVersion: Int = PackFormat.CURRENT,
    val contentHash: String = "",
    val structureHash: String = "",
)

// A synthetic payload contains only the declared token. Exercise real framing and codec dispatch.
class EpisodePack(val reduce: (World, Input) -> Outcome<Step>) {
    var header = PackHeader()
    fun withHashes() = apply { header = header.copy(contentHash = PackEnvelope.hash(encode())) }
    fun encode() = "0".encodeToByteArray()
    fun withContentHash(value: String) = EpisodePack(reduce).also { it.header = header.copy(contentHash = value) }

    companion object {
        fun serializer() = Unit
        fun decode(bytes: ByteArray): Outcome<EpisodePack> {
            val token = bytes.decodeToString()
            return decodeReadingPack(token.substringBefore('/'), readerMinor = 1, interactions = { emptyList() }) {
                val pack = EpisodePack { _, _ -> error("unexpected VM call") }.withHashes()
                when (token.substringAfter('/', "")) {
                    "hash" -> pack.header = pack.header.copy(contentHash = "bad")
                    "structure" -> pack.header = pack.header.copy(structureHash = "bad")
                    "version" -> pack.header = pack.header.copy(formatVersion = 0)
                }
                Outcome.Ok(pack)
            }
        }
    }
}
