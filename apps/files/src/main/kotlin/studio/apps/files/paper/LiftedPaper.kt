package studio.apps.files.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.render.fx.relief.Lamp
import studio.render.fx.relief.lampLight
import studio.render.fx.reliefRuns
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.phone.paper.BackLamp
import studio.ui.phone.paper.BackLampSlider
import studio.ui.phone.paper.HeldSheet
import studio.ui.phone.paper.LampSheet
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LampView
import studio.ui.phone.paper.LitSheet
import studio.ui.phone.paper.LocalPaperPictures
import studio.ui.phone.paper.says
import studio.ui.phone.shell.PageBackHandler

/**
 * The [reader] and the sheet that was lifted out of it. The reader stays below and is found again where it was left.
 * It gets the way to lift a page, and puts it at the foot of every page of every file.
 */
@Composable
internal fun Liftable(
    file: String,
    sheet: (page: Int) -> PaperInHand?,
    reader: @Composable (lift: (Int) -> Unit) -> Unit,
) {
    var page by rememberSaveable(file) { mutableStateOf<Int?>(null) }
    val lifted = remember(file, page, sheet) { page?.let(sheet) }
    Box(Modifier.fillMaxSize()) {
        Box(if (lifted == null) Modifier else Modifier.clearAndSetSemantics { }) { reader { page = it } }
        if (lifted != null) LiftedPaper(lifted) { page = null }
    }
}

/** The quiet word at the foot of a page. It is the same under every page: a word that is missing somewhere would be a hint. */
@Composable
internal fun LiftWord(lift: () -> Unit) = word(P59Words.LIFT, false, lift)

/** A paper in the hand, with a [lamp] above it or a light [behind] it. Taken up, it lies under a lamp that shows nothing yet. */
@Composable
internal fun LiftedPaper(
    paper: PaperInHand,
    lamp: LampState = rememberSaveable(saver = LampState.Saver) { LampState() },
    behind: Int? = null,
    putDown: () -> Unit,
) {
    var through by rememberSaveable { mutableStateOf(behind != null) }
    PageBackHandler(putDown)
    Column(
        // It waits for nothing, but without it every finger beside a button would also touch the file below.
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { }
            .background(Studio.colors.surface0)
            .padding(EDGE.dp),
        Arrangement.spacedBy(EDGE.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(EDGE.dp)) {
            word(P59Words.LAMP, !through) { through = false }
            word(P59Words.BEHIND, through) { through = true }
            Spacer(Modifier.weight(FILL))
            word(P59Words.PUT_DOWN, false, putDown)
        }
        if (through) held(paper, behind ?: BackLamp.DARK) else lit(paper, lamp)
    }
}

@Composable
private fun ColumnScope.lit(
    paper: PaperInHand,
    lamp: LampState,
) {
    val image = LocalPaperPictures.current
    val relief = paper.relief
    val lex = Studio.lexicon
    val light = lampLight(remember(lamp) { Lamp { lamp.at } }, relief?.map?.value, image)
    val sheet = remember(paper, lex) { LampSheet(paper.name, paper.size) { relief.says(it, lex) } }
    LampView(lamp, sheet, Modifier.weight(FILL).fillMaxWidth(), free = reliefRuns()) {
        LitSheet(relief, lamp, light, image) { paper.face(it) }
    }
}

@Composable
private fun ColumnScope.held(
    paper: PaperInHand,
    strength: Int,
) {
    val layers = paper.layers
    val lamp = rememberSaveable(layers, saver = BackLamp.saver(layers)) { BackLamp(layers).apply { set(strength) } }
    val image = LocalPaperPictures.current
    val lex = Studio.lexicon
    val size = paper.size
    Box(Modifier.weight(FILL).fillMaxWidth(), Alignment.Center) {
        Box(Modifier.aspectRatio(size.width.toFloat() / size.height).semantics { contentDescription = paper.name }) {
            HeldSheet(lamp, image) { paper.face(it) }
        }
        // No place can be touched on this sheet, so after the phone was turned nothing else says what shows through.
        Box(Modifier.say(lamp.risen.ifEmpty { lamp.shown }.says(lex)).liveRegion(polite = true).size(DOT.dp))
    }
    BackLampSlider(lamp, Modifier.fillMaxWidth())
}

@Composable
private fun word(
    key: String,
    on: Boolean,
    press: () -> Unit,
) {
    val colors = Studio.colors
    BasicText(
        Studio.lexicon.text(key),
        Modifier
            .semantics { selected = on }
            .clickable(role = Role.Button, onClick = press)
            .sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
            .wrapContentSize()
            .padding(horizontal = SIDE.dp),
        Studio.type.label.copy(color = if (on) colors.accent else colors.onSurfaceMedium),
    )
}

private const val FILL = 1f
private const val EDGE = 12
private const val SIDE = 8
private const val DOT = 4
private const val TOUCH = 48
