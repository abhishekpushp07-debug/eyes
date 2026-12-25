package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import studio.script.model.AppDef
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneFrameTag.Screen
import studio.ui.phone.shell.PhoneFrameTag.Surface

/** Only bounded categories leave the shell. No title, route, thread or overlay identifiers. */
@Immutable
public data class PhoneFrameTag(
    val screen: Screen,
    val surface: Surface?,
) {
    public enum class Screen {
        LOCK,
        HOME,
        SCENE,
        CHAT,
        CHAT_LIST,
        MESSAGES,
        MESSAGES_LIST,
        FILES,
        EVIDENCE,
        LEDGER,
        RECORDER,
        APP,
    }

    public enum class Surface { SHADE, SHEET, DIALOG, QUESTION, FULL }
}

public val LocalPhoneFrame: ProvidableCompositionLocal<((PhoneFrameTag?) -> Unit)?> = staticCompositionLocalOf { null }

@Composable
internal fun reportPhoneFrame(
    surfaces: InstalledSurfaces,
    intro: Boolean,
    question: Boolean,
) {
    val publish = LocalPhoneFrame.current ?: return
    val shade = LocalShadePull.current?.shown == true
    val state = surfaces.mount.controller.state
    val frame = state.frameTag(surfaces.installation.apps.keys, shade, intro || surfaces.showingSheet, question)
    DisposableEffect(publish) { onDispose { publish(null) } }
    SideEffect { publish(frame) }
}

internal fun PhoneUiState<AppRoute>.frameTag(
    apps: Collection<AppDef>,
    shade: Boolean,
    sheet: Boolean,
    question: Boolean,
): PhoneFrameTag {
    val surface =
        when {
            shade -> Surface.SHADE
            locked -> null
            modal?.coversContext == true -> Surface.FULL
            sheet -> Surface.SHEET
            modal != null -> Surface.DIALOG
            question || overlay?.pinned == true -> Surface.QUESTION
            else -> null
        }
    return PhoneFrameTag(page(apps), surface)
}

private fun PhoneUiState<AppRoute>.page(apps: Collection<AppDef>): Screen {
    if (locked) return Screen.LOCK
    if (scene != null) return Screen.SCENE
    val route = current as? PhoneRoute.App ?: return Screen.HOME
    val kind = apps.firstOrNull { it.id == route.app }?.kind
    return appScreen(kind, route.route.thread != null)
}

private fun appScreen(
    kind: String?,
    thread: Boolean,
): Screen =
    when (kind) {
        "chat" -> if (thread) Screen.CHAT else Screen.CHAT_LIST
        "messages" -> if (thread) Screen.MESSAGES else Screen.MESSAGES_LIST
        "files" -> Screen.FILES
        "evidence" -> Screen.EVIDENCE
        "ledger" -> Screen.LEDGER
        "recorder" -> Screen.RECORDER
        else -> Screen.APP
    }
