package studio.apps.evidence.objectviewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.apps.evidence.detail.PinDetail
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.render.scene3d.api.CameraPose
import studio.render.scene3d.api.ModelHotspot
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PitchRange
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.Scene3d
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Op
import studio.script.model.ir.PictureMetadata

private const val MIN_VIEWS = 2
private const val DEFAULT_ALLOWANCE = 4

public val LocalObjects3dEnabled: ProvidableCompositionLocal<Boolean> = compositionLocalOf { true }
public val LocalObjectAllowance: ProvidableCompositionLocal<Int> = compositionLocalOf { DEFAULT_ALLOWANCE }

/** A pin with no model keeps its ordinary attachment. */
internal fun PinDetail.objectSlot(resolve: (String) -> ObjectPin?): (@Composable () -> Unit)? {
    val key = modelKey ?: return null
    val binding = resolve(key)?.takeIf { it.model.asset.value == key } ?: return null
    return { ObjectViewer({ binding }) }
}

/**
 * Pass a story pin from the revealed inventory only. An offer or a bookmark is not a held grant.
 * Repeated grants need the actual acquired site. Never choose a branch by operation order.
 */
public fun EpisodePack.resolveHeldObject(
    heldPin: PinId,
    scene: Scene3d,
    images: Map<AssetId, ImageBitmap>,
    session: TitleSession? = null,
    grantPc: Int? = null,
): ObjectPin? {
    val pc = grantPc ?: ops.indices.singleOrNull { (ops[it] as? Op.Grant)?.pin == heldPin } ?: return null
    if ((ops.getOrNull(pc) as? Op.Grant)?.pin != heldPin) return null
    return objectPin(pc, scene, images, session)
}

/** Call only for an acquired pin, using its actual grant pc, so mutually exclusive grants stay distinct. */
public fun EpisodePack.objectPin(
    grantPc: Int,
    scene: Scene3d,
    images: Map<AssetId, ImageBitmap>,
    session: TitleSession? = null,
): ObjectPin? {
    val grant = ops.getOrNull(grantPc) as? Op.Grant ?: return null
    val pin = pins.firstOrNull { it.id == grant.pin } ?: return null
    val block = direction["model.$grantPc"] ?: return null
    return try {
        val model = block.modelRef()
        val refs = header.assetRefs.filter { it.op == grantPc }
        if (refs.none { it.kind == "model" && it.id == model.asset.value }) return null
        val views = block.stillImages(refs, images) ?: return null
        val alt = block["alt"]?.jsonPrimitive?.content ?: pin.description
        val questions = ObjectQuestions(session, model.asset, this, grantPc)
        ObjectPin(ObjectDescription(pin.title, alt), model, views, scene, questions)
    } catch (_: IllegalArgumentException) {
        // A malformed optional binding leaves the original evidence card intact.
        null
    } catch (_: NoSuchElementException) {
        null
    }
}

private fun JsonObject.stillImages(
    refs: List<AssetRef>,
    images: Map<AssetId, ImageBitmap>,
): List<ObjectStill>? {
    val views =
        getValue("stills").jsonArray.map { still ->
            val id = AssetId(still.jsonObject.stringField("asset"))
            if (refs.none { it.kind == "image" && it.id == id.value }) return null
            ObjectStill(id, images[id] ?: return null, still.jsonObject.metadata())
        }
    return views.takeIf { it.distinctBy { view -> view.asset }.size >= MIN_VIEWS }
}

private fun JsonObject.metadata(): PictureMetadata {
    val regions =
        this["regions"]?.jsonArray.orEmpty().map { entry ->
            val item = entry.jsonObject
            ImageRegion(
                item.stringField("id"),
                item["shape"]?.jsonPrimitive?.content ?: "rect",
                item.getValue("coords").jsonArray.map { it.jsonPrimitive.double },
                item["altLabel"]?.jsonPrimitive?.content,
            )
        }
    return PictureMetadata(this["alt"]?.jsonPrimitive?.content, regions)
}

private fun JsonObject.modelRef(): ModelRef {
    val defaults = CameraPose()
    val pitchRange =
        PitchRange(
            this["bottom"]?.jsonPrimitive?.double ?: defaults.pitchRange.bottom,
            this["top"]?.jsonPrimitive?.double ?: defaults.pitchRange.top,
        )
    val pose =
        CameraPose(
            this["yaw"]?.jsonPrimitive?.double ?: defaults.yaw,
            this["pitch"]?.jsonPrimitive?.double ?: defaults.pitch,
            getValue("distance").jsonPrimitive.double,
            getValue("nearest").jsonPrimitive.double..getValue("farthest").jsonPrimitive.double,
            pitchRange,
        )
    val parts =
        this["hotspots"]?.jsonArray.orEmpty().map { item ->
            val part = item.jsonObject
            ModelHotspot(
                part.stringField("node"),
                RegionId(part.stringField("region")),
                part.getValue("radiusMm").jsonPrimitive.double,
                part.stringField("altLabel"),
            )
        }
    val rig = this["rig"]?.jsonPrimitive?.content ?: "desk"
    return ModelRef(AssetId(stringField("asset")), rig, pose, parts, this["idleTurn"]?.jsonPrimitive?.boolean ?: false)
}

private fun JsonObject.stringField(key: String): String = getValue(key).jsonPrimitive.content
