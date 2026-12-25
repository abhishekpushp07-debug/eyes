package studio.ui.kit.a11y

import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

public fun Modifier.say(text: String): Modifier = semantics { contentDescription = text }

public fun Modifier.heading(): Modifier = semantics { heading() }

public fun Modifier.liveRegion(polite: Boolean): Modifier =
    semantics { liveRegion = if (polite) LiveRegionMode.Polite else LiveRegionMode.Assertive }

public fun Modifier.action(
    label: String,
    perform: () -> Unit,
): Modifier =
    semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(label) {
                    perform()
                    true
                },
            )
    }

private const val NO_FLAGS = 0
private val owner = SemanticsPropertyKey<PressableOwner>("StudioPressable")

private class PressableOwner(
    val location: String,
)

/** Read the actual merged label, including BasicText in third-party content. Debug builds only. */
@Composable
internal fun Modifier.validatePressable(description: String?): Modifier {
    val view = LocalView.current
    if (!description.isNullOrBlank() ||
        view.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == NO_FLAGS
    ) {
        return this
    }
    val identity = remember { PressableOwner(pressableLocation()) }
    DisposableEffect(view, identity) {
        val verify =
            Runnable {
                val root = view as? RootForTest ?: return@Runnable
                val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
                val node = nodes.firstOrNull { it.config.getOrNull(owner) === identity } ?: return@Runnable
                val visible =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .any { it.isNotBlank() }
                val spoken =
                    node.config
                        .getOrNull(
                            SemanticsProperties.ContentDescription,
                        ).orEmpty()
                        .any { it.isNotBlank() }
                if (!visible && !spoken) {
                    Log.e(
                        "StudioA11y",
                        "Pressable in ${identity.location} needs a description when it has no visible text",
                    )
                }
            }
        view.post(verify)
        onDispose { view.removeCallbacks(verify) }
    }
    return semantics { this[owner] = identity }
}

private fun pressableLocation(): String =
    Throwable()
        .stackTrace
        .firstOrNull { frame ->
            !frame.className.startsWith("androidx.") &&
                !frame.className.startsWith("studio.ui.kit.a11y.SemanticsKt") &&
                frame.className !in pressableImplementation
        }?.toString() ?: "Pressable"

private val pressableImplementation =
    setOf("studio.ui.kit.components.PressableKt", "studio.ui.kit.components.ButtonsKt")
