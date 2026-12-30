package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonObject
import studio.engine.director.TimePolicy
import studio.engine.edit.asRead
import studio.engine.phone.looks
import studio.engine.phone.standsIn
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.engine.vm.actTargets
import studio.engine.vm.dismissible
import studio.engine.vm.matchingOption
import studio.engine.vm.offerOptions
import studio.engine.vm.saysNothing
import studio.engine.vm.selection
import studio.engine.world.Attempt
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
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
    val context: Ctx = OpContext.InScene,
) {
    /** The tool stays open while the player fetches things from other apps. */
    public val roams: Boolean get() = tool in ToolKinds.roaming

    /** The tool is asked in a room and answered there. For every other one the scene gives way to his phone. */
    public val inRoom: Boolean get() = tool in ToolKinds.inRoom

    /** Clock controls reveal the accepted shapes, never the expected row or endpoints. */
    public class ClockInputs internal constructor(
        public val rows: Boolean,
        public val intervals: Boolean,
    )

    /** A reader may display generic controls. The option labels and accepted values stay in the engine. */
    public class FileAnswers internal constructor(
        public val line: Boolean,
        public val text: Boolean,
        public val row: Boolean,
        public val gap: Boolean,
        public val message: Boolean,
        public val region: Boolean,
        public val detail: Boolean,
        public val post: Boolean,
        public val comment: Boolean,
    )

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

            /** Only a non-debuggable client needs a list for a development overlay without real images. */
            public fun unavailableArt(
                owner: TitleSession,
                debuggable: Boolean,
            ): ComparisonFeedback? = if (debuggable) null else BoundComparisonFeedback(owner, placeholdersOnly = true)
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
        context = standsIn(attempt.context, pack),
    )
}

private fun EpisodePack.visibleOptions(
    index: Int,
    attempt: Attempt,
): PersistentList<OptionView> {
    val def = interactions[index]
    if (def.present == Present.PROOF) return persistentListOf()
    if (def.fullyBound() && (!offerOptions(index, attempt.misses) || def.messageSearch())) return persistentListOf()
    return def.options
        .mapIndexed { position, option ->
            OptionView(position, option.label, position in attempt.tried)
        }.toPersistentList()
}

/** Only message search needs a revealed row lookup before exposing a fallback label. */
private fun InteractionDef.messageSearch(): Boolean =
    tool == "search" && options.any { option -> option.targets.any { it is Target.Message } }

/** An unbound option needs a list fallback even when other options have working targets. */
private fun InteractionDef.fullyBound(): Boolean =
    (present == Present.TOOL || present == Present.ACTION) &&
        options.all { option ->
            option.targets.any { it !is Target.Pick }
        }

public fun SessionState.decisionInfo(request: InteractionView): DecisionInfo? = visibleDecisionInfo(request)

public fun SessionState.argumentView(request: InteractionView): ArgumentView? = visibleArgumentView(request, null)

/** Only an active session knows which old conversations belong to the file directory. */
public fun TitleSession.argumentView(
    frame: SessionState,
    request: InteractionView,
): ArgumentView? {
    val files = fileProjection(frame) ?: return null
    return frame.visibleArgumentView(request, files).takeIf { state.value === frame }
}

/** Search and overlay comparisons require a fresh target lookup. A numbered choice cannot substitute for it. */
public fun SessionState.delayedOptions(elapsedMs: Long): PersistentList<OptionView> = delayedToolRows(elapsedMs)

public fun TitleSession.localToolOptions(
    frame: SessionState,
    misses: Int,
    elapsedMs: Long,
): PersistentList<OptionView> = visibleToolRows(frame, misses, elapsedMs)

public fun TitleSession.confirmLocalToolOption(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    elapsedMs: Long,
    completed: (Boolean) -> Unit,
): Boolean = confirmToolRow(frame, option, misses, elapsedMs, completed)

/** Shows only currently usable pins, in acquisition order, when the title allows this hint. */
public fun SessionState.proofOptions(
    index: Int,
    elapsedMs: Long = 0L,
): PersistentList<PinId> = visibleProofOptions(index, elapsedMs)

/** Countdown for one revealed, title-enabled proof. Hidden questions supply no scheduling metadata. */
public fun SessionState.proofOptionDelayMs(index: Int): Long? = proofDelay(index)

