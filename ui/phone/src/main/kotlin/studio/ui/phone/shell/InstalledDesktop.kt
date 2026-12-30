package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.AppDef
import studio.script.model.PhoneProfile
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.examine.LocalShutPhone
import studio.ui.phone.examine.profileInHand
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.SurfaceRequest

@Stable
internal class InstalledDesktop(
    val layout: HomeLayout,
    val renderers: Map<AppId, AppPlugin>,
    val host: AppPluginHost,
    val pageVisit: State<Any?>,
    val answer: @Composable () -> HomeAnswer?,
) {
    private var origin = Offset.Zero

    fun placed(offset: Offset) {
        origin = offset
    }

    fun anchor(app: AppId): Rect = layout.icon(app)?.bounds?.translate(-origin) ?: Rect.Zero
}

private const val SYMBOL_DP = 32
private val symbol = SYMBOL_DP.dp

@Composable
internal fun rememberDesktop(
    installation: PhoneInstallation,
    host: AppPluginHost,
    controller: ShellController<*>,
): InstalledDesktop {
    val owner = installation.owner
    val apps = installation.apps
    val phone = installation.profileInHand()
    val colors = Studio.colors
    val tints = remember(colors, host.title) { host.title.iconTints(colors) }
    val icons = mutableMapOf<AppId, IconContent>()
    for ((app, plugin) in apps) {
        key(app.id) {
            val updates = remember(owner, plugin) { owner.state.map(plugin::badge).distinctUntilChanged() }
            val badge: @Composable () -> Int = {
                val initial = remember(owner, plugin) { plugin.badge(owner.state.value) }
                updates.collectAsState(initial).value
            }
            icons[app.id] =
                remember(host, plugin, colors, badge) {
                    IconContent(badge, tints.getValue(app.id)) { asset ->
                        installedAppIcon(host, asset, plugin.defaultIcon, colors.onAccent)
                    }
                }
        }
    }
    return remember(apps, host, phone, icons, owner, controller) {
        val renderers = apps.entries.associate { it.key.id to it.value }
        InstalledDesktop(phone.launcher(apps.keys, icons), renderers, host, controller.pageVisit) {
            homeAnswer(installation.session) { controller.state.canAnswerAtHome() }
        }
    }
}

@Composable
internal fun installedAppIcon(
    host: AppPluginHost,
    asset: AssetId?,
    fallback: ImageVector,
    tint: Color,
) {
    val hash = asset?.let { host.title.assets[it.value] }
    val slot = (host.services as? ImageServices)?.images
    if (asset != null && hash != null && slot != null) {
        val px = with(LocalDensity.current) { symbol.roundToPx() }
        val ref = remember(asset, hash) { AssetRef(asset.value, "image", false, hash = hash) }
        slot.Image(PhoneImage(ref), IntSize(px, px), Modifier.size(symbol), null)
    } else {
        Icon(fallback, null, Modifier.size(symbol), tint)
    }
}

private fun TitlePack.iconTints(colors: ColorTokens): Map<AppId, Color> {
    val palette = colors.tileTints()
    return manifest.apps.mapIndexed { index, app -> app.id to palette[index % palette.size] }.toMap()
}

internal fun PhoneProfile.launcher(
    apps: Collection<AppDef>,
    icons: Map<AppId, IconContent>,
): HomeLayout {
    val docked = dock.toSet()
    val order = (grid + dock).withIndex().associate { it.value to it.index }
    val entries =
        apps.sortedBy { order[it.id] ?: Int.MAX_VALUE }.map {
            HomeApp(it.id, it.label, it.icon, if (docked.isEmpty()) it.dock else it.id in docked)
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
                        CompositionLocalProvider(LocalPageVisit provides pageVisit) {
                            key(current.app) { renderers[current.app]?.Screen(current, host) }
                        }
                    }
                }
            }
        }
    }
}
