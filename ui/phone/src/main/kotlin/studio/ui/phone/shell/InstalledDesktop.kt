package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.script.model.AppDef
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.examine.LocalShutPhone
import studio.ui.phone.outside.OUTSIDE
import studio.ui.phone.outside.isStillUnknown
import studio.ui.phone.outside.letter
import studio.ui.phone.outside.unreadOf
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.SurfaceRequest

@Stable
internal class InstalledDesktop(
    apps: Map<AppDef, AppPlugin>,
    layout: State<HomeLayout>,
    val host: AppPluginHost,
    val answer: @Composable () -> HomeAnswer?,
    val page: @Composable (AppId, @Composable () -> Unit) -> Unit,
) {
    val layout by layout
    val renderers = apps.entries.associate { it.key.id to it.value }
    private var origin = Offset.Zero

    fun placed(offset: Offset) {
        origin = offset
    }

    fun anchor(app: AppId): Rect = layout.bounds(app)?.translate(-origin) ?: Rect.Zero
}

private const val SYMBOL_DP = 32
private const val LETTER_DP = 22
private val symbol = SYMBOL_DP.dp

@Composable
internal fun rememberDesktop(
    installation: PhoneInstallation,
    host: AppPluginHost,
    controller: ShellController<*>,
): InstalledDesktop {
    val owner = installation.owner
    val apps = installation.apps
    val colors = Studio.colors
    val tints = remember(colors, host.title) { host.title.iconTints(colors) }
    val icons = mutableMapOf<AppId, IconContent>()
    for ((app, plugin) in apps) {
        key(app.id) {
            val count: (SessionState) -> Int = { if (app.kind == OUTSIDE) it.unreadOf(app) else plugin.badge(it) }
            val updates = remember(owner, plugin) { owner.state.map(count).distinctUntilChanged() }
            val badge: @Composable () -> Int = {
                val initial = remember(owner, plugin) { count(owner.state.value) }
                updates.collectAsState(initial).value
            }
            icons[app.id] =
                remember(host, plugin, colors, badge) {
                    IconContent(badge, tints.getValue(app.id)) {
                        installedAppIcon(host, app, plugin.defaultIcon, colors.onAccent)
                    }
                }
        }
    }
    val find = remember(apps) { { frame: SessionState -> apps.keys.filter(frame::isStillUnknown).toSet() } }
    val unknown =
        remember(owner, find) { owner.state.map(find).distinctUntilChanged() }.collectAsState(find(owner.state.value))
    val layout =
        remember(apps, host, host.title, icons, unknown) {
            derivedStateOf { host.title.launcher(apps.keys - unknown.value, icons) }
        }
    return remember(apps, layout, host, owner, controller) {
        InstalledDesktop(
            apps,
            layout,
            host,
            answer = { homeAnswer(installation.session) { controller.state.canAnswerAtHome() } },
            page = { app, content -> installation.page(controller, app, content) },
        )
    }
}

/** An app as the phone holds it: the page knows how long the visit lasts, and what he left open in it waits for him. */
@Composable
private fun PhoneInstallation.page(
    controller: ShellController<*>,
    app: AppId,
    content: @Composable () -> Unit,
) {
    val stands = { (controller.state.current as? PhoneRoute.App)?.app == app }
    CompositionLocalProvider(LocalPageVisit provides controller.pageVisit) {
        key(app) { keptPage(owner.state.value, app, inHand, stands, content) }
    }
}

/** The picture of the title, or else the letter of an app from outside, or else the glyph of its kind. */
@Composable
internal fun installedAppIcon(
    host: AppPluginHost,
    app: AppDef?,
    fallback: ImageVector,
    tint: Color,
) {
    val asset = app?.icon
    val letter = app?.letter
    val hash = asset?.let { host.title.assets[it.value] }
    val slot = (host.services as? ImageServices)?.images
    if (asset != null && hash != null && slot != null) {
        val px = with(LocalDensity.current) { symbol.roundToPx() }
        val ref = remember(asset, hash) { AssetRef(asset.value, "image", false, hash = hash) }
        slot.Image(PhoneImage(ref), IntSize(px, px), Modifier.size(symbol), null)
    } else if (letter != null) {
        val size = with(LocalDensity.current) { LETTER_DP.dp.toSp() }
        BasicText(letter, Modifier.clearAndSetSemantics {}, Studio.type.title.copy(color = tint, fontSize = size))
    } else {
        Icon(fallback, null, Modifier.size(symbol), tint)
    }
}

private fun TitlePack.iconTints(colors: ColorTokens): Map<AppId, Color> {
    val palette = colors.tileTints()
    return manifest.apps.mapIndexed { index, app -> app.id to palette[index % palette.size] }.toMap()
}

internal fun TitlePack.launcher(
    apps: Collection<AppDef>,
    icons: Map<AppId, IconContent>,
): HomeLayout {
    val profile = manifest.phone
    val dock = profile.dock.toSet()
    val order = (profile.grid + profile.dock).withIndex().associate { it.value to it.index }
    val entries =
        apps.sortedBy { order[it.id] ?: Int.MAX_VALUE }.map {
            HomeApp(it.id, it.label, it.icon, if (dock.isEmpty()) it.dock else it.id in dock)
        }
    return HomeLayout(entries, icons)
}

/** Retain only the last route and measured icon bounds when a page is covered. A shut phone has no pages. */
@Composable
internal fun InstalledDesktop.desktop(
    route: AppRoute?,
    travel: () -> Animatable<Float, AnimationVector1D>,
    wallpaper: @Composable () -> Unit,
) {
    LocalShutPhone.current?.let { phone ->
        phone.bringPad { host.nav.showSurface(SurfaceRequest(it.tool.orEmpty(), it)) }
        return phone.glass()
    }
    var previous by remember { mutableStateOf(route) }
    LaunchedEffect(route) { if (route != null) previous = route }
    val current = route ?: previous
    val motion = Studio.motion
    val bounds = { current?.let { anchor(it.app) } ?: Rect.Zero }
    val window = WindowMotion(bounds, motion.appOpen.spec, motion.reduced, travel())
    Box(Modifier.fillMaxSize().onPlaced { placed(it.positionInRoot()) }) {
        appWindow(route != null, window, launcher = {
            CompositionLocalProvider(LocalHomeAnswer provides answer()) {
                homeScreen(layout, Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh), {
                    host.nav.open(it, AppRoute(it))
                }, wallpaper) { homeBadge(it) }
            }
        }) {
            if (current != null) {
                trackDesktopList(currentIsRoot = current.thread == null)
                searchInsets { padding, _ ->
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0).then(padding)) {
                        page(current.app) { renderers[current.app]?.Screen(current, host) }
                    }
                }
            }
        }
    }
}
