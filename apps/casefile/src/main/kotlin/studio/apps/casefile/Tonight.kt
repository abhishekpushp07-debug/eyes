package studio.apps.casefile

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.TitlePictures

/** What a finger can do on the first page. */
@Stable
internal class PageHands(
    val fold: (StoryDate) -> Unit = {},
    val choose: (ContactId) -> Unit = {},
    val search: () -> Unit = {},
    val open: (CaseFile.Moment) -> Unit = {},
)

/**
 * What is still open stands on top, then tonight, then the days before. The faces lie at the edge like the tabs of a
 * folder, low enough for a thumb.
 */
@Composable
internal fun TonightPage(
    page: Tonight,
    hands: PageHands,
    pictures: TitlePictures,
    list: LazyListState = rememberLazyListState(),
) {
    val gap = Studio.dimens.space12
    Row(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        LazyColumn(
            Modifier.weight(FILL).fillMaxHeight(),
            list,
            PaddingValues(start = Studio.dimens.space16, end = gap, bottom = Studio.dimens.space24),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
        ) {
            item(HEAD, HEAD) { Head(page.open, hands.search) }
            items(page.sheets, Sheet::key, { Sheet::class }) { DaySheet(it, hands, pictures) }
        }
        if (page.people.size > SINGLE) Faces(page, hands, pictures)
    }
}

@Composable
private fun Head(
    open: PersistentList<CaseFile.Question>,
    search: () -> Unit,
) {
    val lex = Studio.lexicon
    Column(
        Modifier.padding(top = Studio.dimens.space16),
        Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lex.text(P72Words.TITLE), Modifier.weight(FILL).semantics { heading() }, style = Studio.type.title)
            Pressable(search, description = lex.text(LexKeys.SEARCH_LABEL)) { Icon(Icons.Search, null) }
        }
        if (open.isEmpty()) return@Column
        val soft = Studio.colors.onSurfaceMedium
        Text(lex.text(P72Words.OWED), Modifier.semantics { heading() }, style = Studio.type.bodySmall, color = soft)
        open.forEach { Owed(it.words) }
        Spacer(Modifier.height(Studio.dimens.space4))
    }
}

/** A line that the story still owes him, in the words that he has read. It carries no mark and no number. */
@Composable
private fun Owed(words: String) {
    val color = Studio.colors.accent
    val line =
        Modifier.drawBehind {
            val width = MARK.dp.toPx()
            drawRoundRect(color, size = Size(width, size.height), cornerRadius = CornerRadius(width))
        }
    Text(words, line.padding(start = Studio.dimens.space12), style = Studio.type.header)
}

@Composable
private fun DaySheet(
    sheet: Sheet,
    hands: PageHands,
    pictures: TitlePictures,
) {
    val lex = Studio.lexicon
    val grows = if (Studio.reduceMotion) Modifier else Modifier.animateContentSize(MotionTokens.timed(UNFOLD_MS))
    val label = lex.text(if (sheet.unfolded) P72Words.FOLD else P72Words.OPEN)
    // On some days they only talked. Such a sheet holds nothing, so it has no fold and asks for no touch.
    val empty = sheet.day.moments.isEmpty()
    val fold = Modifier.clickable(onClickLabel = label, role = Role.Button) { hands.fold(sheet.day.date) }
    Column(Modifier.fillMaxWidth().paper().then(grows)) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (empty) Modifier else fold)
                .crease(empty || sheet.unfolded)
                .heightIn(min = Studio.dimens.minTouchTarget)
                .padding(Studio.dimens.space12),
            Arrangement.spacedBy(Studio.dimens.space4),
        ) {
            val day = sheet.day.number?.let { lex.text(P72Words.DAY, "number" to it.toString()) }
            val names = listOfNotNull(lex.text(P72Words.TODAY).takeIf { sheet.today }, day, sheet.day.date.format())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    names.joinToString(lex.text(LexKeys.MEDIA_SEPARATOR)),
                    Modifier.weight(FILL),
                    style = Studio.type.bodySmall,
                    color = ink(SOFT),
                )
                sheet.night?.let { Night(it, pictures) }
            }
            sheet.line?.takeUnless { sheet.unfolded }?.let { MomentLine(it, FOLDED_LINES) }
        }
        if (!sheet.unfolded) return@Column
        Column(Modifier.padding(bottom = Studio.dimens.space8)) {
            sheet.day.moments.forEach { Moment(it, hands) }
        }
    }
}

