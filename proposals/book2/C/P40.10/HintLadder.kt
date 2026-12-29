package studio.surfaces.guide

import studio.engine.query.StuckFacts
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord
import studio.surfaces.card.HintSheet as RequestGate
import studio.surfaces.tool.ToolFallback
import studio.surfaces.tool.showOptions

/** Only visible container labels and the app destination cross into this projection. */
internal data class HintPlace(val app: Int, val appName: String, val word: PlaceWord, val name: String)
internal data class ShapeHint(val kind: KindWord, val count: Int? = null, val place: HintPlace? = null)

internal sealed interface HintStep {
    data class Written(val text: String) : HintStep
    data class Kind(val hint: ShapeHint) : HintStep
    data class Place(val hint: ShapeHint) : HintStep
    data object Options : HintStep
}

internal enum class HintType { Written, Kind, Place, Options }
internal data class HintTaken(val interaction: Int, val occurrence: Long, val ordinal: Int, val kind: HintType)
internal data class HintPage(val current: HintStep?, val remaining: Int, val request: (() -> Unit)?)

/** Keep one ladder per open occurrence on the UI thread. Only a positive engine receipt advances it. */
internal class HintLadder(
    val interaction: Int,
    private val occurrence: Long,
    written: List<String>,
    shape: ShapeHint?,
    private val hasBoundTargets: Boolean,
    private val title: ToolFallback,
    private val override: ToolFallback? = null,
) {
    private val decision = shape == null
    private val steps = buildList {
        // P40.08 supplies no shape for a decision, even if stale written hints were attached.
        if (shape != null) {
            for (text in written) add(HintStep.Written(text))
            val valid = if (shape.kind == KindWord.Group) (shape.count ?: 0) >= 2 else shape.count == null
            if (!valid) return@buildList
            add(HintStep.Kind(shape.copy(place = null)))
            val place = shape.place
            if (place != null && place.name.isNotBlank() && place.appName.isNotBlank()) add(HintStep.Place(shape))
        }
    }
    private var accepted = 0
    private var gate = RequestGate(1)
    private var closed = false
    private var offered = false
    private var revision = 0L

    fun close() {
        closed = true
    }

    fun page(facts: StuckFacts, send: (HintTaken) -> Boolean): HintPage? {
        if (closed) return null
        // Only an unbound tool needs the Level 0 bypass. Decisions obey their title policy.
        val options = showOptions(decision || hasBoundTargets, facts.misses, facts.waitingMs, title, override)
        if (offered != options) {
            offered = options
            revision++
        }
        val size = steps.size + if (options) 1 else 0
        if (size == 0 || accepted > size) return null
        val current = when (accepted) {
            0 -> null
            steps.size + 1 -> HintStep.Options
            else -> steps[accepted - 1]
        }
        if (accepted == size) return HintPage(current, 0, null)
        val ticket = gate
        val issued = revision
        val type = when (steps.getOrNull(accepted) ?: HintStep.Options) {
            is HintStep.Written -> HintType.Written
            is HintStep.Kind -> HintType.Kind
            is HintStep.Place -> HintType.Place
            HintStep.Options -> HintType.Options
        }
        return HintPage(current, size - accepted) {
            if (!closed && issued == revision && ticket === gate) ticket.request {
                if (send(HintTaken(interaction, occurrence, accepted, type))) {
                    accepted++
                    gate = RequestGate(1)
                } else {
                    ticket.rejected()
                }
            }
        }
    }
}
