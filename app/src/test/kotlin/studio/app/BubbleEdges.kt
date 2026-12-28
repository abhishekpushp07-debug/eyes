package studio.app

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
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
    val owners = buildList { collectShownOwners(this) }
    for ((index, owner) in owners.withIndex()) {
        owner.reportEdges(index, resources.configuration.fontScale, observation, title::word) {
            System.out.appendLine(it.compactEdge())
        }
    }
}

private const val EDGE_ADDRESS = "root scale observation reply proof node placed"
private val routeFields =
    "routeEdge $EDGE_ADDRESS tap hold singleLabel route available replyShort photoShort canReply".split(' ')
private val accessFields = "accessEdge $EDGE_ADDRESS photo photoOption text".split(' ')
private val textFields =
    accessFields +
        "selection owner registered short header token visible replyBound labelBound option optionReply".split(' ')
private val edgeNumber = Regex("-?[0-9]+(?:[.][0-9]+)?")

// Keep labelled callbacks for tests. Only stdout needs the positional format in gate_metrics.py.
internal fun String.compactEdge(): String {
    val fields =
        when {
            startsWith("routeEdge=") -> routeFields
            !startsWith("accessEdge=") -> return this
            " text=1 " in this -> textFields
            endsWith(" text=0") || endsWith(" text=-1") -> accessFields
            else -> throw IllegalArgumentException("Unknown access shape")
        }
    val tokens = split(' ')
    require(tokens.size == fields.size)
    return buildString {
        append(fields.first()).append(":1")
        for ((index, field) in fields.withIndex()) {
            val token = tokens[index]
            val value = token.substringAfter('=', "")
            require(token.substringBefore('=') == field && edgeNumber.matches(value))
            append(' ').append(value)
        }
    }
}

internal fun SemanticsOwner.reportEdges(
    index: Int,
    scale: Float,
    observation: Int,
    word: (String) -> String,
    report: (String) -> Unit,
) {
    val key = "root=$index scale=$scale observation=$observation"
    val raw = getAllSemanticsNodes(false).associateBy { it.id }
    for (source in raw.values) source.reportRoute(key, word, report)
    for (node in getAllSemanticsNodes(true)) {
        val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        if (node.boundsInRoot.isEmpty) continue
        if (index != FIRST || actions.isEmpty() || !node.hasGestures()) {
            node.actionEdge(raw[node.id], key)?.let(report)
            continue
        }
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
        val reply = actions.count { it.label == word(LexKeys.LIVE_REPLY_ACTION) }
        val proof = actions.count { it.label == word(LexKeys.EVIDENCE_ATTACH) }
        report(
            "bubbleEdge=${node.id} $key " +
                "merged=${node.parentId()} raw=${raw[node.id].parentId()} " +
                "scroll=${viewport?.id ?: ABSENT} localCustom=$local reply=$reply proof=$proof ${node.firstCut()}",
        )
    }
}

private fun TitlePack.word(key: String) = lexicon[key] ?: Lexicons.defaults.text(key)

private fun SemanticsNode?.parentId() = this?.parent?.id ?: ABSENT

private fun SemanticsNode.hasGestures(): Boolean =
    SemanticsActions.OnClick in config && SemanticsActions.OnLongClick in config

// Same preorder as JourneyAudit, including nested AndroidView owners.
internal fun View.collectShownOwners(owners: MutableList<SemanticsOwner>) {
    if (!isShown) return
    if (this is RootForTest) owners.add(semanticsOwner)
    if (this is ViewGroup) {
        for (index in FIRST until childCount) getChildAt(index).collectShownOwners(owners)
    }
}

// A merged label may come from a different node than its callback. Never match by label or geometry.
private fun SemanticsNode.actionEdge(
    raw: SemanticsNode?,
    key: String,
): String? {
    val merged = config
    val tap = merged.getOrNull(SemanticsActions.OnClick)
    val hold = merged.getOrNull(SemanticsActions.OnLongClick)
    val actions = merged.getOrNull(SemanticsActions.CustomActions).orEmpty()
    if (tap == null && hold == null && actions.isEmpty()) return null
    val path = generateSequence(raw?.parent) { it.parent }.joinToString(",") { it.id.toString() }
    val sources = buildList { raw?.collectSources(this) }
    val click =
        tap?.let {
            sources.ownerOf { tap.action != null && it.getOrNull(SemanticsActions.OnClick)?.action === tap.action }
        }
    val long =
        hold?.let {
            sources.ownerOf {
                hold.action != null && it.getOrNull(SemanticsActions.OnLongClick)?.action === hold.action
            }
        }
    val custom =
        actions.joinToString(",") { action ->
            val owner =
                sources.ownerOf { source ->
                    source.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.action === action.action }
                }
            owner.toString()
        }
    return "actionEdge=$id $key merged=${parentId()} raw=${path.ifEmpty { ABSENT.toString() }} " +
        "tap=${click ?: ABSENT} hold=${long ?: ABSENT} custom=${custom.ifEmpty { ABSENT.toString() }}"
}

private fun SemanticsNode.collectSources(
    sources: MutableList<SemanticsNode>,
    descend: Boolean = config.isMergingSemanticsOfDescendants,
) {
    sources.add(this)
    if (!descend || config.isClearingSemantics) return
    for (child in children) {
        if (!child.config.isMergingSemanticsOfDescendants) child.collectSources(sources, descend = true)
    }
}

// Reused callbacks are ambiguous. Do not credit a neighbouring control.
private fun List<SemanticsNode>.ownerOf(match: (SemanticsConfiguration) -> Boolean) =
    filter { match(it.config) }.singleOrNull()?.id ?: UNKNOWN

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
private const val UNKNOWN = -2
private const val ABSENT = -1
