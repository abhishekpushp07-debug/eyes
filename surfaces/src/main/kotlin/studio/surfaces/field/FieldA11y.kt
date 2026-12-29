package studio.surfaces.field

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import studio.engine.director.TimePolicy
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/**
 * How a scene stands on the screen. With a [clock] it goes on by itself, without one when he asks for the next moment.
 * All of them build the same order.
 */
internal enum class FieldForm(
    val clock: Boolean,
    val pictures: Boolean,
) {
    SEEN(clock = true, pictures = true),
    SLOW(clock = false, pictures = true),
    WORDS(clock = false, pictures = false),
}

/** Until he chooses one himself: words for whoever listens to his phone, no clock for whoever has asked for more [time]. */
@Composable
internal fun suitedForm(time: TimePolicy): FieldForm =
    when {
        listens() -> FieldForm.WORDS
        time != TimePolicy.Standard -> FieldForm.SLOW
        else -> FieldForm.SEEN
    }

@Composable
private fun listens(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) } ?: return false
    var on by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/** A scene, and above it the one place where its form is chosen, from the first moment to the last. */
@Composable
internal fun fieldPage(
    form: FieldForm,
    choose: (FieldForm) -> Unit,
    scene: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        formRow(form, choose)
        Box(Modifier.weight(FULL)) { scene() }
    }
}

@Composable
private fun formRow(
    form: FieldForm,
    choose: (FieldForm) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space12)) {
        formSwitch(Studio.lexicon.text(P65Words.SLOW), form == FieldForm.SLOW) {
            choose(if (it) FieldForm.SLOW else FieldForm.SEEN)
        }
        formSwitch(Studio.lexicon.text(P65Words.TEXT), form == FieldForm.WORDS) {
            choose(if (it) FieldForm.WORDS else FieldForm.SEEN)
        }
    }
}

/** The tick says it without a colour. */
@Composable
private fun RowScope.formSwitch(
    label: String,
    on: Boolean,
    turn: (Boolean) -> Unit,
) {
    val colors = Studio.colors
    val size = Studio.dimens
    val ink = if (on) colors.accent else colors.onSurfaceMedium
    Row(
        Modifier
            .weight(FULL)
            .clip(Studio.shapes.pill)
            .toggleable(on, role = Role.Switch, onValueChange = turn)
            .heightIn(min = size.minTouchTarget)
            .padding(horizontal = size.space8),
        horizontalArrangement = Arrangement.spacedBy(size.space4, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) Icon(Icons.Check, null, tint = ink)
        Text(label, style = Studio.type.label, color = ink)
    }
}

private const val FULL = 1f
