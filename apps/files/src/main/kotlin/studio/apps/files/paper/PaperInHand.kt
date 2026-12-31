package studio.apps.files.paper

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.IntSize
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.drawTypedPage
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDef
import studio.script.model.story.PAPERS
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperRelief
import studio.script.model.story.PaperSheet
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.Studio
import studio.ui.phone.paper.MachineText
import studio.ui.phone.paper.TypedLine
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage

/** One sheet of a file. Most sheets have neither [relief] nor [layers], and nothing in the reader tells which. */
@Immutable
internal class PaperInHand(
    val name: String,
    val size: PaperSize = PaperSize(),
    val relief: PaperRelief? = null,
    val layers: PaperLayers? = null,
    val face: @Composable (Modifier) -> Unit,
)

/** What the episode knows about the paper of a file lies on its first page. */
internal fun EpisodePack.inHand(
    file: FileDef,
    page: Int,
    typed: TypedPage,
): PaperInHand {
    val record = PAPERS.of(this)?.get(file.id) ?: PaperSheet()
    val first = page == FIRST
    val relief = record.relief.takeIf { first }
    val layers = record.layers.takeIf { first }
    return PaperInHand(file.details.name, record.size, relief, layers) { typed.SheetFace(record.machine, it) }
}

/** A picture as a paper: it can be lifted like any page. It has a shape of its own, whatever its record says. */
@Composable
internal fun EpisodePack.LiftableImage(
    file: FileDef,
    asset: AssetRef,
    images: ImageSlot,
) = Liftable(file.id.value, { inHand(file, asset, images) }) { lift ->
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        images.Whole(asset, told(file), Modifier.weight(FILL).fillMaxWidth())
        LiftWord { lift(FIRST) }
    }
}

private fun EpisodePack.inHand(
    file: FileDef,
    asset: AssetRef,
    images: ImageSlot,
): PaperInHand {
    val record = PAPERS.of(this)?.get(file.id)
    return PaperInHand(
        told(file),
        asset.shape(),
        record?.relief,
        record?.layers,
    ) { images.Whole(asset, null, it) }
}

/** A picture for whoever hears it: its name, and what every eye reads on it. */
private fun EpisodePack.told(file: FileDef): String =
    listOfNotNull(file.details.name, PAPERS.of(this)?.get(file.id)?.words).joinToString(". ")

@Composable
private fun ImageSlot.Whole(
    asset: AssetRef,
    name: String?,
    modifier: Modifier,
) = BoxWithConstraints(modifier) {
    Image(PhoneImage(asset), IntSize(constraints.maxWidth, constraints.maxHeight), Modifier.fillMaxSize(), name)
}

/** The page as a thing. Nobody selects words on it, because hands and lamps are over it. */
@Composable
internal fun TypedPage.SheetFace(
    machine: TypeHabits?,
    modifier: Modifier,
) = drawTypedPage(Studio.colors.paper, Studio.colors.onPaper, modifier) { line, style ->
    val ink = if (style.fontFamily == FontFamily.Serif) style.copy(fontStyle = FontStyle.Italic) else style
    TypedLine(line.prefix + line.text, MachineText(machine), ink, Modifier.fillMaxWidth())
}

private fun AssetRef.shape(): PaperSize {
    val sides = aspect.split(':').mapNotNull(String::toIntOrNull).filter { it > FIRST }
    return if (sides.size == PAIR) PaperSize(sides.first(), sides.last()) else PaperSize()
}

private const val FILL = 1f
private const val FIRST = 0
private const val PAIR = 2
