package studio.ui.phone.call

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.layout.safeTop
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.BackStandsAside
import studio.ui.phone.shell.coveredPage

private const val AWAY = 0f
private const val HERE = 1f
private const val MIDDLE = 0.5f

/** Small it is a little smaller and higher: it comes from the status bar and goes back there. */
private const val SMALLER = 0.08f

/**
 * Draws what is on the line, over everything. While [open] is false nothing is to be seen, but the phone goes on ringing.
 * [leave] makes the call small. It never ends one.
 */
public typealias CallSlot = @Composable (host: AppPluginHost, open: Boolean, leave: () -> Unit) -> Unit

/** The one call screen of the title. Without it a phone has no calls. */
public val LocalCallSlot: ProvidableCompositionLocal<CallSlot?> = staticCompositionLocalOf { null }

/**
 * How a page calls somebody, such as the header of a chat. Null for whom he cannot call now: the story waits for no call
 * there, and nobody of that name is on the line.
 */
public val LocalCalling: ProvidableCompositionLocal<(ContactId) -> (() -> Unit)?> = compositionLocalOf { { null } }

/** Over apps, tools and the lock screen. The phone underneath stays as it was left, silent to a screen reader. */
@Composable
internal fun callLayer(
    owner: TitleSession,
    host: AppPluginHost,
    phone: @Composable () -> Unit,
) {
    val slot = LocalCallSlot.current ?: return phone()
    val place = remember(owner) { CallPlace(owner).also { it.follow(owner.state.value) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(place, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { owner.state.collect(place::follow) }
    }
    val glass = LocalGlass.current
    SideEffect { glass?.called = place.open }
    DisposableEffect(glass) { onDispose { glass?.called = false } }
    val light = remember { Animatable(if (place.open) HERE else AWAY) }
    val motion = Studio.motion
    val writes = LocalFocusManager.current
    LaunchedEffect(place.open) {
        // He may be writing. The keyboard of the phone would lie over the keys of the call.
        if (place.open) writes.clearFocus(force = true)
        light.animateTo(if (place.open) HERE else AWAY, motion.pillIn.spec)
    }
    val seen by remember { derivedStateOf { place.open || light.value > AWAY } }
    CompositionLocalProvider(LocalCallPlace provides place, LocalCalling provides place.calling) {
        BackStandsAside(place.open) { Box(if (place.open) coveredPage else Modifier) { phone() } }
    }
    if (!place.heard) return
    Box(Modifier.fillMaxSize().comes { light.value }) {
        CompositionLocalProvider(LocalCallErrand provides place.errand(host)) { slot(host, seen, place::leave) }
    }
    Box(Modifier.fillMaxSize().safeTop(), Alignment.TopCenter) {
        if (place.open) place.Alerts() else chip(place, host)
    }
}

@Composable
private fun BoxScope.chip(
    place: CallPlace,
    host: AppPluginHost,
) {
    val small = place.small ?: return
    val contact =
        host.title.cast.contacts
            .firstOrNull { it.id == small.who } ?: return
    val name = if (contact.kind == ContactKind.UNKNOWN_NUMBER) maskedNumber(contact.name) else contact.name
    val word = if (small.asks) P64Words.CALL_NOW else P64Words.BACK_TO_CALL
    callChip(name, host.lex.text(word, "name" to name), place::back)
}

/** [light] is read while drawing. */
private fun Modifier.comes(light: () -> Float) =
    graphicsLayer {
        alpha = light()
        scaleX = HERE - SMALLER * (HERE - alpha)
        scaleY = scaleX
        transformOrigin = TransformOrigin(MIDDLE, AWAY)
    }
