package studio.apps.evidence

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.LocalBoardClue
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.detail.EvidenceModels
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.script.model.ir.PinDef
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class BoardRestorationTest {
    @Test
    fun onlyAHeldGrantWithTheSameModelCanRestoreAnUnconfirmedPart() {
        val pin = sampleInventory(FIRST).single().copy(player = false)
        val clue = BoardClue(pin)
        clue.preview(MODEL, PART)
        val saved = clue.save()
        assertNull(BoardClue.restore(saved, BoardState(emptyList())))
        assertNull(BoardClue.restore(saved, BoardState(listOf(pin.copy(player = true)))))
        assertNull(BoardClue(pin.copy(player = true)).save())
        val board = BoardState(listOf(pin))
        val detail = assertNotNull(BoardClue.restore(saved, board))
        assertNull(detail.pending("other"))
        assertEquals(PART, detail.pending(MODEL)?.region)
        detail.closeViewer()
        assertNull(assertNotNull(BoardClue.restore(detail.save(), board)).pending(MODEL))
        assertNull(BoardClue.restore(listOf(pin.key, MODEL), board))
    }

    @Test
    fun lateImageCannotSelectAPartForTheNextQuestion() {
        val pin = sampleInventory(FIRST).single().copy(player = false)
        val board = BoardState(listOf(pin))
        val saved = listOf(pin.key, MODEL, PART)
        var current = true
        val clue = assertNotNull(BoardClue.restore(saved, board) { current })
        assertEquals(PART, clue.pending(MODEL)?.region)
        current = false
        assertNull(clue.pending(MODEL))
    }

    private companion object {
        const val FIRST = 1
    }
}

/** Rebuild both the activity and board plugin. Only registry values survive. */
internal fun checkRestoredClue(
    session: TitleSession,
    title: TitlePack,
    photos: PhotoServices,
    pin: PinDef,
) {
    val before = session.journal
    val scope = assertNotNull(session.selectors.clueScope())
    val route = AppRoute(AppId("evidence"))
    var registry = SaveableStateRegistry(null) { true }
    var restored = false
    repeat(ACTIVITIES) { count ->
        var detail: BoardClue? = null
        val models =
            EvidenceModels({ id -> MODEL.takeIf { id == pin.id } }) {
                detail = LocalBoardClue.current
            }
        val plugin =
            evidenceApp(EvidenceActions(media = EvidenceMedia(models))) { id -> pin.takeIf { id == it.id } }
        SessionPhoneHost(session, title, EvidenceNavigation, photos) {}.use { host ->
            withShell({
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    StudioTheme { plugin.Screen(route, host) }
                }
            }) { view ->
                if (count == INITIAL) {
                    registry = view.saveDetail(registry, scope) { detail }
                } else {
                    val held = assertNotNull(detail)
                    assertEquals(pin.id.value, held.key)
                    assertEquals(PART, held.pending(MODEL)?.region)
                    restored = true
                }
            }
        }
    }
    assertTrue(restored)
    assertEquals(before, session.journal)
}

private fun ComposeView.saveDetail(
    registry: SaveableStateRegistry,
    scope: String,
    selected: () -> BoardClue?,
): SaveableStateRegistry {
    assertNull(selected())
    val tile = shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
    assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action).invoke())
    settleShell()
    assertNotNull(selected()).preview(MODEL, PART)
    val saved = registry.performSave()
    assertTrue(scope in saved)
    return SaveableStateRegistry(saved) { true }
}

private const val MODEL = "camera"
private const val PART = "dial"
private const val INITIAL = 0
private const val ACTIVITIES = 2
