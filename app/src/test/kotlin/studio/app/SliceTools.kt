package studio.app

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.engine.query.argumentView
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import kotlin.math.abs

/** The introduction of a tool comes once he has read, so only then the phone he leaves is the one he comes back to. */
internal fun SlicePlayer.readOn() {
    if (state.interaction?.present != Presentation.TOOL) return
    while (state.director.readUntilMs != NOTHING_LEFT) pass()
    settle(OPENING)
}

/** An already dismissed introduction leaves the tool behind the question bar. */
internal fun SlicePlayer.openTool() {
    val question = checkNotNull(state.interaction)
    val kind = checkNotNull(question.tool)
    val label =
        title.manifest.vocab.tools.entries
            .firstOrNull { it.value == kind }
            ?.key ?: kind

    fun control(allowBar: Boolean): SemanticsNode {
        var target: SemanticsNode? = null
        advanceUntil("tool control at ${question.index}") {
            check(state.interaction?.index == question.index)
            val buttons =
                nodes().filter {
                    !it.boundsInRoot.isEmpty && it.config.getOrNull(SemanticsActions.OnClick)?.action != null
                }
            target = buttons.singleOrNull { label in it.labels() }
            if (target == null && allowBar) {
                target = buttons.singleOrNull { question.prompt in it.labels() }
            }
            target != null
        }
        return checkNotNull(target)
    }

    val first = control(allowBar = true)
    if (label in first.labels()) {
        press("intro", first)
    } else {
        press("question", first)
        press("tool", control(allowBar = false))
    }
    settle(OPENING)
}

internal fun SlicePlayer.comparePhoto(
    pack: EpisodePack,
    answer: Input.Choose,
) {
    openTool()
    val target =
        pack.interactions[answer.interaction]
            .options[answer.option]
            .targets
            .filterIsInstance<Target.Hotspot>()
            .first()
    val view = checkNotNull(state.argumentView(checkNotNull(state.interaction)))
    val image = view.images.getValue(target.asset.value)
    val region =
        image.getValue("regions").jsonArray.map { it.jsonObject }.single {
            it.getValue("id").jsonPrimitive.content == target.region
        }
    val name =
        region["altLabel"]
            ?.jsonPrimitive
            ?.content
            .orEmpty()
            .ifBlank { target.region }
    val offered = nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
    mark("comparison")
    check(offered.single { it.label == name }.action())
    settle()
    tap("confirm", Lexicons.defaults.text(LexKeys.DECISION_CONFIRM))
}

internal fun SlicePlayer.searchMessage(
    pack: EpisodePack,
    answer: Input.Choose,
) {
    openTool()
    val target =
        pack.interactions[answer.interaction]
            .options[answer.option]
            .targets
            .single() as Target.Message
    val query = if (answer.option == FIRST_CHOICE) enterText(target) else selectMedia(target)
    val lex = Lexicons.defaults
    val thread = title.cast.threads.single { it.id == target.thread }
    val use = lex.text(LexKeys.EVIDENCE_USE)
    val row = findResult(query, thread.title).boundsInRoot
    press("result", nodes().single { use in it.labels() && it.boundsInRoot.isOf(row) })
    tap("confirm", lex.text(LexKeys.DECISION_CONFIRM))
}

/** Beside its line, or right under it where the letters are large. The next line has its own button a few pixels further down. */
private fun Rect.isOf(row: Rect) = !isEmpty && (center.y in row.top..row.bottom || abs(top - row.bottom) < NEAR)

private fun SlicePlayer.findResult(
    query: String,
    conversation: String,
): SemanticsNode {
    fun matches() =
        nodes().filter {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("search.result.") ==
                true
        }
    advanceUntil("results") { matches().isNotEmpty() }
    settle()
    repeat(MAX_SCROLLS) {
        matches()
            .singleOrNull { row ->
                conversation in row.labels() && row.labels().any { query in Fold.normalize(it) }
            }?.let { return it }
        val list = nodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == "search.results" }
        check(list.config[SemanticsActions.ScrollBy].action?.invoke(NO_SHIFT, list.boundsInRoot.height / HALF) == true)
        settle(OPENING)
    }
    error("Missing search result")
}

private fun SlicePlayer.enterText(target: Target.Message): String {
    val phrase = Fold.normalize(target.fragment)
    val edit = nodes().single { it.config.contains(SemanticsActions.SetText) }
    val word = AnnotatedString(phrase.split(' ').maxBy(String::length))
    mark("search")
    check(edit.config[SemanticsActions.SetText].action?.invoke(word) == true)
    return phrase
}

private fun SlicePlayer.selectMedia(target: Target.Message): String {
    val note =
        state.view.items(OpContext.InThread(target.thread)).filterIsInstance<Item.Bubble>().single {
            (it.body as? Body.Media)?.kind == "voice"
        }
    val lex = Lexicons.defaults
    tap("search", lex.text(LexKeys.SEARCH_KIND))
    tap("kind", lex.text(LexKeys.SEARCH_MESSAGE))
    tap("time", lex.text(LexKeys.SEARCH_TIME))
    return Fold.normalize((note.body as Body.Media).caption.ifBlank { lex.text(LexKeys.CHAT_VOICE) })
}

private const val OPENING = 26
private const val NOTHING_LEFT = 0L
private const val MAX_SCROLLS = 12

private const val FIRST_CHOICE = 0
private const val HALF = 2f
private const val NEAR = 2f
