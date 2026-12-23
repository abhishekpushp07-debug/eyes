package studio.script.compiler.lower

import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.resolve.PinRegistry
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PinDef
import java.security.MessageDigest
import java.util.HexFormat

internal data class PackTimeline(
    val ops: List<Op>,
    val interactions: List<InteractionDef>,
    val pages: List<PageDef>,
    val direction: Map<String, kotlinx.serialization.json.JsonObject> = emptyMap(),
)

@Suppress("LongParameterList")
internal fun makePack(
    manifest: TitleManifest,
    season: SeasonId,
    ast: EpisodeAst,
    timeline: PackTimeline,
    pins: PinRegistry,
    places: Map<PlaceId, String>,
): EpisodePack {
    val header =
        PackHeader(
            manifest.id,
            season,
            ast.number,
            ast.title,
            ast.date,
            ast.logline,
            engineApi = manifest.engineApi,
        )
    val entries =
        pins.pins.values
            .map { PinDef(it.pin.id, it.pin.title, it.pin.description) }
    val pack =
        EpisodePack(
            header,
            timeline.ops,
            timeline.interactions,
            timeline.pages,
            entries,
            places,
            direction = timeline.direction,
        )
    val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pack.encode()))
    return pack.withContentHash(hash)
}
