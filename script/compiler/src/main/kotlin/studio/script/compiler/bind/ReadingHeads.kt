package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Control
import studio.script.model.ir.ControlTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.Nothing
import studio.script.model.ir.Phrase
import studio.script.model.ir.PostTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

private val ENOUGH = Regex("""(\d{1,3}) of (.+)""")
private val WORD = Regex("[A-Za-z0-9]+(?:[-_.][A-Za-z0-9]+)*")
private const val ONE = 1
private const val PAIR = 2

/** An id somebody else declares, in letters, digits and single dashes. */
internal fun String.word(): String? = takeIf(WORD::matches)

/** Answers a reader gives: words he marks, several things at once, a person, a line about a file, or nothing. */
internal object ReadingHeads {
    /** The words must stand in the message. What a paper says is known only when every page is read. */
    fun phrase(call: TargetCall): Target? {
        if (call.parts.size != PAIR) return null
        val quoted = call.parts.last()
        val words = quoted.removeSurrounding("\"")
        if (words == quoted || words.isBlank()) return null
        val of = call.nested(call.parts.first()) ?: return null
        val told = of !is Target.Message || PhoneTargets.words(call, call.parts.first()).any { it.holds(words) }
        return if (told) Phrase(of, words) else null
    }

    fun set(call: TargetCall): Target? {
        val first = ENOUGH.matchEntire(call.parts.first())?.destructured
        val rest = call.parts.drop(ONE)
        val items = call.nested(first?.let { (_, thing) -> listOf(thing) + rest } ?: call.parts)?.toSet() ?: return null
        val enough = first?.let { (count) -> count.toInt() } ?: items.size
        return if (items.size == call.parts.size && enough in ONE..items.size) SetOf(items, enough) else null
    }

    fun nothing(call: TargetCall): Target? = Nothing.takeIf { call.arg.isEmpty() }

    fun details(call: TargetCall): Target? = call.nested(call.arg)?.let(::Details)

    fun detail(call: TargetCall): Target? {
        val (asset, field) = call.parts.takeIf { it.size == PAIR } ?: return null
        val id = AssetId.of(asset).getOrNull() ?: return null
        return field.word()?.let { DetailTarget(id, it) }
    }

    fun control(call: TargetCall): Target? {
        val control = Control.entries.find { it.name.kebab() == call.parts.first() } ?: return null
        return when (call.parts.size) {
            ONE -> ControlTarget(control)
            PAIR -> call.nested(call.parts.last())?.let { ControlTarget(control, it) }
            else -> null
        }
    }

    /** This very paper. The terms for several papers belong to the crew that prints them. */
    fun clauses(call: TargetCall): Target? {
        val ids = call.parts.map { it.removePrefix(ClauseTarget.STRUCK) }
        val once = ids.toSet().size == ids.size
        return if (once && ids.all { it.word() != null }) ClauseTarget(call.parts) else null
    }

    fun contact(call: TargetCall): Target? =
        (
            ContactId.of(
                call.arg,
            ) as? Outcome.Ok
        )?.value?.takeIf { it in call.scope.anchors.tree.contacts }?.let(::ContactTarget)

    fun post(call: TargetCall): Target? = call.arg.word()?.let(::PostTarget)

    fun comment(call: TargetCall): Target? = call.arg.word()?.let(::CommentTarget)

    private fun String.kebab(): String = replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), "-").lowercase()

    /** Whole words with every sign they carry, as the player marks them: पिता is not पति and ₹500 is not $500. */
    private fun String.holds(words: String): Boolean {
        val sought = Regex.escape(Fold.asItStands(words))
        return Regex("(?<!$LETTER)$sought(?!$LETTER)").containsMatchIn(Fold.asItStands(this))
    }

    private const val LETTER = """[\p{L}\p{M}\p{N}]"""
}
