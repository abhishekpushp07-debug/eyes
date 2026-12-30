package studio.surfaces.timeline

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** What he is asked. Without a question he may look at the night. */
internal class NightQuestion(
    val text: String,
    val coach: NightCoach? = null,
)

/** The whole tool: the question, the nights, the threads or their list, and what the thumb needs. */
@Composable
internal fun nightTool(
    book: NightBook,
    question: NightQuestion?,
    deeds: NightDeeds,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        if (question != null) {
            Text(
                question.text,
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)
                    .heading(),
                Studio.type.header,
            )
        }
        val view = book.view
        if (view == null) {
            Box(Modifier.fillMaxSize().padding(Studio.dimens.space32), Alignment.Center) {
                Text(
                    Studio.lexicon.text(P67Words.EMPTY),
                    style = Studio.type.body.copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
                    color = Studio.colors.onSurfaceMedium,
                )
            }
        } else {
            if (book.nights.size > ONE) nights(book, view.night)
            key(view) { night(book, view, question?.coach, deeds) }
        }
    }
}

@Composable
private fun night(
    book: NightBook,
    view: NightView,
    coach: NightCoach?,
    deeds: NightDeeds,
) {
    val asList = book.asList ?: isSpoken()
    val glide = rememberGlide(view)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(REST)) {
            if (asList) {
                nightList(view, deeds = deeds)
            } else {
                nightBoard(view, glide = glide, coach = coach)
            }
        }
        nightFoot(view, glide, asList, { book.asList = !asList }, deeds)
    }
}

/** He finds the screen by touching it and hears what lies there. */
@Composable
private fun isSpoken(): Boolean =
    LocalContext.current.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

/** One night at a time. The others wait under their dates. */
@Composable
private fun nights(
    book: NightBook,
    open: Night,
) {
    val last = book.nights.last()
    val place = rememberLazyListState(book.nights.indexOf(open))
    LazyRow(state = place, contentPadding = PaddingValues(horizontal = Studio.dimens.space8)) {
        items(book.nights) { night ->
            val here = night === open
            Pressable({ book.turnTo(night) }, Modifier.semantics { selected = here }) {
                val under = if (here) Studio.colors.accent else Color.Transparent
                Text(
                    night.date(last),
                    Modifier.padding(horizontal = Studio.dimens.space8).drawBehind {
                        val foot = size.height + UNDER.dp.toPx()
                        drawLine(under, Offset(LEFT, foot), Offset(size.width, foot), UNDER.dp.toPx())
                    },
                    Studio.type.label,
                    if (here) Studio.colors.accent else Studio.colors.onSurfaceMedium,
                )
            }
        }
    }
}

private const val ONE = 1
private const val LEFT = 0f
private const val UNDER = 2
private const val REST = 1f
