package studio.apps.evidence.objectviewer

import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.Target

/**
 * Keep one instance per open question. A later episode may reuse its numeric interaction.
 * Supply all selectable model regions, including misses. The engine alone evaluates the submitted region.
 */
internal class HotspotQuestion(
    private val interaction: Int,
    private val model: AssetId,
    regions: Set<String>,
) {
    private val offered = regions.toSet()

    init {
        require(interaction >= FIRST)
        require(offered.none(String::isBlank))
    }

    fun submission(
        current: HotspotQuestion?,
        asset: AssetId,
        region: String,
    ): Input.Submit? {
        if (current !== this || asset != model || region !in offered) return null
        return Input.Submit(interaction, Target.Hotspot(model, region))
    }

    private companion object {
        const val FIRST = 0
    }
}
