package studio.ui.kit.a11y

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

/** The same four words as the kit's own file, without the check that asks an Android view. */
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

@Suppress("UNUSED_PARAMETER")
internal fun Modifier.validatePressable(description: String?): Modifier = this
