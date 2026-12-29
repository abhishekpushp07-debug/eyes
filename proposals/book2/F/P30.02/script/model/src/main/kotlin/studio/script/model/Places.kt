@file:UseSerializers(PlaceSerializer::class, AssetIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.script.model.ir.PlaceSerializer


@Serializable
public enum class Grade { DAY, DUSK, NIGHT, INTERIOR }

@Serializable
public data class SpotDef(val id: String, val name: String)

@Serializable
@ConsistentCopyVisibility
public data class PlaceDef private constructor(
    val id: PlaceId,
    val name: String,
    val backdrop: AssetId?,
    val depth: AssetId?,
    val ambient: String?,
    val grade: Grade,
    @Serializable(with = FrozenListSerializer::class)
    val spots: List<SpotDef>,
) {
    public constructor(
        id: PlaceId,
        name: String,
        backdrop: AssetId? = null,
        depth: AssetId? = null,
        ambient: String? = null,
        grade: Grade = Grade.INTERIOR,
        spots: Collection<SpotDef> = emptyList(),
    ) : this(id, name, backdrop, depth, ambient, grade, spots.frozenList())
}
