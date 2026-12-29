package studio.surfaces.paper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.paper.Papers
import studio.script.model.ir.ClaimId
import studio.script.model.ir.FileContent
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerAction
import studio.surfaces.compare.CompareKit
import studio.surfaces.compare.CompareScene
import studio.ui.kit.Studio
import studio.ui.phone.plugin.ComparisonPaper

/** A paper of the question together with the page that the files app draws for it. A scan has no page of its own. */
@Immutable
internal class DrawnPaper(
    val sheet: Papers.Sheet,
    private val page: ComparisonPaper?,
) {
    val title: String = sheet.source.file.details.name
    private val scan = (sheet.source.file.source as? FileContent.Image)?.id?.value

    @Composable
    fun Face(
        image: @Composable (String) -> ImageBitmap?,
        modifier: Modifier = Modifier,
    ) {
        Box(modifier.background(Studio.colors.paper)) {
            val picture = scan?.let { image(it) }
            if (picture != null) {
                Image(
                    picture,
                    contentDescription = null,
                    Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds,
                )
            } else {
                page?.let { it.draw(it.pages) }
            }
        }
    }
}

/** Null for everything that is not a live question about papers the player has. The card then asks the question. */
@Composable
internal fun CompareKit.paperQuestion(scene: CompareScene): Papers.Question? =
    remember(scene.state, scene.request) { Papers.question(session, scene.state, scene.request.interaction) }

@Composable
internal fun CompareKit.drawn(sheet: Papers.Sheet): DrawnPaper {
    val words = Studio.lexicon
    return remember(sheet, papers, words) { DrawnPaper(sheet, papers?.invoke(sheet.source, words)) }
}

/** Every paper tool stands on the same table: the question above, the papers, and what can be done below. */
@Composable
internal fun paperTable(
    prompt: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(EDGE.dp),
        verticalArrangement = Arrangement.spacedBy(EDGE.dp),
    ) {
        BasicText(prompt, style = Studio.type.header.copy(color = Studio.colors.onSurfaceHigh))
        content()
    }
}

/** What can be laid on the table, side by side. No paper looks better than another here. */
@Composable
internal fun paperTray(
    papers: List<DrawnPaper>,
    chosen: String?,
    choose: (String) -> Unit,
    thumb: @Composable (DrawnPaper) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        Arrangement.spacedBy(TRAY.dp),
        Alignment.CenterVertically,
    ) {
        for (paper in papers) {
            val id = paper.sheet.file.value
            val here = id == chosen
            Box(
                Modifier
                    .background(if (here) Studio.colors.surface3 else Studio.colors.surface1)
                    .semantics { selected = here }
                    .clickable(role = Role.Button) { choose(id) }
                    .padding(TRAY.dp),
            ) { thumb(paper) }
        }
    }
}

/** What the player says about the places he found. Too few of them cost nothing: the tool says so and nothing is sent. */
@Composable
internal fun verdict(
    question: Papers.Question,
    proof: List<Target.Hotspot>,
    same: String,
    apart: String,
    submit: (Target) -> Unit,
) {
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    var few by remember(proof) { mutableStateOf(false) }
    if (few) BasicText(lex.text(P59Words.FEW), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, body)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(TRAY.dp)) {
        for ((claim, word) in listOf(SAME to same, APART to apart)) {
            answerAction(lex.text(word), body) {
                few = !question.enough(proof.size)
                if (!few) submit(Target.Against(ClaimId(claim), SetOf(proof.toSet())))
            }
        }
    }
}

private const val SAME = "same"
private const val APART = "apart"
private const val TRAY = 8
private const val EDGE = 12
