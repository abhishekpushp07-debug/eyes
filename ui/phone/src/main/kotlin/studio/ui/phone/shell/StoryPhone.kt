package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.TitleSession
import studio.kernel.StoryInstant
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.PhoneFrame
import studio.ui.phone.lock.EndingPresentation
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.continueLabel
import studio.ui.phone.lock.sessionEnding
import studio.ui.phone.notify.NoticeTheme
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.noticeCues
import studio.ui.phone.notify.noticeWindow
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.notify.sessionRecap
import studio.ui.phone.notify.sessionShade
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.scene.SceneBackdrop
import studio.ui.phone.scene.SceneText
import studio.ui.phone.scene.sceneLayer

private const val FULL = 1f
private const val STILL = 0f
private const val BLUR = 20
private const val EPOCH = 0L

public class PhoneTools(
    internal val clock: WallClock,
    internal val links: MessageLinks = MessageLinks(),
    internal val dock: @Composable BoxScope.(AppPluginHost) -> Unit = {},
)

/** An installation is scoped to a single episode playback. Plugins receive selectors and capabilities only. */
public class PhoneInstallation(
    internal val owner: TitleSession,
    internal val title: TitlePack,
    internal val plugins: Plugins,
    internal val tools: PhoneTools,
    internal val services: () -> PlaybackServices,
) {
    public constructor(
        owner: TitleSession,
        title: TitlePack,
        plugins: Plugins,
        clock: WallClock,
        services: () -> PlaybackServices,
    ) : this(owner, title, plugins, PhoneTools(clock), services)

    internal val apps =
        title.manifest.apps
            .mapNotNull { app -> plugins.app(app.kind)?.let { app to it } }
            .toMap()
    internal val routes =
        InstalledRoutes(
            apps.keys.map { it.id }.toSet(),
            title.cast.threads.associate {
                it.id to
                    it.host
            },
        )
}

/** The app recreates the installation on a playback change, including a restart of the same episode. */
@Composable
public fun StoryPhone(
    installation: PhoneInstallation,
    image: ImageBitmap?,
    emit: (String) -> Unit,
    leave: () -> Unit,
) {
    key(installation) {
        val session = installation.owner
        val title = installation.title
        val scope = rememberCoroutineScope()
        val exit by rememberUpdatedState(leave)
        val signal by rememberUpdatedState(emit)
        val surfaces = remember { InstalledSurfaces(session, scope, installation.plugins) }
        val mount = rememberMount(installation, surfaces, { exit() }, { signal(it) })
        DisposableEffect(mount, installation) {
            val links = installation.tools.links
            links.attach(installation, mount)
            onDispose { links.detach(mount) }
        }
        val notices = remember { SessionNotices(session, title, installation.tools.clock, scope) }
        val travel = remember { Animatable(if (mount.controller.state.current is PhoneRoute.App) FULL else STILL) }
        bindNavigation(session, mount.controller, mount.navigation, mount.thread) { travel.value }
        surfaces.observe()
        noticeWindow(notices, travel.isRunning || mount.controller.state.modal != null)
        noticeCues(notices, emit)
        val colors = Studio.colors
        val palette = WallpaperPalette(colors.surface3, colors.surface0, colors.scrim, BLUR.dp)
        val theme = rememberNoticeTheme(title) { wallpaper(image, palette, WallpaperLayer.Locked) }
        val desktop = rememberDesktop(session, mount.host, installation.apps)
        val backdrop: @Composable () -> Unit = { wallpaper(image, palette, WallpaperLayer.Home) }
        val slots =
            ShellSlots<AppRoute>(
                lock = {
                    sessionLock(notices, theme.lock, theme.earlier, mount.navigation::open, mount.navigation::home)
                },
                scene = { installedScene(installation) },
                overlay = { surfaces.draw(it) },
                desktop = { desktop.desktop(it, travel, backdrop) },
            )
        PhoneFrame(wallpaper = backdrop) {
            installedPages(installation, surfaces, slots, notices, theme)
        }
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
        val initial = routes.restore(frame.viewState, frame.director.locked)
        val controller =
            ShellController(initial, { exit() }, { signal("tick") }) {
                session.intent(it.route(frame.playback))
            }
        val links =
            PluginRoutes<AppRoute, studio.ui.phone.plugin.SurfaceRequest>(
                routes::destination,
                { _, route -> route.thread },
                surfaces::present,
            )
        controller.mount(session, title, links, installation.services()) { signal(it) }.also {
            surfaces.mount =
                it
        }
    }
}

