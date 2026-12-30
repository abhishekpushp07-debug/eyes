package studio.apps.casefile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.script.model.ir.AssetRef
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.TitlePictures

/** One paper: its number, its words, who gave it to him and when, and what it has proved so far. */
@Composable
internal fun ExhibitPage(
    file: CaseFile,
    exhibit: CaseFile.Exhibit,
    hands: LeafHands,
    origin: AppRoute?,
    picture: @Composable () -> Unit = {},
) {
    val lex = Studio.lexicon
    val edge = Studio.dimens.space16
    val foot =
        @Composable {
            if (origin != null) {
                val tap = { hands.follow(origin) }
                PrimaryButton(lex.text(P72Words.ORIGIN), tap, Modifier.fillMaxWidth().padding(edge))
            }
        }
    Page(hands.back, foot) {
        Column(Modifier.fillMaxWidth().paper().padding(edge), Arrangement.spacedBy(Studio.dimens.space8)) {
            Text(numbered(exhibit.number), style = Studio.type.bodySmall, color = ink(SOFT))
            Text(exhibit.title, Modifier.semantics { heading() }, style = Studio.type.title, color = ink(FULL))
            picture()
            if (exhibit.words.isNotBlank()) Text(exhibit.words, style = Studio.type.body, color = ink(FULL))
            Text(file.whence(exhibit.from, exhibit.at), style = Studio.type.bodySmall, color = ink(SOFT))
        }
        file.proved.filter { exhibit.number in it.exhibits }.forEach { fact ->
            PaperLine(MomentKind.PROVED, lex.text(P72Words.PROVED), fact.answer.said) { hands.turn(fact.leaf) }
        }
    }
}

/** The photograph that he was sent, as long as this evening still knows it. */
@Composable
internal fun Photograph(
    image: AssetRef?,
    pictures: TitlePictures,
) {
    if (image != null) pictures.Picture(image, DpSize(WIDE.dp, HIGH.dp))
}

private const val FULL = 1f
private const val SOFT = 0.7f
private const val WIDE = 240
private const val HIGH = 180
