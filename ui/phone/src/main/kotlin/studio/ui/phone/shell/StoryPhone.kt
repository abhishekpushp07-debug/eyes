package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import studio.kernel.StoryInstant
import studio.kernel.WallClock
import studio.ui.kit.Studio
import studio.ui.kit.layout.toEdges
import studio.ui.phone.call.LocalCallPlace
import studio.ui.phone.call.callLayer
import studio.ui.phone.call.leaving
import studio.ui.phone.call.over
import studio.ui.phone.lock.EndingPresentation
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.LocalRoad
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.continueLabel
import studio.ui.phone.lock.road
import studio.ui.phone.lock.sessionEnding
import studio.ui.phone.notify.AlertContents
import studio.ui.phone.notify.NoticeTheme
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.noticeCues
import studio.ui.phone.notify.noticeWindow
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.notify.sessionAlertContents
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.notify.sessionRecap
import studio.ui.phone.notify.sessionShade
import studio.ui.phone.phone.HeldPhone
import studio.ui.phone.phone.phoneInHand
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.ImageServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.scene.withDirector

private const val FULL = 1f
private const val STILL = 0f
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
    key(Steady(installation)) {
        val scope = rememberCoroutineScope()
        val exit by rememberUpdatedState(leave)
        val signal by rememberUpdatedState(emit)
        val surfaces = remember { InstalledSurfaces(installation, scope) }
        val mount = rememberMount(installation, surfaces, { exit() }, { signal(it) })
        surfaces.bindMessageLinks()
        val minute = storyMinutes(installation.session, installation.start, installation.tools.clock)
        val travel = remember { Animatable(if (mount.controller.state.current is PhoneRoute.App) FULL else STILL) }
        surfaces.observe()
        val covered = travel.isRunning || mount.controller.state.modal != null
        phoneInHand(installation, PhoneSet(image, overrides), minute, { mount.controller.state.locked }) { phone ->
            val notices = rememberNotices(installation)
            noticeWindow(notices, covered, mount.controller.history.reading)
            noticeCues(notices, emit, phone.cues.notifications)
            surfaces.pages(phone, notices, minute, { travel }) { signal(it) }
        }
    }
}

/** They speak of everybody under the name that is saved on the phone in hand, so other names are another set of notices. */
@Composable
private fun rememberNotices(installation: PhoneInstallation): SessionNotices =
    key(installation.title.cast) {
        val scope = rememberCoroutineScope()
        remember { SessionNotices(installation.owner, installation.title, installation.tools.clock, scope) }
    }

/** All that is drawn with the look of the phone in hand. */
@Composable
private fun InstalledSurfaces.pages(
    phone: HeldPhone,
    notices: SessionNotices,
    minute: State<StoryInstant?>,
    travel: () -> Animatable<Float, AnimationVector1D>,
    signal: (String) -> Unit,
) {
    val image = phone.home
    val palette = phoneWallpaperPalette()
    // The lock darkens its own ground. Where phones change hands their walls must differ in a glance, so it is dark once.
    val behind = if (installation.changesHands) palette.copy(dim = Color.Transparent) else palette
    val theme = rememberNoticeTheme(installation.book) { wallpaper(image, behind, WallpaperLayer.Locked) }
    val desktop = rememberDesktop(installation, mount.host, mount.controller)
    val slots =
        phoneSlots(theme, notices, minute) { route ->
            desktop.desktop(route, travel) { wallpaper(image, palette, WallpaperLayer.Home) }
        }
    val title = installation.title
    val road = remember(title) { installation.owner.road(title, (mount.host.services as? PhotoServices)?.images) }
    CompositionLocalProvider(LocalHistoryPlace provides mount.controller.history, LocalRoad provides road) {
        installedFrame(this, image, palette, signal) {
            callLayer(installation.owner, mount.host) {
                bindNavigation(
                    installation.session,
                    mount.controller,
                    mount.navigation,
                    mount.thread,
                ) { travel().value }
                phone.raise(theme.lock.heading.clock) { installedPages(slots, notices, theme, phone.cues, minute) }
            }
        }
    }
}

