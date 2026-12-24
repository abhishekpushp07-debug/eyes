package studio.surfaces

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.SurfaceStyle

/** The phone host owns the overlay. This renderer handles only options exposed by the session. */
internal class RegisteredCardPlugin(
    private val renderer: CardRenderer,
    private val appearance: @Composable () -> CardAppearance,
    private val style: @Composable (SurfaceRequest) -> SurfaceStyle,
    private val input: @Composable (SurfaceRequest) -> CardInput,
) : SurfacePlugin {
    override val kind: String = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        // A successor can have the very same prompt. Never transfer an armed choice to its host.
        val card = remember(renderer, request, host) { renderer.mount(request.interaction, host) } ?: return
        mountedCardView(card, style(request), appearance(), input(request))
    }
}

/** Register once for the current phone. The host controls dismissal and accepts only its own visible rows. */
public fun cardSurface(
    keywords: Set<String> = emptySet(),
    fullScreen: (SurfaceRequest) -> Boolean = { false },
    heavy: (SurfaceRequest) -> Boolean = { false },
    hint: ((SurfaceRequest) -> Unit)? = null,
): SurfacePlugin {
    val labels = keywords.toSet()
    return RegisteredCardPlugin(
        renderer = CardRenderer { view, host -> MountedCard.bind(view, host, labels) },
        appearance = {
            CardAppearance(
                Studio.type.header.copy(color = Studio.colors.onSurfaceHigh),
                Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
                Studio.type.label.copy(color = Studio.colors.onSurfaceMedium),
                Studio.colors.accent,
                Studio.lexicon.text(LexKeys.DECISION_CONFIRM),
            )
        },
        style = { if (fullScreen(it)) SurfaceStyle.Full else SurfaceStyle.Sheet },
        input = { request ->
            val deliberate = heavy(request)
            val accessible = deliberate && screenReaderActive()
            val haptics = LocalHapticFeedback.current
            val ask = hint?.let { action -> { action(request) } }
            CardInput(deliberate, accessible, Studio.reduceMotion, ask) { progress ->
                val feedback =
                    when {
                        progress >= COMPLETE -> HapticFeedbackType.Confirm
                        progress >= MIDPOINT -> HapticFeedbackType.LongPress
                        else -> HapticFeedbackType.TextHandleMove
                    }
                haptics.performHapticFeedback(feedback)
            }
        },
    )
}

@Composable
private fun screenReaderActive(): Boolean {
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java) ?: return false
    var active by remember(manager) { mutableStateOf(manager.isEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.AccessibilityStateChangeListener { active = it }
        manager.addAccessibilityStateChangeListener(listener)
        onDispose { manager.removeAccessibilityStateChangeListener(listener) }
    }
    return active
}

private const val MIDPOINT = 0.5f
private const val COMPLETE = 1f
