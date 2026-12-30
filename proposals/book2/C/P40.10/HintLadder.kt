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
internal data class HintPage(
    val current: HintStep?,
    val remaining: Int,
    val valid: () -> Boolean,
    val request: (() -> Unit)?
)

/** Keep one ladder per open occurrence on the UI thread. Only a positive engine receipt advances it. */
internal class HintLadder private constructor(
    val interaction: Int,
    private val occurrence: Long,
    private val steps: List<HintStep>,
    private val decision: Boolean,
    private val hasBoundTargets: Boolean,
    private val policy: ToolFallback,
    private val prompt: Any?,
    private var accepted: Int,
) {
    constructor(
        interaction: Int,
        occurrence: Long,
        written: List<String>,
        shape: ShapeHint?,
        hasBoundTargets: Boolean,
        title: ToolFallback,
        override: ToolFallback? = null,
        prompt: Any? = null,
    ) : this(
        interaction, occurrence, buildList {
            // Decisions have no shape even if stale written hints were attached.
            if (shape == null) return@buildList
            for (text in written) add(HintStep.Written(text))
            val valid = if (shape.kind == KindWord.Group) (shape.count ?: 0) >= 2 else shape.count == null
            if (!valid) return@buildList
            add(HintStep.Kind(shape.copy(place = null)))
            val place = shape.place
            if (place != null && place.name.isNotBlank() && place.appName.isNotBlank()) add(HintStep.Place(shape))
        }, shape == null, hasBoundTargets, override ?: title, prompt, 0
    )

    private var gate = RequestGate(1)
    private var closed = false
    private var offered = false
    private var revision = 0L
    private var pendingRevision = 0L

    fun close() {
        closed = true
    }

    // Preparation can redraw and revoke the very step the writer is about to commit.
    fun acceptsPrompt(candidate: Any) = !closed && (prompt == null || candidate === prompt) &&
        (gate.canRequest || pendingRevision == revision)

    /** Transfer the exact accepted prefix to one replacement presenter for this prompt. */
    fun restore(
        prompt: Any, interaction: Int, occurrence: Long, policy: ToolFallback = this.policy
    ): HintLadder? {
        if (closed || !gate.canRequest || prompt !== this.prompt) return null
        if (interaction != this.interaction || occurrence != this.occurrence) return null
        close()
        return HintLadder(interaction, occurrence, steps, decision, hasBoundTargets, policy, prompt, accepted)
    }

    /** On return the selected writer supplies this prompt's committed receipts in order. Never resend them. */
    fun resume(prompt: Any, facts: StuckFacts, receipts: List<HintTaken>): HintLadder? {
        if (closed || this.prompt !== prompt || accepted != 0 || !gate.canRequest) return null
        val count = facts.hintSteps
        if (count > steps.size + 1 || count != receipts.size) return null
        var ordinal = 0
        for (receipt in receipts) {
            if (ordinal >= count || receipt != hintAt(ordinal)) return null
            ordinal++
        }
        // A borrowed list may run a callback while read. Never overwrite a locally accepted step.
        if (ordinal != count || accepted != 0) return null
        return restore(prompt, interaction, occurrence)?.also { it.accepted = count }
    }

    private fun hintAt(ordinal: Int): HintTaken {
        val type = when (steps.getOrNull(ordinal) ?: HintStep.Options) {
            is HintStep.Written -> HintType.Written
            is HintStep.Kind -> HintType.Kind
            is HintStep.Place -> HintType.Place
            HintStep.Options -> HintType.Options
        }
        return HintTaken(interaction, occurrence, ordinal, type)
    }

    private fun refresh(facts: StuckFacts): Boolean {
        if (closed) return false
        if (prompt != null && facts.hintSteps != accepted) {
            revision++
            return false
        }
        // Only an unbound tool needs the Level 0 bypass. Decisions obey their title policy.
        val options = showOptions(decision || hasBoundTargets, facts.misses, facts.waitingMs, policy)
        if (offered != options) {
            offered = options
            revision++
        }
        return true
    }

    fun page(facts: StuckFacts, send: (HintTaken) -> Boolean) = page(facts, { facts }, send)

    fun page(
        facts: StuckFacts,
        latest: () -> StuckFacts?,
        send: (HintTaken) -> Boolean
    ): HintPage? {
        if (!refresh(facts)) return null
        val size = steps.size + if (offered) 1 else 0
        if (size == 0 || accepted > size) return null
        val current = when (accepted) {
            0 -> null
            steps.size + 1 -> HintStep.Options
            else -> steps[accepted - 1]
        }
        val ticket = gate
        val issued = revision
        fun live() = !closed && issued == revision && ticket === gate
        fun valid(): Boolean {
            if (!live()) return false
            val now = latest() ?: return false
            return live() && refresh(now) && live()
        }
        if (accepted == size) return HintPage(current, 0, ::valid, null)
        return HintPage(current, size - accepted, ::valid) {
            if (live()) ticket.request {
                pendingRevision = issued
                // A failed facts read cannot have written a receipt. A thrown send might have.
                val ready = try {
                    valid()
                } catch (failure: Throwable) {
                    ticket.rejected()
                    throw failure
                }
                if (ready && send(hintAt(accepted))) {
                    accepted++
                    gate = RequestGate(1)
                } else {
                    ticket.rejected()
                }
            }
        }
    }
}