/** Whom he suspected when this day ended. The small face says only what he believed. */
@Composable
private fun Night(
    named: CaseFile.Suspicion,
    pictures: TitlePictures,
) {
    val said = Studio.lexicon.text(P72Words.SUSPECTED, "name" to named.name)
    Box(Modifier.padding(start = Studio.dimens.space8).semantics { contentDescription = said }) {
        pictures.Face(pictures.named(named.name), NIGHT.dp, Modifier.clearAndSetSemantics {})
    }
}

/** A line with a page behind it opens at a touch. What he only said is read here. */
@Composable
private fun Moment(
    moment: CaseFile.Moment,
    hands: PageHands,
) {
    val leads = moment.kind == MomentKind.FOUND || moment.kind == MomentKind.PROVED
    val tap = if (leads) Modifier.clickable(role = Role.Button) { hands.open(moment) } else Modifier
    val line = tap.fillMaxWidth().heightIn(min = Studio.dimens.minTouchTarget)
    Box(line.padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8), Alignment.CenterStart) {
        MomentLine(moment, Int.MAX_VALUE)
    }
}

@Composable
private fun MomentLine(
    moment: CaseFile.Moment,
    lines: Int,
) {
    val said = Studio.lexicon.text(moment.kind.word)
    Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        Icon(moment.kind.mark, said, Modifier.size(MARK_SIZE.dp), ink(SOFT))
        Text(moment.words, Modifier.weight(FILL), style = Studio.type.body, color = ink(FILL), maxLines = lines)
    }
}

@Composable
@ReadOnlyComposable
internal fun ink(alpha: Float): Color = Studio.colors.onPaper.copy(alpha = alpha)

@Composable
internal fun Modifier.paper(): Modifier = clip(Studio.shapes.card).background(Studio.colors.paper)

/** Where the sheet was folded the paper keeps a crease. Folded, the light falls off towards it. */
@Composable
private fun Modifier.crease(unfolded: Boolean): Modifier {
    val shade = ink(if (unfolded) FLAT else CREASE)
    return drawWithCache {
        val depth = FOLD.dp.toPx()
        val top = size.height - depth
        val light = Brush.verticalGradient(listOf(Color.Transparent, shade), top, size.height)
        onDrawBehind { drawRect(light, Offset(NONE, top), Size(size.width, depth)) }
    }
}

@Composable
private fun Faces(
    page: Tonight,
    hands: PageHands,
    pictures: TitlePictures,
) {
    val lex = Studio.lexicon
    Column(
        Modifier
            .fillMaxHeight()
            .background(Studio.colors.surface1)
            .verticalScroll(rememberScrollState(Int.MAX_VALUE))
            .selectableGroup(),
        Arrangement.Bottom,
    ) {
        page.people.forEach { person ->
            key(person.contact) {
                val chosen = person.contact == page.face
                val label = lex.text(if (chosen) P72Words.EVERYONE else P72Words.WITH, "name" to person.name)
                Pressable(
                    { hands.choose(person.contact) },
                    Modifier.semantics { selected = chosen },
                    description = label,
                ) {
                    val dim = if (page.face == null || chosen) FILL else SOFT
                    pictures.Face(pictures.named(person.name), FACE.dp, Modifier.alpha(dim).ring(chosen))
                }
            }
        }
    }
}

@Composable
private fun Modifier.ring(chosen: Boolean): Modifier =
    if (chosen) border(Studio.dimens.space2, Studio.colors.accent, CircleShape) else this

internal const val HEAD = "head"
private const val FILL = 1f
private const val SOFT = 0.7f
private const val SINGLE = 1
private const val MARK = 3
private const val MARK_SIZE = 20
private const val UNFOLD_MS = 220
private const val FOLDED_LINES = 2
private const val CREASE = 0.12f
private const val FLAT = 0.05f
private const val FOLD = 14
private const val NONE = 0f
private const val FACE = 40
private const val NIGHT = 24
