package studio.surfaces.scene

import studio.kernel.AssetId
import studio.script.model.ir.Target
import studio.surfaces.card.DecisionSheet
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform

/** Use the verified binding for this in-hand question. Both presentation paths close the same sheet. */
internal class SceneHotspots<Id : Any>(
    private val sheet: DecisionSheet<Id>,
    asset: AssetId,
    decoded: AssetId?,
    inHand: Boolean,
    heavy: Boolean,
    secondTap: Boolean,
    byRegion: Map<String, Id>,
    hit: (ImagePoint, SharedTransform) -> String?,
    sendRow: (Id) -> Unit,
    private val submit: (Target.Hotspot) -> Unit,
    private val miss: () -> Unit,
) {
    private val handles = byRegion.toMap()
    private val rows = SceneChoice(sheet, heavy, secondTap, sendRow)
    private val answer = CompareAnswer(asset) { image, point ->
        hit(point, pose)?.takeIf { it in handles }?.let { Target.Hotspot(image, it) }
    }

    private var expanded = !inHand || heavy || asset != decoded || handles.keys.any { it.isBlank() } ||
        handles.size != sheet.rows.size || handles.values.toSet() != sheet.rows.map { it.id }.toSet()

    val freezeDepth: Boolean get() = rows.asking
    val collapsed: Boolean get() = rows.asking && !expanded
    val options: SceneChoice<Id>? get() = rows.takeIf { expanded }
    val ring: ImagePoint? get() = if (collapsed) answer.ring else null
    var pose = SharedTransform(1f, ImagePoint(0f, 0f))
        private set

    fun expand() {
        if (collapsed) expanded = true
    }

    /** Absolute normalized frame coordinates after removing the backdrop crop. */
    fun transform(scale: Float, pan: ImagePoint) {
        if (!collapsed || !scale.isFinite() || !pan.x.isFinite() || !pan.y.isFinite()) return
        val zoom = scale.coerceIn(1f, 2f)
        val edge = (zoom - 1f) / 2f
        pose = SharedTransform(zoom, ImagePoint(pan.x.coerceIn(-edge, edge), pan.y.coerceIn(-edge, edge)))
    }

    fun tap(point: ImagePoint) {
        if (collapsed && point.x in 0f..1f && point.y in 0f..1f) answer.place(point, pose)
    }

    /** Pass the exact image point captured by the answer bar. No hit test runs while drawing. */
    fun confirm(selected: ImagePoint): Boolean {
        if (!collapsed) return false
        return answer.confirm(selected, { target ->
            sheet.choose(handles.getValue(target.region)) { submit(target) }
        }, miss)
    }

    fun retry(tried: Set<Id>): Boolean = rows.retry(tried)

    fun dispose() = rows.dispose()
}
