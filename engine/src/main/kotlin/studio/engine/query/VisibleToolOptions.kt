package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.bench.BENCH
import studio.engine.bench.visibleSound
import studio.engine.phone.UNLOCK
import studio.engine.place.Places
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ToolKinds
import studio.engine.vm.choiceDirection
import studio.engine.vm.matches
import studio.engine.vm.matchingOption
import studio.engine.vm.pairUp
import studio.engine.vm.selection
import studio.script.model.ir.Grounds
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.withParts

internal fun SessionState.delayedToolRows(elapsedMs: Long): PersistentList<OptionView> {
    val delay = toolOptionDelayMs ?: return persistentListOf()
    if (elapsedMs < delay) return persistentListOf()
    val prompt = interaction ?: return persistentListOf()
    if (prompt.present != Presentation.TOOL || prompt.tool == "search") return persistentListOf()
    val pack = view.pack ?: return persistentListOf()
    val index = prompt.index
    val form = pack.choiceDirection(index)?.get("form")
    if (prompt.tool == "compare" && form == JsonPrimitive("overlay")) return persistentListOf()
    val tried =
        view.raw.pending
            .attempt(index)
            .tried
    return pack.comparisonOptions(index, NONE, tried, elapsedMs)
}

/** The labels and their concrete targets must belong to the same active, revealed question. */
internal fun TitleSession.visibleToolRows(
    frame: SessionState,
    misses: Int,
    elapsedMs: Long,
): PersistentList<OptionView> {
    if (state.value !== frame || frame.decisionContext == null) return persistentListOf()
    val prompt = frame.interaction ?: return persistentListOf()
    val offered = frame.candidates(prompt, misses, elapsedMs)
    if (prompt.tool in ToolKinds.tables) return rowsInRoom(frame, prompt, offered)
    if (offered.isEmpty()) return persistentListOf()
    return offered.filter { namedInput(frame, prompt, it.index) != null }.toPersistentList()
}

/**
 * In a room somebody waits for him, and he cannot walk away. So the answers for empty hands stand in the list as well, and
 * they stand there at once when nothing that he holds is an answer: no miss would ever bring him further.
 */
private fun TitleSession.rowsInRoom(
    frame: SessionState,
    prompt: InteractionView,
    offered: PersistentList<OptionView>,
): PersistentList<OptionView> {
    val options =
        frame.view.pack
            ?.interactions
            ?.get(prompt.index)
            ?.options ?: return persistentListOf()
    val rows = offered.ifEmpty { prompt.options }
    val named = rows.filter { options[it.index].needsNoPaper() || namedInput(frame, prompt, it.index) != null }
    val waits = offered.isEmpty() && named.isNotEmpty() && options.indices.any { holds(frame, prompt, it) }
    return if (waits) persistentListOf() else named.toPersistentList()
}

/** An answer that he has given already is none any more. */
private fun TitleSession.holds(
    frame: SessionState,
    prompt: InteractionView,
    option: Int,
): Boolean =
    option !in
        frame.view.raw.pending
            .attempt(prompt.index)
            .tried && namedInput(frame, prompt, option) != null

private fun SessionState.candidates(
    prompt: InteractionView,
    misses: Int,
    elapsedMs: Long,
): PersistentList<OptionView> {
    if (toolOptionDelayMs != null) return delayedOptions(elapsedMs)
    if (prompt.present != Presentation.TOOL || prompt.tool !in ToolKinds.counted) return persistentListOf()
    val pack = view.pack ?: return persistentListOf()
    val tried =
        view.raw.pending
            .attempt(prompt.index)
            .tried
    return pack.comparisonOptions(prompt.index, misses, tried)
}

/** MountedControls accepts only published option numbers. Extra labels need a real, still-visible submission. */
internal fun TitleSession.confirmToolRow(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    elapsedMs: Long,
    completed: (Boolean) -> Unit,
): Boolean {
    val prompt = frame.interaction ?: return false
    if (option.tried || option !in visibleToolRows(frame, misses, elapsedMs)) return false
    val input = namedInput(frame, prompt, option.index) ?: Input.Choose(prompt.index, option.index)
    if (state.value !== frame) return false
    playFrom(frame, input) { accepted, _ -> completed(accepted) }
    return true
}

/** What a published label would hand in, and null for every other. */
internal fun TitleSession.toolRowInput(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    elapsedMs: Long,
): Input.Submit? {
    if (option.tried || option !in visibleToolRows(frame, misses, elapsedMs)) return null
    return frame.interaction?.let { namedInput(frame, it, option.index) }
}

