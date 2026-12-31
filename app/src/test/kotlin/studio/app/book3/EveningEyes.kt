package studio.app.book3

import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.allViews
import studio.script.model.LexKeys
import studio.script.model.words.P53Words
import kotlin.test.assertTrue

private const val TARGET = 48
private const val LOOKS = 120

/** Her name and the line below it stand in the upper third. */
private const val HEADER = 3

/** The notice that lies over the page when he opens it. */
internal const val NOTICE = "Train to Norrby"

/** What he sends when she is online twice for the first time. */
internal const val SPARE_WORDS = "Papa's in Norrby with the key in his trousers. There's a spare."

/** What he is about to say when she is online twice. */
internal const val KEY_WORDS = "The spare key is under the third pot on the jetty. The dead lemon tree."

/** He goes on as the phone lets him, until the words about the key lie in front of him. */
internal fun EveningPhone.toTheKey(answer: String) {
    press(answer)
    repeat(LOOKS) {
        if (sendHere in said()) return
        val next = nodes().filter { SemanticsActions.OnClick in it.config }.map { it.said() }
        next.firstOrNull { it == "Send" || it.startsWith("Your turn, ") }?.let(::press) ?: settle()
    }
    error("Nobody asks for the key: ${said()}")
}

/** A notice lies over the page for a while. Then he sees all of it. */
internal fun EveningPhone.untilNothingLiesOverIt(notice: String) {
    repeat(LOOKS) {
        if (said().none { notice in it }) return
        settle()
    }
    error("It does not go: ${said()}")
}

/** So much of the words is written. All of them stand there, the others pale, and nothing is cut. */
internal fun EveningPhone.written(all: String): String {
    val node =
        drawn().single { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { all in it.text } == true
        }
    val laid = mutableListOf<TextLayoutResult>()
    check(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(laid) == true)
    assertTrue(laid.single().uncut() && node.whole(), "cut at ${node.boundsInRoot} of ${node.size}")
    val words = laid.single().layoutInput.text
    return words.text.take(words.spanStyles.minOfOrNull { it.start } ?: words.length)
}

internal fun EveningPhone.buttonsAreWhole() {
    for (label in listOf(sendHere, another)) {
        val button = nodes().single { SemanticsActions.OnClick in it.config && it.said() == label }
        assertTrue(button.wholeAndLarge(), "$label at ${button.boundsInRoot} of ${button.size}")
    }
}

internal val EveningPhone.sendHere get() = words.text(P53Words.SEND_HERE, "name" to "Tove")
internal val EveningPhone.another get() = words.text(P53Words.SEND_ANOTHER, "count" to "2")

/** The lines with that word, as they were laid out, with nothing cut and all of it on the glass. */
internal fun EveningPhone.underTheName(): List<String> {
    val word = words.text(LexKeys.CHAT_ONLINE)
    val lines =
        drawn().filter { node ->
            node.boundsInRoot.top < screen.height / HEADER &&
                node.config.getOrNull(SemanticsProperties.Text)?.any { word in it.text } == true
        }
    return lines.map { line ->
        val laid = mutableListOf<TextLayoutResult>()
        check(line.config[SemanticsActions.GetTextLayoutResult].action?.invoke(laid) == true)
        val text = laid.single()
        assertTrue(
            text.uncut() && line.whole(),
            "cut: ${text.layoutInput.text} at ${line.boundsInRoot} of ${line.size}",
        )
        text.layoutInput.text.text
    }
}

/** `hasVisualOverflow` measures one line with an ellipsis against the room it might have had, so ask every line itself. */
private fun TextLayoutResult.uncut(): Boolean =
    !multiParagraph.didExceedMaxLines &&
        List(lineCount) { it }.none {
            isLineEllipsized(it) || getLineRight(it) > size.width.inc() || getLineBottom(it) > size.height.inc()
        }

/** What is drawn, also where the reader is given other words for it. */
private fun EveningPhone.drawn(): List<SemanticsNode> =
    screen.allViews
        .filterIsInstance<RootForTest>()
        .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false) }
        .toList()

private fun SemanticsNode.whole(): Boolean =
    boundsInRoot.width.toInt() >= size.width && boundsInRoot.height.toInt() >= size.height

private fun SemanticsNode.wholeAndLarge() = whole() && size.width >= TARGET && size.height >= TARGET
