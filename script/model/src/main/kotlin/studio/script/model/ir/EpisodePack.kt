@file:UseSerializers(
    AssetIdSerializer::class,
    DateSerializer::class,
    PinSerializer::class,
    PlaceSerializer::class,
    SeasonIdSerializer::class,
    TitleIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import studio.kernel.AssetId
import studio.kernel.EngineApi
import studio.kernel.Outcome
import studio.kernel.PackFormat
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AssetIdSerializer
import studio.script.model.CanonicalJson
import studio.script.model.SeasonIdSerializer
import studio.script.model.TitleIdSerializer
import java.nio.charset.CharacterCodingException

@Serializable
@Suppress("LongParameterList")
public data class PackHeader(
    val title: TitleId,
    val season: SeasonId,
    val episode: Int,
    val name: String,
    val date: StoryDate,
    val logline: String,
    val formatVersion: Int = PackFormat.CURRENT,
    val engineApi: Int = EngineApi.CURRENT,
    val contentHash: String = "",
)

@Serializable public data class PinDef(
    val id: PinId,
    val title: String,
    val description: String,
)

@Serializable
@Suppress("LongParameterList")
public data class EpisodePack(
    val header: PackHeader,
    val ops: List<Op>,
    val interactions: List<InteractionDef> = emptyList(),
    val pages: List<PageDef> = emptyList(),
    val pins: List<PinDef> = emptyList(),
    val places: Map<PlaceId, String> = emptyMap(),
    val assets: List<AssetId> = emptyList(),
) {
    public fun encode(): ByteArray = CanonicalJson.encode(serializer(), this)

    public companion object {
        public fun decode(bytes: ByteArray): Outcome<EpisodePack> =
            try {
                Outcome.Ok(Json.decodeFromString(serializer(), bytes.decodeToString(throwOnInvalidSequence = true)))
            } catch (failure: SerializationException) {
                val message = failure.message.orEmpty()
                val code =
                    if ("does not contain element with name" in
                        message
                    ) {
                        ProblemCode.PACK_UNKNOWN_ENUM
                    } else {
                        ProblemCode.PARSE_VALUE_INVALID
                    }
                Outcome.Err(listOf(Problem(code, Severity.ERROR, "Invalid episode pack value")))
            } catch (_: CharacterCodingException) {
                Outcome.Err(
                    listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, "Invalid episode pack UTF-8")),
                )
            }
    }
}
