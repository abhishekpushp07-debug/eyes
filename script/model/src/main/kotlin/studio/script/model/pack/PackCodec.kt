package studio.script.model.pack

import studio.kernel.Outcome
import studio.kernel.PackFormat
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import java.io.IOException

public interface PackCodec {
    public fun encode(pack: EpisodePack): ByteArray

    public fun decode(bytes: ByteArray): Outcome<EpisodePack>

    public companion object {
        public val V1: PackCodec = CanonicalGzip
    }
}

private object CanonicalGzip : PackCodec {
    override fun encode(pack: EpisodePack): ByteArray = PackEnvelope.encode(pack.withHashes().encode())

    override fun decode(bytes: ByteArray): Outcome<EpisodePack> =
        decodeEnvelope(bytes) { json ->
            val pack = EpisodePack.decode(json).getOrNull() ?: return@decodeEnvelope null
            val header = pack.header
            // The bounded inflated payload estimates the canonical buffer size even for legacy packs.
            val canonical = CanonicalJson.encode(EpisodePack.serializer(), pack.withContentHash(""), json.size)
            val hash = PackEnvelope.hash(canonical)
            // Original V1 files omitted the structure field. Validate their original canonical bytes.
            pack.takeIf {
                header.formatVersion == PackFormat.CURRENT && header.contentHash == hash &&
                    (header.structureHash.isEmpty() || header.structureHash == StructureHash.of(pack))
            }
        }
}

internal fun <T : Any> decodeEnvelope(
    bytes: ByteArray,
    decode: (ByteArray) -> T?,
): Outcome<T> {
    PackEnvelope.check(bytes)?.let { return packFailure(it) }
    val value =
        try {
            decode(PackEnvelope.inflate(bytes))
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        } catch (_: StackOverflowError) {
            null
        }
    return if (value == null) packFailure(ProblemCode.PACK_HASH_MISMATCH) else Outcome.Ok(value)
}

internal fun packFailure(code: ProblemCode): Outcome.Err =
    Outcome.Err(listOf(Problem(code, Severity.ERROR, "Invalid or incompatible pack")))
