package studio.script.model.pack

import studio.kernel.Compat
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.IrVerifier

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

    public fun readTitle(
        bytes: ByteArray,
        id: TitleId,
        release: Boolean = false,
    ): Outcome<TitlePack> =
        TitlePack.decode(bytes).flatMap { title ->
            val manifest = title.manifest
            when {
                manifest.id != id -> packFailure(ProblemCode.PACK_WRONG_EPISODE)
                manifest.version < FIRST || manifest.engineApi < FIRST -> packFailure(ProblemCode.PACK_INVARIANT)
                release && !title.release -> packFailure(ProblemCode.PACK_DEVELOPMENT)
                else -> Compat.checkTitle(manifest.engineApi).map { title }
            }
        }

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
        if (!mediaValid(pack)) return packFailure(ProblemCode.PACK_INVARIANT)
        return Compat.checkTitle(header.engineApi).flatMap {
            val failures = IrVerifier.verify(pack, expect.cast)
            if (failures.isEmpty()) Outcome.Ok(pack) else Outcome.Err(failures)
        }
    }

    private fun mediaValid(pack: EpisodePack): Boolean =
        pack.header.assetRefs.all { ref ->
            val allowed = !pack.header.release || (!ref.placeholder && ref.brief == null)
            allowed && ref.placeholder == (ref.hash == null) && (ref.op == null || ref.op in pack.ops.indices)
        }
}
