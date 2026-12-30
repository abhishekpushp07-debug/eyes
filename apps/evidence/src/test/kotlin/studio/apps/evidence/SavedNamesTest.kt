package studio.apps.evidence

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.revealedProofPins
import studio.script.model.LexKeys
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * He gives a kept line a name, comes back to the board, and a new process brings the same session a new board. The name stands there each time.
 * [settle] lets the session take in what was touched.
 */
internal fun checkSharedName(
    host: SessionPhoneHost<AppRoute, SurfaceRequest, PhotoServices>,
    route: AppRoute,
    settle: () -> Unit,
) {
    val shown = mutableStateOf(true)
    val plugin = newBoard()
    withShell({
        StudioTheme { if (shown.value) plugin.Screen(route, host) }
    }) { view ->
        view.activateLabel(host.lex.text(LexKeys.EVIDENCE_MINE))
        val tile = view.shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action).invoke())
        view.settleShell()
        view.activateLabel(host.lex.text(LexKeys.EVIDENCE_RENAME))
        val edit = view.shellNodes().single { it.config.contains(SemanticsActions.SetText) }
        assertTrue(assertNotNull(edit.config[SemanticsActions.SetText].action).invoke(AnnotatedString(SAVED_LABEL)))
        view.settleShell()
        view.activateLabel(host.lex.text(LexKeys.DECISION_CONFIRM))
        settle()
        shown.value = false
        view.settleShell()
        shown.value = true
        view.settleShell()
        assertTrue(SAVED_LABEL in view.labels())
    }
    val fresh = newBoard()
    withShell({ StudioTheme { fresh.Screen(route, host) } }) { assertTrue(SAVED_LABEL in it.labels()) }
    val visible = runBlocking { host.session.pins.first() }
    val picker = revealedProofPins(visible, "Episode", "Mine") { null }
    assertEquals(SAVED_LABEL, picker.single { it.player }.title)
}

/** As after the settings or a restart: nothing of the board before it is left. */
private fun newBoard() = evidenceApp(EvidenceActions(media = EvidenceMedia(recent = EvidenceRecents())))

private fun ComposeView.labels(): List<String> =
    shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

private fun ComposeView.activateLabel(label: String) {
    val button =
        shellNodes().single { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
        }
    assertTrue(assertNotNull(button.config[SemanticsActions.OnClick].action).invoke())
    settleShell()
}

private const val SAVED_LABEL = "River"
