package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import studio.engine.query.InteractionView
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.PreparedSheetHost
import studio.ui.kit.components.QuietButton
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.toEdges
import studio.ui.phone.examine.profileInHand
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

@Composable
internal fun InstalledSurfaces.surfaceContent(
    request: PluginRequest,
    receiver: SurfaceLayer<Target, InteractionView>,
    overlay: Overlay,
    pulse: Modifier,
) {
    if (overlay.coversContext) {
        Box(Modifier.toEdges().fillMaxSize().background(Studio.colors.surface0))
        Box(Modifier.fillMaxSize().then(pulse)) {
            installation.plugins.surface(request.kind).Surface(request, receiver)
        }
        return
    }
    if (request.usesSheet) {
        decisionSheet(request, receiver, overlay, pulse)
        return
    }
    val colors = Studio.colors
    Box(Modifier.toEdges().fillMaxSize().background(colors.scrim))
    Box(
        Modifier
            .fillMaxSize()
            .then(dialogFocus())
            .pointerInput(receiver) {
                detectTapGestures { if (!overlay.required) receiver.dismiss() }
            }.padding(Studio.dimens.space24),
        contentAlignment = Alignment.Center,
    ) {
        if (request.interaction.present == Presentation.DIALOG) {
            Box(pulse) { dialog(request.interaction, receiver::choose) }
        } else {
            Column(pulse.background(colors.surface1, Studio.shapes.card).padding(Studio.dimens.space24)) {
                controls(request, receiver)
            }
        }
    }
}

@Composable
private fun InstalledSurfaces.decisionSheet(
    request: PluginRequest,
    receiver: SurfaceLayer<Target, InteractionView>,
    overlay: Overlay,
    pulse: Modifier,
) {
    val heading = Studio.lexicon.text(LexKeys.DECISION_TITLE)
    val sheet =
        remember(heading, receiver, overlay.required, pulse) {
            BottomSheet(heading, required = overlay.required) {
                Column(pulse) { controls(request, receiver) }
            }
        }
    if (request.canPin()) {
        // A minimized instrument keeps its input state but yields Back, focus and the menu slot.
        PreparedSheetHost(sheet, !overlay.pinned, receiver::dismiss) {}
    } else if (mount.controller.state.scene != null) {
        sceneQuestion(sheet, receiver::dismiss)
    } else {
        phoneSheet(sheet, receiver::dismiss)
    }
}

@Composable
private fun InstalledSurfaces.dialog(
    interaction: InteractionView,
    choose: (Int) -> Unit,
) {
    val title = mount.host.title
    val view = installation.owner.state.value.view
    val rows = view.items(interaction.context)
    val last = rows.lastOrNull() as? Item.Pill
    val permission = last?.takeIf { it.event.kind == "perm.request" && rows.unbrokenFrom(rows.lastIndex) }?.event
    val caller = permission?.fields?.get("app")
    val context = interaction.context as? OpContext.InApp
    val app = title.manifest.apps.firstOrNull { if (caller == null) it.id == context?.id else it.label == caller }
    val phone = installation.profileInHand().owner
    val name = app?.label ?: caller ?: (if (phone.isBlank()) "Phone" else "$phone’s phone")
    val permissions = permission?.fields?.get("perms")
    val question = listOfNotNull(permissions, interaction.prompt).filter(String::isNotBlank).joinToString("\n\n")
    val icon = app?.let { installation.plugins.app(it.kind)?.defaultIcon }
    val fallback = icon ?: if (caller == null) Icons.Lock else Icons.Grid
    interaction.permission(permission, name)?.let { asked ->
        return askedPermission(
            asked,
            choose,
        ) { installedAppIcon(mount.host, app?.icon, fallback, Studio.colors.accent) }
    }
    val prompt = SystemPrompt(name, question, interaction.options.map { it.label })
    installedDialog(prompt, { installedAppIcon(mount.host, app?.icon, fallback, Studio.colors.accent) }, choose)
}

@Composable
private fun InstalledSurfaces.controls(
    request: PluginRequest,
    receiver: SurfaceLayer<Target, InteractionView>,
) {
    if (request.canPin()) {
        val label = mount.host.title.lexicon["phone.minimize"] ?: "Minimize"
        QuietButton(label, { receiver.pin(true) })
    }
    installation.plugins.surface(request.kind).Surface(request, receiver)
}