private fun TitleSession.namedInput(
    frame: SessionState,
    prompt: InteractionView,
    option: Int,
): Input.Submit? {
    val pack = frame.view.pack ?: return null
    val definition = pack.interactions[prompt.index]
    for (pattern in definition.options[option].targets) {
        val value = concrete(frame, pattern) ?: continue
        val input = Input.Submit(prompt.index, value)
        if (!visibleInput(frame, prompt, input)) continue
        val selected = frame.view.raw.selection(value) ?: continue
        if (definition.matchingOption(selected) == option) return input
    }
    return null
}

private fun TitleSession.concrete(
    frame: SessionState,
    pattern: Target,
): Target? =
    when (pattern) {
        is Target.Message -> visibleMessage(frame, pattern)
        is Grounds -> OpenCase.of(this, frame)?.papersFor(pattern)
        is SetOf -> shownSet(frame, pattern)
        else -> pattern.withParts { concrete(frame, it) }
    }

/** As many parts as he can hand in now, when they are enough. Each is a thing of its own, however loose two of them are. */
private fun TitleSession.shownSet(
    frame: SessionState,
    pattern: SetOf,
): Target? {
    val lines = pattern.items.filterIsInstance<Target.Message>()
    val sources = if (lines.isEmpty()) emptyList() else messageSources(frame).toList()
    val rows = pairUp(lines.map { line -> sources.indices.filter { frame.isMeant(line, sources[it]) } })
    val shown =
        rows.values.map { sources[it] } +
            partsAtHand(frame, pattern.items.filter { it !is Target.Message }.mapNotNull { concrete(frame, it) })
    return shown.toSet().takeIf { it.size >= pattern.enough }?.let { SetOf(it) }
}

private fun TitleSession.visibleMessage(
    frame: SessionState,
    message: Target.Message,
): Target? = (frame.leak()?.messages?.asSequence() ?: messageSources(frame)).firstOrNull { frame.isMeant(message, it) }

/** The row says all of its words, what is said in a voice note too. The piece in his hand keeps that to itself. */
private fun SessionState.isMeant(
    declared: Target.Message,
    piece: Target,
): Boolean = view.raw.selection(piece)?.let(declared::matches) == true

/** What lies in the chats comes before the pages of an old one. */
private fun TitleSession.messageSources(frame: SessionState): Sequence<Target> =
    sequence {
        val prompt = frame.interaction ?: return@sequence
        if (prompt.tool == TIMELINE) return@sequence yieldAll(lineMessages(frame))
        val board = argumentView(frame, prompt) ?: return@sequence
        yieldAll(board.evidence.map { it.first })
        for (page in argumentFiles(frame)) yieldAll(page.passages.map { it.first })
    }

private fun TitleSession.visibleInput(
    frame: SessionState,
    prompt: InteractionView,
    input: Input.Submit,
): Boolean =
    when {
        prompt.tool == Cases.KIND -> OpenCase.of(this, frame)?.permits(input.target) == true
        prompt.handsInPieces -> visibleCrossSubmission(frame, input)
        prompt.tool == "compare" && visiblePaperTarget(frame, prompt, input.target) -> true
        else -> TAKES[prompt.tool]?.invoke(this, frame, input) == true
    }

/** What a tool takes as its one answer: only what the player can see there now. A new tool adds its line. */
private val TAKES =
    mapOf<String?, TitleSession.(SessionState, Input.Submit) -> Boolean>(
        "channel" to { frame, input -> input.target in frame.channel()?.ways.orEmpty() },
        "clock" to { frame, input -> visibleClockTarget(frame, input) },
        "compare" to { frame, input -> frame.pickerRow(this, input.target) },
        "film" to { frame, input -> visibleFilmTarget(frame, input.target) },
        "leak" to { frame, input -> frame.leak(known(frame))?.holds(input.target) == true },
        "place" to { frame, input -> Places.takes(frame, input.target) },
        BENCH to { frame, input -> visibleSound(frame, input.target) },
        TIMELINE to { frame, input -> standsOnLine(frame, input.target, listed = true) },
        UNLOCK to { frame, input -> frame.acceptsCode(input.target) },
    )

private fun SessionState.pickerRow(
    owner: TitleSession,
    target: Target,
): Boolean =
    when (target) {
        is Target.Pin -> target.id in visiblePins().held
        is Target.File -> owner.revealedFiles(this)?.files?.any { it.id == target.id } == true
        else -> false
    }

private const val NONE = 0