private fun InstalledSurfaces.phoneSlots(
    theme: NoticeTheme,
    notices: SessionNotices,
    minute: State<StoryInstant?>,
    desktop: @Composable (AppRoute?) -> Unit,
): ShellSlots<AppRoute> =
    ShellSlots(
        lock = {
            notices.sessionLock(theme.lock, theme.earlier, mount.navigation::open, minute, mount.navigation::home)
        },
        scene = { installation.installedScene(showingSheet) },
        overlay = {}, // Installed surfaces share the slot above the shade, including during Back preview.
        desktop = { desktop(it?.route) },
    )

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
        val initial =
            routes
                .restore(frame.viewState, frame.director.locked, frame.director.ready?.context)
                .withDirector(frame)
        val controller =
            ShellController(initial, { exit() }, { signal("tick") }) {
                session.intent(it.route(frame.playback))
            }
        val links =
            PluginRoutes<AppRoute, studio.ui.phone.plugin.SurfaceRequest>(
                routes::destination,
                { _, route -> route.thread },
                surfaces::present,
                { context -> routes.destination(context, session.state.value) },
            )
        controller.mount(session, title, links, installation.services()) { signal(it) }.also {
            it.host.follow(installation::title)
            surfaces.attach(it)
            surfaces.prepare(frame)
        }
    }
}

private val PhoneUiState<*>.allowsAlerts: Boolean
    get() = !locked && modal == null

@Composable
private fun InstalledSurfaces.installedPages(
    slots: ShellSlots<AppRoute>,
    notices: SessionNotices,
    theme: NoticeTheme,
    overrides: ShellCueOverrides,
    minute: State<StoryInstant?>,
) {
    val sheet = Studio.motion.sheetUp.spec // Another phone comes up with a shade of its own, a closed one.
    val pull = key(mount.controller.state.scene != null, installation.title) { rememberShadePull { sheet } }
    val date by remember(minute, installation) { derivedStateOf { minute.value.shadeDate(installation.openingDay) } }
    val seenIntros = rememberSeenIntros(installation)
    shellSignals(mount, installation.tools.clock, pull, overrides)
    installedEnding(installation, mount, theme) {
        sessionRecap(notices, theme) {
            val images = { mount.host.services as? ImageServices }
            val shadeStatus: @Composable () -> Unit = { installedStatus(installation, minute, null, images) }
            val page: @Composable () -> Unit = {
                val state = mount.controller.state
                if (state.scene == null) Box(Modifier.toEdges().fillMaxSize().background(Studio.colors.surface0))
                installedQuestion(
                    installation,
                    this,
                    seenIntros,
                    status = {
                        installedStatus(installation, minute, pull, images)
                        if (state.away || state.overlay?.pinned == true) promptBar()
                    },
                ) {
                    pageLayers(installation, this, slots, notices, theme)
                }
            }
            phoneOverlayLayer(this) {
                sessionShade(notices, pull, theme.shade(date), mount.navigation::open, shadeStatus, page)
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
    val title = installation.title
    val call = LocalCallPlace.current
    val alerts =
        if (state.allowsAlerts) {
            sessionAlertContents(notices, theme.alert, theme.motion, theme.pill, call.leaving(mount.navigation::open))
        } else {
            AlertContents()
        }
    Column(Modifier.fillMaxSize()) {
        alerts.pill()
        // A scene can stop on a question in another chat. Keep its final beat readable until the tap.
        if (state.scene != null) alerts.transient()
        phonePage(state.pageLayout(), call.over(alerts.transient), Modifier.weight(FULL)) {
            shellLayers(mount.controller::state, slots, surfaces::back)
            if (state.scene == null && state.allowsAlerts) installation.tools.dock(this, mount.host)
        }
        if (!state.locked && state.scene == null) {
            val label = title.lexicon["phone.home"] ?: "Home"
            val waiting = title.lexicon["notice.waiting"] ?: "Story waiting"
            homePill(label, Studio.colors.onSurfaceHigh, waiting.takeIf { alerts.homeDot }, mount.host.nav::home)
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
private fun shellSignals(
    mount: InstalledMount,
    clock: WallClock,
    pull: ShadePull,
    overrides: ShellCueOverrides,
) {
    // Another phone has other cues. The listener stays, or the click of the phone that is laid down would not be heard.
    val sounds = rememberUpdatedState(remember(mount, overrides) { ShellCues(overrides.entries, mount.host::cue) })
    LaunchedEffect(mount, pull) {
        var last = mount.controller.state
        var shade = false
        snapshotFlow { mount.controller.state to pull.shown }.collect { (next, visible) ->
            val cues = sounds.value
            val now = clock.monotonicMs()
            if (visible && !shade) cues.play(ShellEvent.Shade, now)
            cues.transition(last, next, now)
            last = next
            shade = visible
        }
    }
}
