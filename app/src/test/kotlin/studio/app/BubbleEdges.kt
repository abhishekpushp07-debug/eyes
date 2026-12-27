package studio.app

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.pack.TitlePack

// Join to the existing failure by scale, observation, root and node. Read the measured tree without driving it.
internal fun View.reportBubbleEdges(
    observation: Int,
    title: TitlePack,
) {
    val owner = firstShownOwner()?.semanticsOwner ?: return
    val raw = owner.getAllSemanticsNodes(false).associateBy { it.id }
    for (node in owner.getAllSemanticsNodes(true)) {
        val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        if (actions.isEmpty() || !node.hasGestures()) continue
        val viewport =
            generateSequence(node.parent) { it.parent }.firstOrNull {
                SemanticsProperties.VerticalScrollAxisRange in it.config
            }
        val local =
            raw[node.id]
                ?.config
                ?.getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
                .size
        val reply = actions.count { it.label == title.word(LexKeys.LIVE_REPLY_ACTION) }
        val proof = actions.count { it.label == title.word(LexKeys.EVIDENCE_ATTACH) }
        System.out.appendLine(
            "bubbleEdge=${node.id} root=0 scale=${resources.configuration.fontScale} observation=$observation " +
                "merged=${node.parentId()} raw=${raw[node.id].parentId()} " +
                "scroll=${viewport?.id ?: ABSENT} localCustom=$local reply=$reply proof=$proof ${node.firstCut()}",
        )
    }
}

private fun TitlePack.word(key: String) = lexicon[key] ?: Lexicons.defaults.text(key)

private fun SemanticsNode?.parentId() = this?.parent?.id ?: ABSENT

private fun SemanticsNode.hasGestures(): Boolean =
    !boundsInRoot.isEmpty && SemanticsActions.OnClick in config && SemanticsActions.OnLongClick in config

private fun View.firstShownOwner(): RootForTest? =
    when {
        !isShown -> null
        this is RootForTest -> this
        this is ViewGroup -> (FIRST until childCount).firstNotNullOfOrNull { getChildAt(it).firstShownOwner() }
        else -> null
    }

// Clipping applies while mapping a coordinate into its parent, including intermediate modifier layers.
private fun SemanticsNode.firstCut(): String {
    val source = layoutInfo.coordinates
    val root = source.findRootCoordinates()
    val layout = root.localBoundingBoxOf(source, clipBounds = false)
    val row = "rowPx=${layout.top},${layout.bottom}"
    val layers = generateSequence(source) { it.parentCoordinates }
    for ((depth, layer) in layers.withIndex()) {
        val parent = layer.parentCoordinates ?: break
        if (parent.localBoundingBoxOf(source) != parent.localBoundingBoxOf(source, clipBounds = false)) {
            val clip = root.localBoundingBoxOf(layer, clipBounds = false)
            return "$row depth=$depth cutPx=${clip.top},${clip.bottom}"
        }
    }
    return "$row depth=$ABSENT cutPx=$ABSENT,$ABSENT"
}

private const val FIRST = 0
private const val ABSENT = -1
