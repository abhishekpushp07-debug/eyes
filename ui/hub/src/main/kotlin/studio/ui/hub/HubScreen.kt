package studio.ui.hub

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.components.nameInitial
import studio.ui.kit.icons.Icons

/** Draw a loaded image above the permanent fallback. No title pack is opened by the hub. */
public val LocalHubCover: ProvidableCompositionLocal<(@Composable (AssetId, Modifier) -> Unit)?> =
    staticCompositionLocalOf { null }

@Composable
@Suppress("LongParameterList")
public fun HubScreen(
    state: HubState,
    onTitle: (TitleId) -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
    onContinue: (TitleId) -> Unit = onTitle,
    unavailableCard: @Composable (UnavailableTitle) -> Unit = { BootProblemCard(it.problem, onRetry) },
) {
    val current = (state as? HubState.Ready)?.resume
    LaunchSurface(current, current?.entry?.cover, onContinue) { launch, origin ->
        LibraryGrid(state, onTitle, onSettings, onRetry, launch, origin, unavailableCard)
    }
}

@Composable
@Suppress("LongParameterList")
private fun LibraryGrid(
    state: HubState,
    onTitle: (TitleId) -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
    launch: () -> Unit,
    origin: Modifier,
    unavailableCard: @Composable (UnavailableTitle) -> Unit,
) {
    val reveal = rememberProgressReveal((state as? HubState.Ready)?.resume?.id)
    val d = Studio.dimens
    val colors = Studio.colors
    LazyVerticalGrid(
        columns = GridCells.Adaptive(CARD_WIDTH.dp),
        modifier = Modifier.fillMaxSize().background(colors.surface0),
        contentPadding = PaddingValues(d.space16),
        horizontalArrangement = Arrangement.spacedBy(d.space12),
        verticalArrangement = Arrangement.spacedBy(d.space16),
    ) {
        item("header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Studio", Modifier.weight(FULL), Studio.type.title)
                QuietButton("Settings", onSettings)
            }
        }
        if (state is HubState.Ready && (state.titles.isNotEmpty() || state.unavailable.isNotEmpty())) {
            state.resume?.let { current ->
                item("continue", span = { GridItemSpan(maxLineSpan) }, contentType = "continue") {
                    ResumeCard(current, launch, origin, reveal)
                }
            }
            item("shelf", span = { GridItemSpan(maxLineSpan) }, contentType = "heading") {
                Text("Your library", style = Studio.type.header)
            }
            items(state.titles, key = { "title-${it.id.value}" }, contentType = { "cover" }) { title ->
                ShelfItem(title) { onTitle(title.id) }
            }
            items(state.unavailable, key = { "unavailable-${it.id.value}" }, contentType = { "unavailable" }) { title ->
                UnavailableShelfItem(title, unavailableCard)
            }
        } else {
            item("status", span = { GridItemSpan(maxLineSpan) }, contentType = "status") {
                LibraryStatus(state, onRetry)
            }
        }
    }
}

@Composable
private fun UnavailableShelfItem(
    title: UnavailableTitle,
    card: @Composable (UnavailableTitle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        Text(title.displayName, style = Studio.type.header)
        card(title)
    }
}

@Composable
private fun LibraryStatus(
    state: HubState,
    onRetry: () -> Unit,
) {
    val d = Studio.dimens
    val colors = Studio.colors
    Column(
        Modifier.fillMaxWidth().padding(vertical = d.space32),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(d.space12),
    ) {
        when (state) {
            HubState.Loading -> {
                Text("Opening your library…", style = Studio.type.label, color = colors.onSurfaceMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(d.space12)) {
                    repeat(PLACEHOLDERS) {
                        Spacer(
                            Modifier
                                .weight(
                                    FULL,
                                ).aspectRatio(COVER_RATIO)
                                .background(colors.surface2, Studio.shapes.card),
                        )
                    }
                }
            }

            HubState.Error -> {
                Icon(Icons.Info, null, tint = colors.danger)
                Text("Your library couldn’t open.", style = Studio.type.header)
                PrimaryButton("Try again", onRetry)
            }

            is HubState.Ready -> {
                Icon(Icons.Folder, null, tint = colors.accent)
                Text("Your library is empty", style = Studio.type.header)
                Text("Installed stories will appear here.", color = colors.onSurfaceMedium)
            }
        }
    }
}

