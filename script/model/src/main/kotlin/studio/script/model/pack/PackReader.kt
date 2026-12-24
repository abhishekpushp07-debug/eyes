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

    public fun readTitle(
        bytes: ByteArray,
        title: TitleId,
        release: Boolean = false,
    ): Outcome<TitlePack> =
        TitlePack.decode(bytes).flatMap { pack ->
            val manifest = pack.manifest
            when {
                manifest.id != title || pack.catalog.id != title -> packFailure(ProblemCode.PACK_WRONG_EPISODE)
                release && !pack.release -> packFailure(ProblemCode.PACK_DEVELOPMENT)
                !matchesCatalog(pack) -> packFailure(ProblemCode.PACK_INVARIANT)
                else -> Compat.checkTitle(manifest.engineApi).map { pack }
            }
        }

    private fun matchesCatalog(pack: TitlePack): Boolean =
        pack.manifest.version >= FIRST &&
            pack.manifest.engineApi >= FIRST &&
            pack.catalog.version == pack.manifest.version &&
            pack.catalog.engineApi == pack.manifest.engineApi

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
        val picture = ref.picture
        val waveform = ref.waveform
        if (picture == null && waveform == null && ref.details == null) return true
        val media = pack.mediaAt(ref.op) ?: return false
        if (waveform != null) return ref.validVoiceFor(media)
        return ref.kind == "image" && media.kind in stillKinds &&
            picture?.valid() != false && ref.details?.valid() != false
    }

    private fun AssetRef.validVoiceFor(media: Body.Media): Boolean =
        picture == null && details == null && !placeholder && kind == "voice" &&
            media.kind == "voice" && waveform?.valid() == true

    private fun EpisodePack.mediaAt(index: Int?): Body.Media? {
        val message = ops.getOrNull(index ?: return null) as? Op.Say
        return message?.body as? Body.Media
    }

    private val stillKinds = setOf("photo", "screenshot", "scan")
}
