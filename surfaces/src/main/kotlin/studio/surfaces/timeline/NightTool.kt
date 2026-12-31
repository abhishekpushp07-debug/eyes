package studio.surfaces.timeline

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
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
    BoxWithConstraints(modifier.fillMaxSize().background(Studio.colors.surface0).feels(book)) {
        val most = maxHeight * ASKED
        Column {
            if (question != null) {
                Text(
                    question.text,
                    // However long it is, the night and his buttons keep their place, and the question scrolls.
                    Modifier
                        .fillMaxWidth()
                        .atMost(most)
                        .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)
                        .heading(),
                    Studio.type.header,
                )
            }
            val view = book.view
            if (view == null) {
                nothingYet(book)
            } else {
                if (book.nights.size > ONE) nights(book, view.night)
                night(book, view, question?.coach, deeds)
            }
        }
    }
}

@Composable
private fun nothingYet(book: NightBook) {
    Box(Modifier.fillMaxSize().padding(Studio.dimens.space32), Alignment.Center) {
        Text(
            Studio.lexicon.text(P67Words.EMPTY),
            Modifier.verticalScroll(rememberScrollState()),
            Studio.type.body.copy(textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
            Studio.colors.onSurfaceMedium,
        )
        refusal(book, Modifier.align(Alignment.BottomCenter))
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
                nightList(view, deeds = deeds, said = { refusal(book, it) })
            } else {
                key(view) { nightBoard(view, glide = glide, coach = coach, said = { refusal(book, it) }) }
            }
        }
        nightFoot(view, glide, asList, { book.asList = !asList }, deeds)
    }
}

/** Looks on and takes nothing from what lies under the finger. What was said to him goes with his next touch. */
private fun Modifier.feels(book: NightBook): Modifier =
    pointerInput(book) {
        awaitPointerEventScope {
            try {
                while (true) {
                    val fingers = awaitPointerEvent(PointerEventPass.Initial).changes
                    if (fingers.any { it.pressed && !it.previousPressed }) book.refusal = null
                    book.touched = fingers.any { it.pressed }
                }
            } finally {
                book.touched = false
            }
        }
    }

/** His answer did not go in. It lies over the foot of the night, above what he holds, and nothing moves for it. */
@Composable
private fun refusal(
    book: NightBook,
    modifier: Modifier,
) {
    val word = book.refusal ?: return
    val card =
        Modifier
            .padding(Studio.dimens.space8)
            .background(Studio.colors.surface3, Studio.shapes.card)
            .atMost(Dp.Unspecified)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12)
    Text(Studio.lexicon.text(word), modifier.fillMaxWidth().liveRegion(polite = true).then(card), Studio.type.label)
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

/** So much of the tool the question may take. */
private const val ASKED = 0.25f
