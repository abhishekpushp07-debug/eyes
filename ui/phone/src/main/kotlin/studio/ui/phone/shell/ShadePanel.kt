package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.collections.immutable.toPersistentList
import studio.ui.kit.LocalOpenSettings
import studio.ui.kit.components.Icon
import studio.ui.kit.effects.glass
import studio.ui.kit.layout.fromEdges
import studio.ui.kit.layout.toEdges
import studio.ui.kit.tokens.Dimens
import studio.ui.kit.tokens.minimumTouchTarget

internal class ShadeContent<N>(
    val date: String,
    val empty: String,
    groups: List<List<N>>,
    val background: Color,
    val style: TextStyle,
) {
    val groups = groups.map { it.toPersistentList() }.toPersistentList()
}

private const val SHADE_GLASS = 2
private const val COVERED = 1f
private const val HIDDEN = 0f

@Composable
@Suppress("LongParameterList")
internal fun <N> shadePanel(
    readContent: () -> ShadeContent<N>,
    fraction: () -> Float,
    key: (N) -> Long,
    open: (N) -> Unit,
    status: @Composable () -> Unit = {},
    banner: @Composable (N) -> Unit,
) {
    val content = readContent()
    val pull = LocalShadePull.current
    // Follow the finger with the clipping edge, keeping the date and newest rows at the top.
    // The two layers move in opposite directions without measuring the list on every frame.
    Box(
        Modifier
            .toEdges()
            .fillMaxSize()
            .then(pull?.closeHandle ?: Modifier)
            .pointerInput(pull) { detectTapGestures { if (pull?.ready == true) pull.dismiss() } }
            .graphicsLayer {
                clip = true
                translationY = (fraction().coerceIn(HIDDEN, COVERED) - COVERED) * size.height
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = (COVERED - fraction().coerceIn(HIDDEN, COVERED)) * size.height }
                .glass(SHADE_GLASS, content.background)
                .fromEdges(),
        ) {
            status()
            Column(
                Modifier.weight(DATE_WEIGHT).padding(start = Dimens.space16, end = Dimens.space16, top = Dimens.space8),
            ) {
                shadeHeader(content, pull)
                if (content.groups.isEmpty()) {
                    BasicText(content.empty, Modifier.padding(top = Dimens.space8), style = content.style)
                } else {
                    shadeRows({ content.groups }, key, open, pull, banner)
                }
            }
            Box(Modifier.fillMaxWidth().height(HANDLE_TARGET.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(HANDLE_WIDTH.dp, HANDLE_HEIGHT.dp).background(content.style.color, CircleShape))
            }
        }
    }
}

@Composable
private fun <N> shadeRows(
    readGroups: () -> List<List<N>>,
    key: (N) -> Long,
    open: (N) -> Unit,
    pull: ShadePull?,
    banner: @Composable (N) -> Unit,
) {
    val owner = LocalLifecycleOwner.current
    val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
    val groups = readGroups()
    val list = rememberLazyListState()
    LazyColumn(
        Modifier.fillMaxWidth().padding(top = Dimens.space8),
        state = list,
        userScrollEnabled = list.canScrollBackward || list.canScrollForward,
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        groups.forEach { group ->
            items(group, key = { key(it) }) { notice ->
                val action = remember(notice, open, pull, resumed) { ShadeAction(pull, resumed) { open(notice) } }
                DisposableEffect(action) { onDispose { action.retire() } }
                val row = Modifier.fillMaxWidth().semantics { onClick(action = action::invoke) }
                Column(row.clickable { action() }) { banner(notice) }
            }
        }
    }
}

@Composable
private fun shadeHeader(
    content: ShadeContent<*>,
    pull: ShadePull?,
) {
    val open = LocalOpenSettings.current
    if (open == null) {
        BasicText(content.date, style = content.style)
        return
    }
    val owner = LocalLifecycleOwner.current
    val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
    val action = remember(pull, open, resumed) { ShadeAction(pull, resumed, open) }
    DisposableEffect(action) { onDispose { action.retire() } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(content.date, Modifier.weight(DATE_WEIGHT), style = content.style)
        Box(
            Modifier
                .semantics {
                    contentDescription = SETTINGS
                    onClick(action = action::invoke)
                }.clickable(role = Role.Button) { action() }
                .minimumTouchTarget(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(gear, null)
        }
    }
}

private const val DATE_WEIGHT = 1f
private const val HANDLE_TARGET = 32
private const val HANDLE_WIDTH = 36
private const val HANDLE_HEIGHT = 4
private const val SETTINGS = "Settings"
private const val GRID = 24f
private const val OUTLINE = 1.8f
private const val GEAR =
    "M10 2H14L14.6 4.7L16 5.3L18.4 3.9L20.1 5.6L18.7 8L19.3 9.4L22 10V14" +
        "L19.3 14.6L18.7 16L20.1 18.4L18.4 20.1L16 18.7L14.6 19.3L14 22H10" +
        "L9.4 19.3L8 18.7L5.6 20.1L3.9 18.4L5.3 16L4.7 14.6L2 14V10L4.7 9.4" +
        "L5.3 8L3.9 5.6L5.6 3.9L8 5.3L9.4 4.7ZM15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12Z"

private val gear by lazy {
    ImageVector
        .Builder(SETTINGS, Dimens.space24, Dimens.space24, GRID, GRID)
        .addPath(
            pathData = addPathNodes(GEAR),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = OUTLINE,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}

/** A retained callback cannot open settings or a different notice after the shade changes. */
private class ShadeAction(
    private val pull: ShadePull?,
    private val resumed: () -> Boolean,
    open: () -> Unit,
) {
    private var current: (() -> Unit)? = open

    fun retire() {
        current = null
    }

    operator fun invoke(): Boolean {
        val action = current ?: return false
        if (!resumed() || (pull != null && !pull.ready)) return false
        pull?.dismiss()
        action()
        return true
    }
}
