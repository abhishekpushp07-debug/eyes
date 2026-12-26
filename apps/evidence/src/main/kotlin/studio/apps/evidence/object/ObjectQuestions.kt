package studio.apps.evidence.objectviewer

import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** Keep the playback identity and relevant question IDs only. No choices, labels or answer regions. */
internal class ObjectQuestions(
    val session: TitleSession?,
    model: AssetId,
    pack: EpisodePack?,
    grantPc: Int?,
) {
    constructor(
        session: TitleSession?,
        model: AssetId,
        pack: EpisodePack? = null,
    ) : this(session, model, pack, null)

    // Pack hashes cover ordered stills and asset revisions. Different grants can share one model ID.
    val restoreKey =
        if (grantPc == null || pack == null || pack.header.contentHash.isBlank()) {
            model.value
        } else {
            "${pack.header.contentHash}:$grantPc:${model.value}"
        }

    private val episode: (SessionState) -> Boolean
    private val tools = pack?.toolKeys(model)

    init {
        val opening = session?.state?.value
        val origin = opening?.episode
        val playback = opening?.playback
        val matches =
            origin != null && pack != null && origin.title == pack.header.title &&
                origin.season == pack.header.season && origin.episode == pack.header.episode
        episode = { state -> matches && state.playback == playback && state.episode == origin }
    }

    fun accepts(
        state: SessionState,
        prompt: InteractionView,
    ): Boolean {
        val keys = tools ?: return false
        return episode(state) && prompt.index in keys && keys[prompt.index] == prompt.tool
    }
}

private fun EpisodePack.toolKeys(asset: AssetId): Map<Int, String?> =
    buildMap {
        interactions.forEachIndexed { index, interaction ->
            if (interaction.usesObject(asset)) put(index, interaction.tool)
        }
    }

private fun InteractionDef.usesObject(asset: AssetId): Boolean =
    present == Presentation.TOOL &&
        options.any { option ->
            option.targets.any { it is Target.Hotspot && it.asset == asset }
        }
