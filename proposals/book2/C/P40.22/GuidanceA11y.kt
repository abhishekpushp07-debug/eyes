package studio.surfaces.guide

import studio.engine.query.StuckFacts
import studio.ui.phone.guide.ReturningPlayer.Prompt

/** Retain with one prompt. The reader's completion and frame use the same foreground director clock. */
internal class GuidanceA11y(
    private val reader: Boolean,
    private val policy: CoachPolicy,
    private val prompt: Prompt,
    private val polite: (String) -> Unit
) {
    private val view = prompt.presentation
    private var transferred = false
    private var spokenAt: Long? = null
    private var announced = false

    /** Replace the speech sink on return without restarting a completed read or repeating a mark. */
    fun restore(polite: (String) -> Unit): GuidanceA11y? {
        if (transferred || view == null || prompt.presentation == null || view === prompt.presentation) return null
        transferred = true
        return GuidanceA11y(reader, policy, prompt, polite).also {
            it.spokenAt = spokenAt
            it.announced = announced
        }
    }

    fun promptSpoken(nowMs: Long) {
        if (view != null && prompt.presentation === view && nowMs >= 0 && spokenAt == null) spokenAt = nowMs
    }

    fun visible(
        nowMs: Long,
        context: CoachContext,
        mark: CoachMark,
        gesture: String
    ): Boolean {
        if (view == null || view !== prompt.presentation) return false
        val start = spokenAt
        val ready = start != null && nowMs >= start
        val timed = if (!reader) context else context.copy(
            idleMs = if (ready) minOf(context.idleMs, nowMs - checkNotNull(start)) else 0,
            promptSpoken = ready && context.promptSpoken
        )
        val visible = prompt.whileActive {
            policy.visible(timed, prompt.available, prompt.returning) { prompt.claim(timed.stuck) }
        }
        if (!visible) return false
        if (reader && !announced) {
            announced = true
            polite(tipDescription(mark.line, gesture))
            if (view !== prompt.presentation) return false
            return policy.visible(timed, firstTime = false, returning = prompt.returning)
        }
        return true
    }
}

/** Merge a tip's name and description into one spoken node. Never request focus for an announcement. */
internal fun tipDescription(name: String, description: String) = "$name\n$description"

internal data class HintButton(val label: String, val activate: (() -> Unit)?)

/** Label by increasing disclosure. Only the next reveal is enabled. Keep destinations hidden until revealed. */
internal fun HintLadder.buttons(
    prompt: Prompt,
    facts: () -> StuckFacts,
    disclosure: (depth: Long, total: Long) -> String,
    openLabel: (String) -> String,
    openApp: (Int) -> Unit,
    optionsLabel: String,
    options: (Int) -> Unit,
    send: (HintTaken) -> Boolean
): List<HintButton> {
    val view = prompt.presentation ?: return emptyList()
    fun selected() = view === prompt.presentation && acceptsPrompt(prompt)
    if (!selected()) return emptyList()
    val state = facts()
    if (!selected()) return emptyList()
    // A successful writer receipt survives even if the callback entered settings.
    fun deliver(event: HintTaken) = selected() && send(event)
    val shown = page(state, ::deliver) ?: return emptyList()
    val accepted = state.hintSteps.toLong()
    fun current(): Boolean {
        if (!selected()) return false
        val latest = facts()
        return selected() && page(latest, ::deliver)?.let { it.current === shown.current } == true
    }
    val buttons = buildList {
        when (val step = shown.current) {
            is HintStep.Place -> {
                val place = checkNotNull(step.hint.place)
                add(HintButton(openLabel(place.appName)) { if (current()) openApp(place.app) })
            }
            HintStep.Options -> add(HintButton(optionsLabel) { if (current()) options(interaction) })
            else -> Unit
        }
        for (depth in 1..shown.remaining) {
            if (!selected()) return emptyList()
            val action: (() -> Unit)? = if (depth == 1) {
                { if (current()) shown.request?.invoke() }
            } else null
            add(HintButton(disclosure(accepted + depth, accepted + shown.remaining), action))
        }
    }
    return if (selected()) buttons else emptyList()
}