/** Published counts only. Local misses are merged by the active playback. */
public fun SessionState.recordedToolMisses(): PersistentMap<Int, Int> = visibleToolMisses().withTries(this, looks)

/** Resolve only a currently visible message during a live request for evidence. */
public fun TitleSession.argumentMessage(
    frame: SessionState,
    thread: ThreadId,
    seq: Int,
): Target.Message? = visibleArgumentMessage(frame, thread, seq)

/** A locked, hidden or superseded question has no active controls. */
private fun TitleSession.activeTargets(
    frame: SessionState,
    question: InteractionView? = frame.interaction,
): List<Target>? {
    if (question == null || state.value !== frame || frame.decisionContext == null) return null
    if (question.present != Present.TOOL && question.present != Present.ACTION) return null
    val definition =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index) ?: return null
    val pending = frame.view.raw.pending
    val tried = pending.attempt(question.index).tried
    return definition.options.filterIndexed { index, _ -> index !in tried }.flatMap { it.targets }
}

public fun TitleSession.clockInputs(frame: SessionState): InteractionView.ClockInputs? {
    val targets = activeTargets(frame) ?: return null
    if (frame.interaction?.tool != "clock") return null
    return InteractionView.ClockInputs(
        rows = targets.any { it is InfoTarget || it is LogRowTarget || it is Target.Line || it is Target.Pin },
        intervals = targets.any { it is Target.Time },
    )
}

public fun TitleSession.fileAnswers(frame: SessionState): InteractionView.FileAnswers? {
    val targets = activeTargets(frame) ?: return null
    return InteractionView.FileAnswers(
        line = targets.any { it is Target.Line },
        text = targets.any { it is Target.Text },
        row = targets.any { it is LogRowTarget },
        gap = targets.any { it is Target.Time },
        message = targets.any { it is Target.Message },
        region = targets.any { it is Target.Hotspot },
        detail = targets.any { it is DetailTarget },
        post = targets.any { it is PostTarget },
        comment = targets.any { it is CommentTarget },
    )
}

/** An active manual offer can replace a personal save only on its own visible group page. */
public fun SessionState.infoGrant(target: InfoTarget): PinId? = matchingInfoGrant(target)

/** A granted action can name an earlier message whose history is absent from this build. */
public fun SessionState.earlierMessageGrant(thread: ThreadId): PinId? = matchingEarlierGrant(thread)

public fun TitleSession.acceptsAppAnswer(frame: SessionState): Boolean =
    activeTargets(frame)?.any { it is Target.App } == true

/** Whether a button has to say it for him that he says nothing to that [question]. Where a clock runs for him he only waits. */
public fun SessionState.isSilent(question: Int): Boolean =
    view.pack?.saysNothing(question, running = director.timePolicy != TimePolicy.Untimed) == true

/** The same for the open question, as long as he has not tried it: a wrong silence is not offered twice. */
public fun TitleSession.takesSilence(frame: SessionState): Boolean {
    val question = frame.interaction ?: return false
    return frame.isSilent(question.index) && activeTargets(frame)?.contains(Nothing) == true
}

/** A confirmed, displayed answer enters the journal only if a writer named it, including retry replies. */
public fun TitleSession.submitAnswer(
    frame: SessionState,
    input: Input.Submit,
    miss: (SessionState) -> Unit,
): Boolean = routeAnswer(frame, input, miss) { answer -> playFrom(frame, answer) { _, _ -> } }

/** Keep the mounted surface's delivery receipt while handling unnamed visible targets locally. */
public fun TitleSession.routeAnswer(
    frame: SessionState,
    answer: Input.Submit,
    miss: (SessionState) -> Unit,
    send: (Input.Submit) -> Unit,
): Boolean {
    val input = frame.view.asRead(answer)
    val targets = activeTargets(frame, frame.question(input.interaction)) ?: return false
    if (!permitsAnswer(frame, input, targets)) return false
    val pack = frame.view.pack ?: return false
    val target = input.target
    if (!frame.view.raw.allowsInfo(pack, target)) return false
    val selected = frame.view.raw.selection(target, input.seq) ?: return false
    if (state.value !== frame) return false
    if (pack.interactions[input.interaction].matchingOption(selected) == null) {
        miss(frame)
    } else {
        send(input)
    }
    return true
}
