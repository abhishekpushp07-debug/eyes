package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import studio.kernel.StoryInstant
import studio.kernel.WallClock
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.PhoneFrame
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.cards.LocalCardReveals
import studio.ui.phone.cards.cardReveals
import studio.ui.phone.lock.EndingPresentation
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.continueLabel
import studio.ui.phone.lock.sessionEnding
import studio.ui.phone.notify.LocalNoticeIcons
import studio.ui.phone.notify.NoticeTheme
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.noticeCues
import studio.ui.phone.notify.noticeWindow
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.notify.sessionRecap
import studio.ui.phone.notify.sessionShade
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.scene.SceneBackdrop
import studio.ui.phone.scene.SceneText
import studio.ui.phone.scene.sceneLayer

private const val FULL = 1f
private const val STILL = 0f
private const val BLUR = 20
private val defaultOverrides = ShellCueOverrides()

/** The app recreates the installation on a playback change, including a restart of the same episode. */
@Composable
public fun StoryPhone(
    installation: PhoneInstallation,
    image: () -> ImageBitmap?,
    emit: (String) -> Unit,
    leave: () -> Unit,
    overrides: ShellCueOverrides = defaultOverrides,
) {
    key(installation) {
        val session = installation.owner
        val title = installation.title
        val scope = rememberCoroutineScope()
        val exit by rememberUpdatedState(leave)
        val signal by rememberUpdatedState(emit)
        val surfaces = remember { InstalledSurfaces(installation, scope) }
        val mount = rememberMount(installation, surfaces, { exit() }, { signal(it) })
        surfaces.bindMessageLinks()
        val notices = remember { SessionNotices(session, title, installation.tools.clock, scope) }
        val travel = remember { Animatable(if (mount.controller.state.current is PhoneRoute.App) FULL else STILL) }
        bindNavigation(installation.session, mount.controller, mount.navigation, mount.thread) { travel.value }
        surfaces.observe()
        noticeWindow(notices, travel.isRunning || mount.controller.state.modal != null)
        noticeCues(notices, emit, overrides.notifications)
        val colors = Studio.colors
        val palette = WallpaperPalette(colors.surface3, colors.surface0, colors.scrim, BLUR.dp)
        val theme = rememberNoticeTheme(installation.book) { wallpaper(image, palette, WallpaperLayer.Locked) }
        val desktop = rememberDesktop(installation, mount.host, mount.controller)
        val backdrop: @Composable () -> Unit = { wallpaper(image, palette, WallpaperLayer.Home) }
        val slots =
            ShellSlots<AppRoute>(
                lock = {
                    sessionLock(notices, theme.lock, theme.earlier, mount.navigation::open, mount.navigation::home)
                },
                scene = { installedScene(installation) },
                overlay = { surfaces.draw(it) },
                desktop = { desktop.desktop(it?.route, { travel }, backdrop) },
            )
        installedFrame(surfaces, backdrop, { signal(it) }) {
            installedPages(surfaces, slots, notices, theme, overrides)
        }
    }
}

@Composable
private fun installedFrame(
    surfaces: InstalledSurfaces,
    backdrop: @Composable () -> Unit,
    signal: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val installation = surfaces.installation
    val emit by rememberUpdatedState(signal)
    val rewards = remember(installation) { installation.cardReveals { emit(it) } }
    LaunchedEffect(rewards) { rewards?.observe() }
    CompositionLocalProvider(
        LocalCardReveals provides rewards,
        LocalArgumentLinks provides surfaces.arguments,
        LocalNoticeIcons provides (surfaces.mount.host.services as? ImageServices)?.images,
    ) {
        storyFrame(backdrop, content)
    }
}

@Composable
internal fun storyFrame(
    backdrop: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    PhoneFrame(wallpaper = backdrop) {
        // Keep the frame painted to the edge. All pages and their overlays share the same safe area.
        Box(Modifier.fillMaxSize().safeTop().safeBottom()) { content() }
    }
}

@Composable
private fun rememberMount(
    installation: PhoneInstallation,
    surfaces: InstalledSurfaces,
    exit: () -> Unit,
    signal: (String) -> Unit,
): InstalledMount {
    val session = installation.owner
    val title = installation.title
    return remember(installation, surfaces) {
        val frame = session.state.value
        val routes = installation.routes
        val initial = routes.restore(frame.viewState, frame.director.locked, frame.director.ready?.context)
        val controller =
            ShellController(initial, { exit() }, { signal("tick") }) {
                session.intent(it.route(frame.playback))
            }
        val links =
            PluginRoutes<AppRoute, studio.ui.phone.plugin.SurfaceRequest>(
                { context -> routes.destination(context, session.state.value) },
                { _, route -> route.thread },
                surfaces::present,
            )
        controller.mount(session, title, links, installation.services()) { signal(it) }.also {
            surfaces.attach(it)
        }
    }
}

