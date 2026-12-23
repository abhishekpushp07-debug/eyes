package studio.script.model.pack

import studio.kernel.Compat
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.IrVerifier
import studio.script.model.ir.Op

public data class PackExpectation(
    val title: TitleId,
    val season: SeasonId,
    val episode: Int,
    val cast: Cast,
    val release: Boolean = false,
)

/** Decode untrusted content at one boundary, including the same instruction checks used by the compiler. */
public object PackReader {
    private const val FIRST = 1

    public fun read(
        bytes: ByteArray,
        expect: PackExpectation,
    ): Outcome<EpisodePack> =
        try {
            PackCodec.V1.decode(bytes).flatMap { verify(it, expect) }
        } catch (_: RuntimeException) {
            packFailure(ProblemCode.PACK_INVARIANT)
        } catch (_: StackOverflowError) {
            packFailure(ProblemCode.PACK_INVARIANT)
        }

    private fun verify(
        pack: EpisodePack,
        expect: PackExpectation,
    ): Outcome<EpisodePack> {
        val header = pack.header
        if (header.title != expect.title || header.season != expect.season || header.episode != expect.episode) {
            return packFailure(ProblemCode.PACK_WRONG_EPISODE)
        }
        if (header.engineApi < FIRST || header.episode < FIRST) return packFailure(ProblemCode.PACK_INVARIANT)
        if (expect.release && !header.release) return packFailure(ProblemCode.PACK_DEVELOPMENT)
        if (!payloadValid(pack, expect.cast)) return packFailure(ProblemCode.PACK_INVARIANT)
        return Compat.checkTitle(header.engineApi).flatMap {
            val failures = IrVerifier.verify(pack, expect.cast)
            if (failures.isEmpty()) Outcome.Ok(pack) else Outcome.Err(failures)
        }
    }

    private fun payloadValid(
        pack: EpisodePack,
        cast: Cast,
    ): Boolean = mediaValid(pack) && pack.validInfoPages(cast)

    private fun mediaValid(pack: EpisodePack): Boolean =
        pack.header.assetRefs.all { ref ->
            val allowed = !pack.header.release || (!ref.placeholder && ref.brief == null)
            allowed && ref.placeholder == (ref.hash == null) &&
                (ref.op == null || ref.op in pack.ops.indices) && metadataValid(pack, ref)
        }

    private fun metadataValid(
        pack: EpisodePack,
        ref: AssetRef,
    ): Boolean {
        val picture = ref.picture ?: return true
        val index = ref.op ?: return false
        val op = pack.ops.getOrNull(index) as? Op.Say ?: return false
        val media = op.body as? Body.Media ?: return false
        return ref.kind == "image" && media.kind in stillKinds && picture.valid()
    }

    private val stillKinds = setOf("photo", "screenshot", "scan")
}