@Composable
private fun ShelfItem(
    title: HubTitle,
    onSelect: () -> Unit,
) {
    val d = Studio.dimens
    Pressable(onSelect) {
        Column(Modifier.fillMaxWidth()) {
            HubArtwork(title, title.entry.cover, Modifier.fillMaxWidth().aspectRatio(COVER_RATIO))
            Spacer(Modifier.height(d.space8))
            Text(title.entry.name, style = Studio.type.header)
            Text(title.status, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
        }
    }
}

@Composable
private fun ResumeCard(
    title: HubTitle,
    onContinue: () -> Unit,
    origin: Modifier,
    reveal: () -> Float,
) {
    val d = Studio.dimens
    val colors = Studio.colors
    Pressable(onContinue, Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(colors.surface1, Studio.shapes.card).padding(d.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(d.space16),
        ) {
            HubArtwork(title, title.entry.cover, origin.width(CONTINUE_WIDTH.dp).aspectRatio(COVER_RATIO))
            Column(Modifier.weight(FULL), verticalArrangement = Arrangement.spacedBy(d.space4)) {
                Text("Continue", style = Studio.type.label, color = colors.accent)
                Text(title.entry.name, style = Studio.type.header)
                val name =
                    title.episodes
                        .getOrNull(title.reached.dec())
                        ?.name
                        .orEmpty()
                Text("Episode ${title.reached} · $name", style = Studio.type.bodySmall, color = colors.onSurfaceMedium)
                Spacer(Modifier.height(d.space4))
                ProgressTrack(title.fraction, reveal)
            }
            Icon(Icons.Chevron, null, tint = colors.accent)
        }
    }
}

/** The grid owns the reveal. Recycling the continue card cannot start it a second time. */
@Composable
private fun rememberProgressReveal(id: TitleId?): () -> Float {
    val motion = Studio.motion
    val reveal = remember(id, motion) { Animatable(if (motion.reduced) FULL else EMPTY) }
    LaunchedEffect(reveal) {
        if (id != null && !motion.reduced) reveal.animateTo(FULL, motion.sendFly.spec)
    }
    return remember(reveal) { { reveal.value } }
}

@Composable
private fun ProgressTrack(
    fraction: Float,
    reveal: () -> Float,
) {
    val colors = Studio.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(Studio.dimens.space4)
            .clip(Studio.shapes.pill)
            .background(
                colors.surface3,
            ).semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, EMPTY..FULL) },
    ) {
        Box(
            Modifier
                .revealTrack(reveal)
                .fillMaxWidth(fraction)
                .height(Studio.dimens.space4)
                .background(colors.accent),
        )
    }
}

@Composable
internal fun HubArtwork(
    title: HubTitle,
    asset: AssetId?,
    modifier: Modifier,
) {
    val colors = Studio.colors
    val ink = colors.accent
    val dark = colors.surface0
    val initial = remember(title.entry.name) { nameInitial(title.entry.name.trim(), skipNonAlphanumeric = false) }
    Box(
        modifier.clip(Studio.shapes.card).background(colors.surface3).drawWithCache {
            val center = Offset(size.width, size.height)
            val edge = Offset(EMPTY, EMPTY)
            val radius = size.minDimension * RADIUS
            val wash = ink.copy(alpha = WASH)
            onDrawBehind {
                drawCircle(wash, radius, edge)
                drawCircle(dark, radius, center)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = Studio.type.title.copy(fontSize = INITIAL.sp, lineHeight = INITIAL_LINE.sp), color = ink)
        val render = LocalHubCover.current
        if (asset != null && render != null) render(asset, Modifier.fillMaxSize())
    }
}

private const val EMPTY = 0f
private const val FULL = 1f
private const val CARD_WIDTH = 150
private const val CONTINUE_WIDTH = 80
private const val COVER_RATIO = 0.84f
private const val PLACEHOLDERS = 2
private const val RADIUS = 0.76f
private const val WASH = 0.12f
private const val INITIAL = 48
private const val INITIAL_LINE = 56
