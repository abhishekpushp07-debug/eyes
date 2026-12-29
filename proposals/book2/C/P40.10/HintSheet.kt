package studio.surfaces.guide

import studio.engine.query.GuidanceTable
import studio.engine.query.StuckFacts
import studio.engine.query.stuckLevel
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.lexicon.HintWords

internal enum class HintLink { Overflow, Bar }
internal sealed interface HintAction {
    data class OpenApp(val app: Int, val label: String) : HintAction
    data class Options(val interaction: Int, val label: String) : HintAction
}

internal data class HintSheet(
    val link: HintLink,
    val linkText: String,
    val title: String,
    val line: String?,
    private val destination: HintAction?,
    val remaining: String,
    val next: String?,
    val request: (() -> Unit)?,
    private val valid: () -> Boolean,
) {
    val action get() = destination?.takeIf { valid() }
}

/** Bind a visual sheet to one presentation, including when settings returns to the same prompt. */
internal fun HintLadder.sheetFor(
    prompt: Any,
    presentation: () -> Any?,
    facts: () -> StuckFacts,
    table: GuidanceTable,
    words: HintWords,
    ui: Lexicon,
    send: (HintTaken) -> Boolean,
): HintSheet? {
    if (!acceptsPrompt(prompt)) return null
    val view = presentation() ?: return null
    fun current() = presentation() === view && acceptsPrompt(prompt)
    fun latest() = if (current()) facts().takeIf { current() } else null
    val state = latest() ?: return null
    val shown = sheet(state, table, words, ui, send, ::latest)
    return shown.takeIf { current() }
}

internal fun HintLadder.sheet(
    facts: StuckFacts,
    table: GuidanceTable,
    words: HintWords,
    ui: Lexicon,
    send: (HintTaken) -> Boolean,
    latest: () -> StuckFacts? = { facts },
): HintSheet? {
    val page = page(facts, latest, send) ?: return null
    var action: HintAction? = null
    val line = when (val step = page.current) {
        null -> null
        is HintStep.Written -> step.text
        is HintStep.Kind -> words.kind(step.hint.kind, step.hint.count)
        is HintStep.Place -> {
            val place = checkNotNull(step.hint.place)
            action = HintAction.OpenApp(place.app, place.appName)
            words.place(place.word, place.name)
        }
        HintStep.Options -> {
            action = HintAction.Options(interaction, ui.text(LexKeys.DECISION_SHOW_OPTIONS))
            null
        }
    }
    return HintSheet(
        if (stuckLevel(facts, table) == 0) HintLink.Overflow else HintLink.Bar,
        ui.text(LexKeys.HINT_LINK),
        ui.text(LexKeys.HINT_TITLE),
        line,
        action,
        ui.text(LexKeys.HINT_REMAINING, "count" to page.remaining.toString()),
        if (page.request == null) null else ui.text(LexKeys.HINT_NEXT),
        page.request,
        page.valid,
    )
}
