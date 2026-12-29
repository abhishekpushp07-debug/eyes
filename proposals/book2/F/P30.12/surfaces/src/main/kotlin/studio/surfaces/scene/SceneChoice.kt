package studio.surfaces.scene

import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.card.HeavyChoice

/** One mounted occurrence. Draw outcome beats from the director's revealed projection only. */
internal class SceneChoice<Id : Any>(
    private val sheet: DecisionSheet<Id>,
    heavy: Boolean,
    secondTap: Boolean,
    private val send: (Id) -> Unit,
) {
    enum class Style { UPRIGHT_SPEECH, ITALIC_ACTION }

    private val hold = if (heavy) HeavyChoice<Id>(secondTap) else null
    private var mounted = true
    val asking: Boolean get() = mounted && sheet.visible
    val confirmation: Id? get() = hold?.confirmation

    fun draw(
        promptBeat: (DecisionPrompt) -> Unit,
        fullWidthRow: (DecisionRow<Id>, Style) -> Unit,
        revealedOutcome: () -> Unit,
    ) {
        if (!mounted) return
        if (!asking) return revealedOutcome()
        promptBeat(sheet.prompt)
        for (row in sheet.rows) {
            val label = row.text.trim()
            val spoken = label.length >= 2 && (label.first() == '"' && label.last() == '"' ||
                label.first() == '“' && label.last() == '”')
            fullWidthRow(row, if (spoken) Style.UPRIGHT_SPEECH else Style.ITALIC_ACTION)
        }
    }

    private fun enabled(id: Id) = asking && sheet.rows.any { it.id == id && it.enabled }

    fun tap(id: Id) {
        if (!enabled(id)) return
        if (hold == null) sheet.choose(id, send) else hold.select(id)
    }

    fun begin(id: Id, nowMs: Long) {
        cancel()
        if (enabled(id) && nowMs >= 0) hold?.begin(id, nowMs)
    }

    fun progress(id: Id, nowMs: Long): Float = hold?.progress(id, nowMs) ?: 0f

    fun tick(id: Id, nowMs: Long) {
        if (enabled(id)) hold?.tick(id, nowMs) { sheet.choose(it, send) }
    }

    fun confirm(id: Id) {
        if (enabled(id)) hold?.confirm(id) { sheet.choose(it, send) }
    }

    fun cancel() {
        hold?.cancel()
    }

    /** Supply the matching interaction's tried handles only after the reply finishes. */
    fun retry(tried: Set<Id>): Boolean = mounted && sheet.retry(tried)

    fun dispose() {
        cancel()
        mounted = false
    }
}
