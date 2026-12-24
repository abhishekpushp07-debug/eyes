package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.offerOptions
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target

/** A miss outside every region is presentation state. No story input or save is produced. */
public typealias ComparisonFeedback = InteractionView.ComparisonFeedback

internal class BoundComparisonFeedback(
    private val owner: TitleSession,
    private val placeholdersOnly: Boolean = false,
) : ComparisonFeedback {
    private val playback = owner.state.value.playback
    private val misses = mutableMapOf<Int, Int>()

    private val durations = mutableMapOf<Int, Long>()

    override fun elapsed(
        frame: SessionState,
        elapsedMs: Long,
    ) {
        val index = eligible(frame) ?: return
        durations[index] = maxOf(durations[index] ?: NO_ELAPSED_MS, elapsedMs)
    }

    override fun record(frame: SessionState): Int {
        val index = eligible(frame) ?: return NONE
        val previous = misses[index] ?: NONE
        val count = if (previous == Int.MAX_VALUE) previous else previous.inc()
        misses[index] = count
        return count
    }

    override fun options(frame: SessionState): PersistentList<OptionView> {
        val index = eligible(frame) ?: return persistentListOf()
        val pack = frame.view.pack ?: return persistentListOf()
        val tried =
            frame.view.raw.pending
                .attempt(index)
                .tried
        if (placeholdersOnly) return pack.declaredRows(index, tried)
        return pack.comparisonOptions(index, misses[index] ?: NONE, tried, durations[index] ?: NO_ELAPSED_MS)
    }

    /** Option mappings stay private. Confirming sends one real, authorised hotspot via the mounted host. */
    override fun confirm(
        frame: SessionState,
        option: OptionView,
        submit: (Target) -> Unit,
    ): Boolean {
        if (option.tried || option !in options(frame)) return false
        val index = eligible(frame) ?: return false
        val definition =
            frame.view.pack
                ?.interactions
                ?.getOrNull(index) ?: return false
        val targets = definition.options.getOrNull(option.index)?.targets ?: return false
        val point = targets.firstOrNull { it is Target.Hotspot } ?: return false
        if (frame !== owner.state.value) return false
        submit(point)
        return true
    }

    private fun eligible(frame: SessionState): Int? {
        if (frame.playback != playback || owner.state.value !== frame) return null
        val prompt = frame.interaction ?: return null
        if (prompt.tool != "compare") return null
        val view = frame.argumentView(prompt) ?: return null
        if (placeholdersOnly && (!view.development || !view.placeholders || frame.decisionContext == null)) return null
        return prompt.index.takeIf { (view.fields["form"] as? JsonPrimitive)?.content == "overlay" }
    }

    private companion object {
        const val NONE = 0
        const val NO_ELAPSED_MS = 0L
    }
}

internal fun EpisodePack.comparisonOptions(
    index: Int,
    misses: Int,
    tried: Set<Int>,
    elapsedMs: Long = 0L,
): PersistentList<OptionView> {
    if (!offerOptions(index, misses, elapsedMs)) return persistentListOf()
    return declaredRows(index, tried)
}

private fun EpisodePack.declaredRows(
    index: Int,
    tried: Set<Int>,
): PersistentList<OptionView> {
    val prompt = interactions.getOrNull(index) ?: return persistentListOf()
    return prompt.options
        .mapIndexed { i, option ->
            OptionView(i, option.label, i in tried)
        }.toPersistentList()
}

private const val FIRST_MISS = 1

/** Journaled tool misses from an entirely published frame. No targets or message content are exposed. */
internal fun SessionState.visibleToolMisses(): PersistentMap<Int, Int> {
    val source = view.raw
    if (view.revealed != source.seq || director.revealed != view.revealed) return persistentMapOf()
    val counts = persistentMapOf<Int, Int>().builder()
    for ((index, attempt) in source.pending.attempts) {
        if (attempt.misses >= FIRST_MISS) counts[index] = attempt.misses
    }
    return counts.build()
}