private val PhoneUiState<*>.allowsAlerts: Boolean
    get() = !locked && modal == null

@Composable
private fun installedPages(
    surfaces: InstalledSurfaces,
    slots: ShellSlots<AppRoute>,
    notices: SessionNotices,
    theme: NoticeTheme,
    overrides: ShellCueOverrides,
) {
    val installation = surfaces.installation
    val mount = surfaces.mount
    val sheet = Studio.motion.sheetUp.spec
    val pull = rememberShadePull { sheet }
    val minute = storyMinutes(installation.session, installation.start)
    val date by remember(minute) { derivedStateOf { minute.value.shadeDate() } }
    shellSignals(mount, installation.tools.clock, pull, overrides)
    installedEnding(installation, mount, theme) {
        sessionRecap(notices, theme) {
            sessionShade(notices, pull, theme.shade(date), mount.navigation::open) {
                val state = mount.controller.state
                installedQuestion(
                    installation,
                    surfaces,
                    status = {
                        installedStatus(installation, minute, pull, mount.host.services as? ImageServices)
                        if (state.overlay?.pinned == true) surfaces.promptBar()
                    },
                ) {
                    pageLayers(installation, surfaces, slots, notices, theme)
                }
            }
        }
    }
}

@Composable
private fun pageLayers(
    installation: PhoneInstallation,
    surfaces: InstalledSurfaces,
    slots: ShellSlots<AppRoute>,
    notices: SessionNotices,
    theme: NoticeTheme,
) {
    val mount = surfaces.mount
    val state = mount.controller.state
    val colors = Studio.colors
    val title = installation.title
    Column(Modifier.fillMaxSize().background(colors.surface0)) {
        val alerts: @Composable () -> Unit = {
            if (state.allowsAlerts) {
                sessionAlerts(notices, theme.alert, theme.motion, theme.pill, mount.navigation::open)
            }
        }
        // A scene can stop on a question in another chat. Keep its final beat readable until the tap.
        if (state.scene != null) alerts()
        Box(Modifier.weight(FULL)) {
            shellLayers(mount.controller::state, slots, surfaces::back)
            if (state.scene == null) {
                if (state.allowsAlerts) installation.tools.dock(this, mount.host)
                alerts()
            }
        }
        if (!state.locked && state.scene == null) {
            homePill(title.lexicon["phone.home"] ?: "Home", colors.onSurfaceHigh, mount.host.nav::home)
        }
    }
}

@Composable
private fun installedEnding(
    installation: PhoneInstallation,
    mount: InstalledMount,
    theme: NoticeTheme,
    content: @Composable () -> Unit,
) {
    val session = installation.owner
    val title = installation.title
    val reduced = Studio.motion.reduced
    val ending =
        remember(theme, title, reduced) {
            val next = title.continueLabel(session.state.value.episode)
            EndingPresentation(theme.ending, title.manifest.name, next, SleepWake(reduced))
        }
    sessionEnding(installation.session, ending, { stage ->
        if (stage == EndingStage.SLEEP) mount.host.cue("ui.lock")
        if (stage == EndingStage.HELD) mount.host.cue("soft")
    }, mount.controller::leave, content)
}

@Composable
private fun installedStatus(
    installation: PhoneInstallation,
    now: State<StoryInstant?>,
    pull: ShadePull,
    images: ImageServices?,
) {
    val phone = installation.title.manifest.phone
    val profile = remember { StatusProfile(phone.carrier, phone.battery, installation.start) }
    val style = Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh)
    statusBar(now, profile, style, pull.handle) {
        titleIndicators(installation) { images }
    }
}

@Composable
private fun installedScene(installation: PhoneInstallation) {
    val title = installation.title
    val ink = Studio.colors.onSurfaceHigh
    val style =
        SceneText(
            Studio.type.header.copy(color = ink),
            Studio.type.body.copy(color = ink),
            title.lexicon[LexKeys.SCENE_ADVANCE] ?: Lexicons.defaults.text(LexKeys.SCENE_ADVANCE),
        )
    installation.session.sceneLayer(
        { title.places[it.value] ?: it.value },
        style,
        SceneBackdrop {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0))
        },
    ) { Icon(Icons.Pin, null) }
}

@Composable
private fun shellSignals(
    mount: InstalledMount,
    clock: WallClock,
    pull: ShadePull,
    overrides: ShellCueOverrides,
) {
    LaunchedEffect(mount, pull, overrides) {
        val cues = ShellCues(overrides.entries, mount.host::cue)
        var last = mount.controller.state
        var shade = false
        snapshotFlow { mount.controller.state to pull.shown }.collect { (next, visible) ->
            val now = clock.monotonicMs()
            if (visible && !shade) cues.play(ShellEvent.Shade, now)
            cues.transition(last, next, now)
            last = next
            shade = visible
        }
    }
}
