@file:Suppress("MagicNumber") // Pixels of the smallest phone, and how far a finger goes.

package studio.surfaces

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.components.Text

/** The room on the smallest phone, and a finger on it. */
internal class SmallRoom(
    val screen: SpokenScreen,
    val laid: List<TextLayoutResult>,
) {
    fun nodes(): List<SemanticsNode> = screen.nodes()

    /** Whatever moves by itself has come to rest. The screen is laid out in every step, as on a phone. */
    fun settled() = repeat(10) { val _ = nodes() }

    fun pull(among: List<String>) {
        val from = nodes().filter { it.label in among }.maxBy { it.sight().height }
        screen.touch(List(8) { from.sight().center - Offset(0f, it * 10f) })
        screen.advance(400)
    }

    /** Pulls at what is in sight [among] its neighbours until [label] is there, by a finger. */
    fun seek(
        label: String,
        upTo: Int,
        among: List<String>,
    ): SemanticsNode {
        repeat(upTo) {
            val found = nodes().firstOrNull { it.label == label }
            if (found != null && found.sight().height >= minOf(found.size.height.toFloat(), 48f)) return found
            pull(among)
        }
        error("'$label' never comes: ${nodes().map { it.label to it.sight() }}")
    }
}

@Suppress("LongParameterList")
internal fun smallRoom(
    state: HearingState,
    letters: Float,
    words: HearingWords = HearingWords.ENGLISH,
    sheet: RecordSheet = smallSheet,
    answers: List<String> = emptyList(),
    play: SmallRoom.() -> Unit,
) {
    val laid = mutableListOf<TextLayoutResult>()
    state.pen.stopped = true
    val asked = if (answers.isEmpty()) null else 1
    spokenScreen({
        hearingDesk(words) {
            CompositionLocalProvider(LocalTextLayoutAudit provides { laid += it }) {
                smallestPhone(letters) {
                    hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}), asked = asked) {
                        for (answer in answers) answerRow(answer)
                    }
                }
            }
        }
    }) {
        val _ = nodes()
        SmallRoom(this, laid).play()
    }
}

/** What the card of the question offers: a row as high as a thumb needs, and higher when its words are. */
@Composable
private fun answerRow(answer: String) =
    Text(
        answer,
        Modifier
            .fillMaxWidth()
            .clickable {}
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
    )

internal val smallSheet = RecordSheet(TITLE, lines.toPersistentList(), asked = 3)

/** As many answers as a writer gives at most. */
internal val sixAnswers =
    listOf("The gate book", "The ticket", "The key list", "The photo", "The receipt", "The last of them")