@Composable
private fun installedPages(
    installation: PhoneInstallation,
    surfaces: InstalledSurfaces,
    slots: ShellSlots<AppRoute>,
    notices: SessionNotices,
    theme: NoticeTheme,
) {
    val session = installation.owner
    val title = installation.title
    val mount = surfaces.mount
    val pull = rememberShadePull(Studio.motion.sheetUp.spec)
    val date = storyDate(session)
    shellSignals(mount, installation.tools.clock, pull)
    val reduced = Studio.motion.reduced
    val ending =
        remember(theme, title, reduced) {
            val next = title.continueLabel(session.state.value.episode)
            EndingPresentation(theme.ending, title.manifest.name, next, SleepWake(reduced))
        }
    sessionEnding(session, ending, { stage ->
        if (stage == EndingStage.SLEEP) mount.host.cue("ui.lock")
        if (stage == EndingStage.HELD) mount.host.cue("soft")
    }, mount.controller::leave) {
        sessionRecap(notices, theme) {
            sessionShade(notices, pull, theme.shade(date), mount.navigation::open) {
                val state = mount.controller.state
                installedQuestion(
                    installation,
                    surfaces,
                    state,
                    status = { installedStatus(installation, pull, mount.host.services as? ImageServices) },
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
        Box(Modifier.weight(FULL)) {
            shellLayers(mount.controller::state, slots, surfaces::back)
            if (!state.locked && state.modal == null) {
                if (state.scene == null) installation.tools.dock(this, mount.host)
                sessionAlerts(notices, theme.alert, theme.motion, theme.pill, mount.navigation::open)
            }
        }
        if (!state.locked && state.scene == null) {
            homePill(title.lexicon["phone.home"] ?: "Home", colors.onSurfaceHigh, mount.host.nav::home)
        }
    }
}

@Composable
private fun storyDate(session: TitleSession): String {
    val dates = remember(session) { session.state.map { it.storyClock?.date }.distinctUntilChanged() }
    val initial =
        session.state.value.storyClock
            ?.date
    val date by dates.collectAsState(initial)
    return date?.format().orEmpty()
}

@Composable
private fun installedStatus(
    installation: PhoneInstallation,
    pull: ShadePull,
    images: ImageServices?,
) {
    val session = installation.owner
    val initial =
        remember(session) {
            val frame = session.state.value
            frame.storyClock ?: frame.view.nextTimed ?: StoryInstant(EPOCH)
        }
    val now = storyMinutes(session, initial)
    val phone = installation.title.manifest.phone
    val profile = remember { StatusProfile(phone.carrier, phone.battery, initial) }
    val style = Studio.type.meta.copy(color = Studio.colors.onSurfaceHigh)
    statusBar(now, profile, style, pull.handle) {
        titleIndicators(installation, images)
    }
}

@Composable
private fun installedScene(installation: PhoneInstallation) {
    val session = installation.owner
    val title = installation.title
    val frame by session.state.collectAsState()
    val ink = Studio.colors.onSurfaceHigh
    val style =
        SceneText(
            Studio.type.header.copy(color = ink),
            Studio.type.body.copy(color = ink),
            title.lexicon["scene.advance"] ?: "Continue",
        )
    session.sceneLayer(
        frame,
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
) {
    LaunchedEffect(mount, pull) {
        val cues = ShellCues(emptyMap(), mount.host::cue)
        var last = mount.controller.state
        var shade = false
        snapshotFlow { mount.controller.state to pull.shown }.collect { (next, visible) ->
            val now = clock.monotonicMs()
            if (visible && !shade) cues.play(ShellEvent.Shade, now)
            if (last.modal != next.modal && next.modal != null) cues.play(ShellEvent.Dialog, now)
            if (last.locked != next.locked) cues.play(if (next.locked) ShellEvent.Lock else ShellEvent.Unlock, now)
            last = next
            shade = visible
        }
    }
}
