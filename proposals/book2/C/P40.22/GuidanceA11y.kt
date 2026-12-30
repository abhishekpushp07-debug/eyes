package studio.surfaces.guide

import java.util.concurrent.CancellationException
import studio.engine.query.StuckFacts
import studio.kernel.Log
import studio.script.model.Skill
import studio.ui.phone.guide.ReturningPlayer
import studio.ui.phone.guide.ReturningPlayer.Prompt
import studio.ui.phone.guide.SkillBook

/** One serialized host. Replacing a profile retires every prompt before publishing the next selection. */
internal class GuidanceProfiles {
    private var current: Selection? = null

    fun clear() {
        current?.player?.storyReset()
        current = null
    }

    fun select(player: ReturningPlayer, book: SkillBook): Selection {
        clear()
        return Selection(player, book).also { current = it }
    }

    inner class Selection(val player: ReturningPlayer, private val book: SkillBook) {
        fun open(primary: Skill): Prompt? = if (current === this) player.open(book, primary) else null

        /** Share this sink between the sheet and reader. Only commit may write a receipt. */
        fun hints(
            prompt: Prompt,
            ladder: HintLadder,
            ready: (HintTaken) -> Boolean,
            commit: (HintTaken) -> Boolean
        ): (HintTaken) -> Boolean = send@{ hint ->
            val view = prompt.presentation ?: return@send false
            fun live() = current === this && prompt.presentation === view && ladder.acceptsPrompt(prompt)
            if (!live()) return@send false
            try {
                val prepared = try {
                    ready(hint)
                } catch (failure: Exception) {
                    if (failure is CancellationException || failure is InterruptedException) throw failure
                    Log.d("Guidance") { "Hint preparation failed: ${failure.javaClass.simpleName}" }
                    false
                }
                // A thrown commit may already have written. Only the writer can resolve that outcome.
                prepared && live() && commit(hint) && current === this
            } finally {
                // A late acknowledgement still belongs to the original writer, never to the next selection.
                if (current !== this) ladder.close()
            }
        }
    }
}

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

    fun restore(polite: (String) -> Unit) = restore(reader, polite)

    /** Changing reader mode invalidates the old completion, but never grants another demonstration. */
    fun restore(reader: Boolean, polite: (String) -> Unit): GuidanceA11y? {
        if (transferred || view == null || prompt.presentation == null || view === prompt.presentation) return null
        transferred = true
        return GuidanceA11y(reader, policy, prompt, polite).also {
            if (reader && this.reader) it.spokenAt = spokenAt
            it.announced = announced
        }
    }

    fun promptSpoken(nowMs: Long) {
        if (reader && view != null && prompt.presentation === view && nowMs >= 0 && spokenAt == null) spokenAt = nowMs
    }

    fun visible(
        nowMs: Long,
        context: CoachContext,
        mark: CoachMark,
        gesture: String
    ): Boolean {
        if (view == null || view !== prompt.presentation) return false
        val timed = if (reader) context.afterRead(nowMs, spokenAt) else context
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

// Redraws share both identities. A presenter transfer changes the ladder, a settings return changes the view.
private val openingDestinations = java.util.Collections.synchronizedSet(mutableSetOf<Pair<HintLadder, Any>>())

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
    fun latest() = if (selected()) facts().takeIf { selected() } else null
    val state = latest() ?: return emptyList()
    // A label callback may accept a sibling request. Check the page gate without rereading host facts.
    var labelFacts: StuckFacts? = state
    val shown = page(state, { labelFacts ?: latest() }, send) ?: return emptyList()
    fun current() = selected() && shown.valid()
    fun destination(label: String, open: () -> Unit) = HintButton(label) activate@{
        val owner = this@buttons to view
        if (!openingDestinations.add(owner)) return@activate
        try {
            if (shown.valid()) open()
        } finally {
            openingDestinations.remove(owner)
        }
    }
    val accepted = state.hintSteps.toLong()
    val buttons = buildList {
        when (val step = shown.current) {
            is HintStep.Place -> {
                val place = checkNotNull(step.hint.place)
                add(destination(openLabel(place.appName)) { openApp(place.app) })
            }
            HintStep.Options -> add(destination(optionsLabel) { options(interaction) })
            else -> Unit
        }
        for (depth in 1..shown.remaining) {
            if (!current()) return emptyList()
            val action = if (depth == 1) shown.request else null
            add(HintButton(disclosure(accepted + depth, accepted + shown.remaining), action))
        }
    }
    if (!current()) return emptyList()
    labelFacts = null // Button taps must use live facts again.
    return buttons
}
