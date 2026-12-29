package studio.render.scene3d.filament

import com.google.android.filament.gltfio.FilamentAsset
import studio.kernel.AssetId
import studio.render.scene3d.api.PLACE_BACKDROP
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene

private const val NO_ENTITY = 0
private const val CROSS = "tape."

/** The model of a place, level by level. Its light is in its picture, so nothing around it is lit. */
internal class NativeRoom(
    private val owner: FilamentScene3d,
    private val place: PlaceScene,
    private val renderer: NativeRenderer,
    native: NativeEngine,
    handles: NativeHandles,
) : NativeFile(native.engine, handles) {
    private val preflight = PlacePreflight(native.caps, owner.reference, place.levels)
    private var textures: TexturePlan? = null
    private var parts = emptyMap<PlaceLevel, List<Int>>()
    private var crosses = emptySet<Int>()
    private var asked: Any? = null
    private var shown = emptySet<Int>()
    override val refusal: SceneFault get() = preflight.failure

    override fun read(id: AssetId): ByteArray = owner.readModel(id).also { textures = preflight.inspect(it) }

    override fun startResources(asset: FilamentAsset) {
        check(asset.resourceUris.isEmpty())
        renderer.backdrop(PLACE_BACKDROP)
        begin(asset, checkNotNull(textures))
    }

    override fun publishAndFrame(asset: FilamentAsset) {
        parts = place.levels.associateWith { asset.below(it.node) }
        crosses = asset.getEntitiesByPrefix(CROSS).toSet()
        asset.releaseSourceData()
    }

    /** Crosses that are part of the baked picture stay in it. */
    fun show(
        levels: List<PlaceLevel>,
        tape: Boolean,
    ) {
        val wanted = levels to tape
        if (wanted == asked) return
        val next = levels.flatMap(parts::getValue).toSet() - if (tape) emptySet() else crosses
        renderer.scene.addEntities((next - shown).toIntArray())
        renderer.scene.removeEntities((shown - next).toIntArray())
        shown = next
        asked = wanted
    }

    /** Whatever can be drawn at this node and under it. */
    private fun FilamentAsset.below(node: String): List<Int> {
        val first = getFirstEntityByName(node)
        check(first != NO_ENTITY)
        val tree = engine.transformManager
        val found = ArrayDeque(listOf(first))
        val drawn = mutableListOf<Int>()
        while (found.isNotEmpty()) {
            val next = found.removeFirst()
            if (engine.renderableManager.hasComponent(next)) drawn += next
            val place = tree.getInstance(next)
            val children = IntArray(tree.getChildCount(place))
            tree.getChildren(place, children, children.size)
            found += children.asList()
        }
        check(drawn.isNotEmpty())
        return drawn
    }

    override fun destroy(asset: FilamentAsset) {
        asked = null
        shown = emptySet()
        super.destroy(asset)
    }
}
