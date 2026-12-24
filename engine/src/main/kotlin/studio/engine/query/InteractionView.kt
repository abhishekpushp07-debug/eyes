package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonObject
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.actTargets
import studio.engine.vm.choiceDirection
import studio.engine.vm.dismissible
import studio.engine.vm.offerOptions
import studio.engine.world.Attempt
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.ir.Presentation as Present

public data class OptionView(
    val index: Int,
    val label: String,
    val tried: Boolean,
)

public data class AnchorView(
    val thread: ThreadId,
    val seq: Int,
)

@Suppress("LongParameterList")
public data class InteractionView(
    val index: Int,
    val present: Present,
    val tool: String?,
    val prompt: String,
    val options: PersistentList<OptionView>,
    val anchor: AnchorView?,
    val patienceLeft: Int?,
    val dismissible: Boolean,
    val hints: Int,
    val actTargets: PersistentSet<Target>,
) {
    /** Only the last hint that was actually journaled is available to the renderer. */
    public class DecisionInfo internal constructor(
        public val heavy: Boolean,
        public val remaining: Int,
        public val revealed: String?,
    )

    /** A visible prompt, public metadata and revealed sources. Option-to-target assignments stay in the VM. */
    public class ArgumentView internal constructor(
        public val fields: JsonObject,
        public val images: PersistentMap<String, JsonObject>,
        public val lengths: PersistentSet<Int>,
        public val evidence: PersistentList<Pair<Target, String>>,
        art: ComparisonArt,
    ) {
        public val development: Boolean = art.development
        public val placeholders: Boolean = art.placeholders
    }

    public interface ComparisonFeedback {
        public fun record(frame: SessionState): Int

        public fun elapsed(
            frame: SessionState,
            elapsedMs: Long,
        ): Unit = Unit

        public fun options(frame: SessionState): PersistentList<OptionView>

        public fun confirm(
            frame: SessionState,
            option: OptionView,
            submit: (Target) -> Unit,
        ): Boolean

        public companion object {
            public operator fun invoke(owner: TitleSession): ComparisonFeedback = BoundComparisonFeedback(owner)
        }
    }
}

/** Return only facts already available to the player. Closed prompts disappear from this query. */
public fun World.interactionView(
    pack: EpisodePack,
    index: Int,
): InteractionView? {
    if (pending.interaction != index && index !in pending.optional) return null
    val def = pack.interactions.getOrNull(index) ?: return null
    val attempt = pending.attempt(index)
    val source = attempt.anchor
    val contact = source?.contact?.takeUnless { def.resolve == Resolution.COMMIT }
    return InteractionView(
        index = index,
        present = def.present,
        tool = def.tool,
        prompt = def.prompt,
        options = pack.visibleOptions(index, attempt),
        anchor = source?.seq?.let { AnchorView(source.thread, it) },
        patienceLeft = contact?.let { patience[it] },
        dismissible = def.dismissible && !attempt.dismissed,
        hints = attempt.hints,
        actTargets = pack.actTargets(index, attempt.tried).filter { allowsInfo(pack, it) }.toPersistentSet(),
    )
}

private fun EpisodePack.visibleOptions(
    index: Int,
    attempt: Attempt,
): PersistentList<OptionView> {
    val def = interactions[index]
    if (def.present == Present.PROOF) return persistentListOf()
    if (def.fullyBound() && (def.tool == "search" || !offerOptions(index, attempt.misses))) return persistentListOf()
    return def.options
        .mapIndexed { position, option ->
            OptionView(position, option.label, position in attempt.tried)
        }.toPersistentList()
}

/** An unbound option needs a list fallback even when other options have working targets. */
private fun InteractionDef.fullyBound(): Boolean =
    (present == Present.TOOL || present == Present.ACTION) &&
        options.all { option ->
            option.targets.any { it !is Target.Pick }
        }

public fun SessionState.decisionInfo(request: InteractionView): DecisionInfo? = visibleDecisionInfo(request)

public fun SessionState.argumentView(request: InteractionView): ArgumentView? = visibleArgumentView(request)

/** Search and overlay comparisons require a fresh target lookup, never a plain numbered answer. */
public fun SessionState.delayedOptions(elapsedMs: Long): PersistentList<OptionView> {
    val prompt = interaction ?: return persistentListOf()
    val delay = toolOptionDelayMs ?: return persistentListOf()
    val pack = view.pack ?: return persistentListOf()
    if (elapsedMs < delay || prompt.present != Present.TOOL || prompt.tool == "search") return persistentListOf()
    val index = prompt.index
    if (prompt.tool == "compare" && pack.overlayComparison(index)) return persistentListOf()
    val tried =
        view.raw.pending
            .attempt(index)
            .tried
    return pack.interactions[index]
        .options
        .mapIndexed { number, option ->
            OptionView(number, option.label, number in tried)
        }.toPersistentList()
}

private fun EpisodePack.overlayComparison(index: Int): Boolean =
    choiceDirection(index)?.get("form") == kotlinx.serialization.json.JsonPrimitive("overlay")

/** Shows only currently usable pins, in acquisition order, when the title allows this hint. */
public fun SessionState.proofOptions(
    index: Int,
    elapsedMs: Long = 0L,
): PersistentList<PinId> = visibleProofOptions(index, elapsedMs)

/** Countdown for one revealed, title-enabled proof. Hidden questions supply no scheduling metadata. */
public fun SessionState.proofOptionDelayMs(index: Int): Long? = proofDelay(index)

/** Published counts only. Local misses are merged by the active playback. */
public fun SessionState.recordedToolMisses(): PersistentMap<Int, Int> = visibleToolMisses()

/** Resolve only a currently visible message during a live request for evidence. */
public fun TitleSession.argumentMessage(
    frame: SessionState,
    thread: ThreadId,
    seq: Int,
): Target.Message? = visibleArgumentMessage(frame, thread, seq)
