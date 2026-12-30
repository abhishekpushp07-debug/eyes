package studio.apps.social.find

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import studio.apps.social.KeptMark
import studio.apps.social.Leads
import studio.apps.social.SocialWords
import studio.apps.social.feed.Knot
import studio.apps.social.feed.Marked
import studio.apps.social.feed.Person
import studio.apps.social.feed.Rail
import studio.apps.social.feed.RailRow
import studio.apps.social.feed.Said
import studio.apps.social.feed.Small
import studio.apps.social.feed.Stamp
import studio.apps.social.feed.clip
import studio.apps.social.feed.railLine
import studio.apps.social.feed.spoken
import studio.engine.find.Finds
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable

private const val FULL = 1f

internal enum class Found { POST, STORY, COMMENT }

/** [to] is whose post or story a comment stands under, empty when that is gone. Then it [leads] nowhere. */
@Immutable
@Suppress("LongParameterList")
internal data class FoundFace(
    val id: String,
    val stamp: Stamp,
    val from: Person,
    val said: Said,
    val what: Found = Found.POST,
    val to: String = "",
    val kept: Boolean = false,
    val leads: Boolean = true,
)

/** What does not change from row to row: the line of minutes, the words of the app, and what he [typed]. */
@Immutable
internal class FoundStyle(
    val rail: Rail,
    val words: SocialWords,
    val typed: String,
)

/** The words are never cut, so what he looked for is always in sight. A picture has the words that led to it. */
@Composable
internal fun FoundRow(
    found: FoundFace,
    style: FoundStyle,
    open: (FoundFace) -> Unit,
) {
    val spoken = remember(found, style) { style.words.spoken(found) }
    Box(Modifier.railLine(style.rail).padding(bottom = Studio.dimens.space16)) {
        if (found.leads) {
            Pressable({ open(found) }, Modifier.fillMaxWidth(), description = spoken) {
                FoundWords(found, style, Modifier.clearAndSetSemantics {})
            }
        } else {
            FoundWords(found, style, Modifier.clearAndSetSemantics { contentDescription = spoken })
        }
    }
}

@Composable
private fun FoundWords(
    found: FoundFace,
    style: FoundStyle,
    modifier: Modifier,
) {
    val said = found.said
    val of = remember(found, style) { style.words.what(found) }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space4)) {
        RailRow(style.rail, found.stamp.minute, Knot.BEGIN) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Written(found.from.name, style, Studio.type.header, Modifier.weight(FULL))
                if (found.leads) Leads()
            }
        }
        if (said.words.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Written(said.words, style, Studio.type.body) }
        said.picture?.let { picture ->
            RailRow(style.rail, "", Knot.NONE) {
                Written(
                    style.words.spoken(picture),
                    style,
                    Studio.type.bodySmall,
                    color = Studio.colors.onSurfaceMedium,
                )
            }
        }
        if (of.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Small(of) }
        if (found.kept) RailRow(style.rail, "", Knot.NONE) { Marked(style.words[P63Words.KEPT]) { KeptMark() } }
    }
}

@Composable
private fun Written(
    words: String,
    style: FoundStyle,
    type: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Studio.colors.onSurfaceHigh,
) {
    val ink = SpanStyle(Studio.colors.accent, fontWeight = FontWeight.SemiBold)
    BasicText(remember(words, style, ink) { marked(words, style.typed, ink) }, modifier, type.copy(color = color))
}

/** Every word he typed, wherever it stands. The writing stays as it is. */
internal fun marked(
    text: String,
    typed: String,
    ink: SpanStyle,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        val paper = Finds.paper(listOf(text))
        val places = typed.split(' ').mapNotNull(paper::find).flatMap { it.places }
        for (span in places.flatMap { it.spans }) addStyle(ink, span.start, span.end)
    }

/** What it is when it is no post, and that it moves. */
private fun SocialWords.what(found: FoundFace): String {
    val kind =
        when (found.what) {
            Found.POST -> null
            Found.STORY -> this[P63Words.STORY]
            Found.COMMENT -> comment(found.to)
        }
    return listOfNotNull(kind, found.said.clip?.let(::clip)).reduceOrNull(::joined).orEmpty()
}

private fun SocialWords.comment(to: String): String =
    if (to.isEmpty()) this[P63Words.COMMENT] else this[P63Words.COMMENT_TO, "name" to to]

/** In the order of the eye, like every line of the feed. */
internal fun SocialWords.spoken(found: FoundFace): String {
    val writer = this[P63Words.A11Y_POST, "name" to found.from.name, "time" to found.stamp.minute]
    val said = found.said
    val kept = if (found.kept) this[P63Words.KEPT] else ""
    return listOf(writer, said.words, said.picture?.let(::spoken).orEmpty(), what(found), kept)
        .filter(String::isNotEmpty)
        .reduce(::spoken)
}
