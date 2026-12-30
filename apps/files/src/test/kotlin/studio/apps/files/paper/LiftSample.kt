package studio.apps.files.paper

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import studio.kernel.AssetId
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLayers
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import kotlin.test.assertTrue

/** What can be in a paper: a number that was pressed into it, and a line on its back. */
internal object LiftSample {
    const val HIDDEN = "Paid in March"
    const val NUMBER = "No 3864"
    const val LIT = 80
    private const val PART = 0.2
    private const val BEGINS = 20
    private val box = PaperBox(PART, PART, PART, PART)
    val layers: PaperLayers =
        PaperLayers(listOf(PaperLayer("line", PaperLayer.Kind.BACK, AssetId("back"), HIDDEN, box, BEGINS, LIT)))
    val relief: PaperRelief =
        PaperRelief(
            AssetId("map"),
            PaperLight.entries.associateWith { AssetId("still") },
            listOf(PaperDent("number", NUMBER, box)),
        )
}

internal fun ReaderPlay.light(strength: Int) {
    val set = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
    assertTrue(set(strength.toFloat()))
}
