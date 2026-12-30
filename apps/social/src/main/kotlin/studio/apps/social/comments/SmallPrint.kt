package studio.apps.social.comments

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.apps.social.AnswerWord
import studio.apps.social.KeptMark
import studio.apps.social.Offered
import studio.apps.social.SocialWords
import studio.apps.social.Turned
import studio.apps.social.feed.Change
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Knot
import studio.apps.social.feed.Marked
import studio.apps.social.feed.RailRow
import studio.apps.social.feed.Signed
import studio.apps.social.feed.Small
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.counts
import studio.apps.social.feed.edited
import studio.apps.social.feed.gone
import studio.apps.social.feed.railLine
import studio.apps.social.named
import studio.apps.social.rememberOffered
import studio.apps.social.unfolds
import studio.script.model.LexKeys
import studio.script.model.ir.CommentTarget
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val SINGLE = 1
private const val FULL = 1f

/**
 * Whoever wrote it and when stays for good. What it said is only here while it stands, or while the player has it.
 * [take] is null when he can neither keep it nor give it back at this minute.
 */
@Immutable
internal data class CommentFace(
    val id: String,
    val by: Signed,
    private val said: String,
    val print: SmallPrint = SmallPrint(),
    val take: Take? = null,
) {
    val words: String get() = if (print.gone == null || print.kept) said else ""

    /** Nothing more to show and nothing to do: then it does not answer a touch. */
    val more: Boolean get() = take != null || !print.edited?.before.isNullOrEmpty()
}

/** What the app knows of a post, each change at its own minute. */
@Composable
internal fun SmallPrintRows(
    print: SmallPrint,
    style: FeedStyle,
) {
    val words = style.words
    val counts = remember(print, words) { words.counts(print) }
    if (counts.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Small(counts) }
    print.edited?.let { EditedRows(it, style) }
    print.gone?.let { RailRow(style.rail, it.minute, Knot.CHANGE) { Small(words.gone(it)) } }
    if (print.kept) KeptRow(style)
}

@Composable
private fun KeptRow(style: FeedStyle) {
    RailRow(style.rail, "", Knot.NONE) { Marked(style.words[P63Words.KEPT]) { KeptMark() } }
}

/** The words before the change open under it. The feed does not have them any more, only the player does. */
@Composable
private fun EditedRows(
    change: Change,
    style: FeedStyle,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (change.before.isEmpty()) {
        RailRow(style.rail, change.minute, Knot.CHANGE) { Small(style.words.edited(change)) }
        return
    }
    val turn = { open = !open }
    val spoken = remember(change, style) { style.words.editedWithWords(change) }
    Pressable(turn, Modifier.fillMaxWidth().unfolds(open, turn), description = spoken) {
        RailRow(style.rail, change.minute, Knot.CHANGE, Modifier.clearAndSetSemantics {}) {
            Edited(change, style.words, open)
        }
    }
    if (open) Before(change, style)
}

@Composable
private fun Edited(
    change: Change,
    words: SocialWords,
    open: Boolean,
) {
    val size = Studio.dimens
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Small(words.edited(change))
        if (change.before.isEmpty()) return@Row
        Row(horizontalArrangement = Arrangement.spacedBy(size.space4), verticalAlignment = Alignment.CenterVertically) {
            Text(words.before(change), style = Studio.type.label, color = Studio.colors.accent)
            Turned(open)
        }
    }
}

@Composable
private fun Before(
    change: Change,
    style: FeedStyle,
) {
    RailRow(style.rail, "", Knot.NONE) { Text(change.before, color = Studio.colors.onSurfaceMedium) }
    KeptRow(style)
}

/**
 * One stop for a finger and for a screen reader. A touch opens what more there is, and the word to keep it stands there.
 * Whoever knows that already keeps it with a long press.
 */
@Composable
internal fun CommentRow(
    comment: CommentFace,
    style: FeedStyle,
    keep: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    val words = style.words
    val use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
    var open by rememberSaveable { mutableStateOf(false) }
    val spoken = remember(comment, words) { words.spoken(comment) }
    val take = {
        open = false
        keep(comment.id)
    }
    val turn = { open = !open }
    val keeping = comment.take?.let(words::keeping)
    val offered = rememberOffered(CommentTarget(comment.id), comment.words)
    val more = comment.more || offered != null
    val hand = offered?.let { way -> { way.ask().also { open = true } } }
    val answers =
        if (more) {
            Modifier
                .answers(
                    open,
                    turn,
                    keeping,
                    take,
                ).named(keeping to take, use to hand)
        } else {
            Modifier
        }
    Column(modifier.railLine(style.rail).padding(bottom = size.space8)) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = size.minTouchTarget)
                .say(spoken)
                .then(answers),
            Arrangement.spacedBy(size.space4, Alignment.CenterVertically),
        ) { CommentLines(comment, style, open, more) }
        if (open && more) Opened(comment, style, keeping, take, offered)
    }
}

/** What more there is: what it said before, the word to keep it, and the word to hand it in. */
@Composable
private fun Opened(
    comment: CommentFace,
    style: FeedStyle,
    keeping: String?,
    take: () -> Unit,
    offered: Offered?,
) {
    comment.print.edited
        ?.takeIf { it.before.isNotEmpty() }
        ?.let { Before(it, style) }
    if (keeping != null) RailRow(style.rail, "", Knot.NONE) { WordButton(keeping, take) }
    AnswerWord(offered) { word -> RailRow(style.rail, "", Knot.NONE) { word() } }
}

@Composable
private fun CommentLines(
    comment: CommentFace,
    style: FeedStyle,
    open: Boolean,
    more: Boolean,
) {
    val print = comment.print
    Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(Studio.dimens.space4)) {
        RailRow(style.rail, comment.by.minute, Knot.BEGIN) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(comment.by.from.name, Modifier.weight(FULL), Studio.type.label, maxLines = SINGLE)
                if (more && print.edited?.before.isNullOrEmpty()) Turned(open)
            }
        }
        val day = comment.by.day
        if (day.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Small(day) }
        if (comment.words.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Text(comment.words) }
        print.edited?.let {
            RailRow(style.rail, it.minute, Knot.CHANGE) { Edited(it, style.words, open) }
        }
        print.gone?.let {
            RailRow(style.rail, it.minute, Knot.CHANGE) { Small(style.words.gone(it)) }
        }
        if (print.kept) KeptRow(style)
    }
}

/** Without [keeping] there is no long press. */
private fun Modifier.answers(
    open: Boolean,
    turn: () -> Unit,
    keeping: String?,
    keep: () -> Unit,
): Modifier =
    unfolds(open, turn)
        .combinedClickable(
            role = Role.Button,
            onLongClickLabel = keeping,
            onLongClick = keep.takeIf { keeping != null },
            onClick = turn,
        )

/** The one verb of this app. It is a word, and stands on the edge of the words above it. */
@Composable
internal fun WordButton(
    label: String,
    onClick: () -> Unit,
) {
    Pressable(onClick) {
        Box(Modifier.fillMaxWidth(), Alignment.CenterStart) {
            Text(label, style = Studio.type.label, color = Studio.colors.accent)
        }
    }
}
