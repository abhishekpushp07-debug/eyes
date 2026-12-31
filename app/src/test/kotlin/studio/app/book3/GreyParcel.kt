package studio.app.book3

import android.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.app.select
import studio.script.model.LexKeys

/** From the library into "The Grey Parcel". A story he is in the middle of may open at once, without its title page. */
internal fun SlicePlayer.openParcel(name: String = "The Grey Parcel") {
    advanceUntil("catalog") { host.startup.value != null }
    advanceUntil("library") { nodes().any { it.action() != null } }
    select("library", name)
    orSay("the story") {
        val inside = host.state.value is RootState.InTitle && host.title.value != null
        val button =
            nodes().lastOrNull { node ->
                node.labels().any { it == "Play" || it == "Continue" } &&
                    node.action() != null
            }
        if (!inside && button != null) press("title page", button)
        inside
    }
}

/**
 * The question comes as a small sheet over the chat, or waits in a bar that unfolds. In both a button bears the word of the tool.
 * He is at the table when he meets [thing] there.
 */
internal fun SlicePlayer.openTable(thing: String) {
    val words = title.manifest.vocab.tools.keys + (title.lexicon[LexKeys.DECISION_SHOW_OPTIONS] ?: "Show options")
    orSay("the table with $thing") {
        val here = nodes()
        val there = here.any { node -> node.labels().any { thing in it } }
        val buttons = here.filter { it.action() != null }
        val button =
            buttons.lastOrNull { node -> node.labels().any { it in words } }
                ?: buttons.lastOrNull { node -> node.labels().any { it.substringBefore(' ') in words } }
        if (!there && button != null) press("the way to the table", button)
        there
    }
}

/** What the thing with this name does when a reader presses it, or the first of its further actions with this name. */
internal fun SlicePlayer.say(words: String) {
    var act: (() -> Boolean)? = null
    orSay(words) {
        val here = nodes()
        act =
            here.lastOrNull { node -> node.labels().any { words in it } && node.action() != null }?.action()
                ?: here
                    .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
                    .firstOrNull { words in it.label }
                    ?.action
        act != null
    }
    check(checkNotNull(act)()) { "$words does nothing" }
    settle()
}

/** The first letter with this name that still can be cut out: first of the one paper, then of the other. */
internal fun SlicePlayer.liftOut(letter: String) {
    var act: (() -> Boolean)? = null
    orSay("Lift out $letter") {
        act =
            nodes()
                .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
                .firstOrNull { letter in it.label }
                ?.action
        act != null
    }
    check(checkNotNull(act)()) { "$letter stays in its paper" }
    settle()
}

/** The part of the paper with this name that is much darker than the paper itself. A blank one has none, whatever is said of it. */
@Suppress("MagicNumber") // The corner of a picture, and the middle of its greens.
internal fun SlicePlayer.ink(paper: String): Float {
    val seen = draw(nodes().last { node -> node.labels().any { paper in it } }.boundsInWindow)
    val light = IntArray(seen.width * seen.height)
    seen.getPixels(light, 0, seen.width, 0, 0, seen.width, seen.height)
    val greens = light.map(Color::green).sorted()
    return greens.count { it < greens[greens.size / 2] - DARKER }.toFloat() / greens.size
}

/** What of a written page is ink at the least. */
internal const val WRITTEN = 0.01f
private const val DARKER = 60

/** Waits for it. If it never comes, the test says what stands there instead. */
private fun SlicePlayer.orSay(
    wanted: String,
    ready: () -> Boolean,
) = try {
    advanceUntil(wanted, ready)
} catch (lost: IllegalStateException) {
    val here = nodes().filter { it.action() != null }.map { it.labels() }
    val story =
        if (host.state.value is RootState.InTitle) {
            state.run { "${director.mode}, question ${interaction?.index}" }
        } else {
            "${host.state.value}"
        }
    throw IllegalStateException("$wanted. To press there is $here; $story", lost)
}
