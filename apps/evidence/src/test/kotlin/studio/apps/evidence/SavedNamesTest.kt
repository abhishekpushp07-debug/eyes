package studio.apps.evidence

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.handle
import studio.apps.evidence.picker.revealedProofPins
import studio.engine.query.Pins
import studio.engine.world.PlayerPin
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SavedNamesTest {
    @Test
    fun anotherSaveOfTheSameMessageNeverInheritsAnOldName() {
        val owner = EvidenceRecents()
        val original = PlayerPin(ThreadId("chat"), FIRST, FIRST)
        val live = Pins(persistentSetOf(), persistentSetOf(), persistentSetOf(original))
        owner.inventory(mapOf(original.handle() to original))
        owner.names.value = mapOf(original.handle() to SAVED_LABEL)
        assertEquals(SAVED_LABEL, owner.namesFor(live)[original.handle()])
        assertTrue(EvidenceRecents().namesFor(live).isEmpty())
        assertTrue(owner.namesFor(live.copy(saved = persistentSetOf())).isEmpty())
        val later = original.copy(episode = FIRST.inc())
        assertTrue(owner.namesFor(live.copy(saved = persistentSetOf(later))).isEmpty())
        val replacement = original.copy()
        assertTrue(owner.namesFor(live.copy(saved = persistentSetOf(replacement))).isEmpty())
        owner.inventory(mapOf(replacement.handle() to replacement))
        assertTrue(owner.names.value.isEmpty())
    }

    private companion object {
        const val FIRST = 1
    }
}

internal fun checkSharedName(
    host: SessionPhoneHost<AppRoute, SurfaceRequest, PhotoServices>,
    route: AppRoute,
) {
    val recent = EvidenceRecents()
    val shown = mutableStateOf(true)
    val plugin = evidenceApp(EvidenceActions(media = EvidenceMedia(recent = recent)))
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
        shown.value = false
        view.settleShell()
        shown.value = true
        view.settleShell()
        val labels = view.shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        assertTrue(labels.any { it.text == SAVED_LABEL })
    }
    val visible = runBlocking { host.session.pins.first() }
    val labels = recent.namesFor(visible)
    val picker = revealedProofPins(visible, "Episode", "Mine", labels) { null }
    assertEquals(SAVED_LABEL, picker.single { it.player }.title)
}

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
