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
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.PinDef
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class BoardRestorationTest {
    private val pin = sampleInventory(SAMPLE).single().copy(player = false)
    private val board = BoardState(listOf(pin))
    private val clue = BoardClue(pin) { ACTIVE }

    @Test
    fun onlyAHeldGrantWithTheSameModelCanRestoreAnUnconfirmedPart() {
        clue.preview(MODEL, PART, true, SECOND)
        assertNull(clue.takeViewer(MODEL, true, PAGES))
        val saved = assertNotNull(clue.save())
        assertEquals(listOf(pin.key, MODEL, PART, "true", SECOND.toString()), saved)
        assertNull(BoardClue.restore(saved, BoardState(emptyList())) { ACTIVE })
        assertNull(BoardClue.restore(saved, BoardState(listOf(pin.copy(player = true)))) { ACTIVE })
        assertNull(BoardClue(pin.copy(player = true)) { ACTIVE }.save())
        val detail = restored()
        assertNull(detail.takeViewer("other", true, PAGES))
        assertNull(detail.takeViewer(MODEL, true, PAGES))
        assertNull(BoardClue.restore(listOf(pin.key, MODEL), board) { ACTIVE })
        assertNull(BoardClue.restore(saved.dropLast(SAMPLE) + "-1", board) { ACTIVE })
    }

    @Test
    fun lowPolicyForcesStillsAndNeitherViewerNorPartCanBeReplayed() {
        clue.preview(MODEL, PART, false, INITIAL)
        val detail = restored()
        val low = assertNotNull(detail.takeViewer(MODEL, false, PAGES))
        assertTrue(low.stills)
        assertEquals(INITIAL, low.page)
        assertNull(detail.takeViewer(MODEL, false, PAGES))
        assertEquals(PART, low.takeRegion { it == PART })
        assertNull(low.takeRegion { true })
        assertNull(restored().takeViewer(MODEL, false, INITIAL))
        val high = assertNotNull(restored().takeViewer(MODEL, true, INITIAL))
        assertTrue(!high.stills)
        assertNull(high.takeRegion { false })
        assertNull(high.takeRegion { true })
    }

    @Test
    fun closedOrReplacedViewerCannotRestoreALatePart() {
        clue.preview(MODEL, PART, true, SECOND)
        assertNull(restored().takeViewer(MODEL, true, SECOND))
        val detail = restored()
        val viewer = assertNotNull(detail.takeViewer(MODEL, true, PAGES))
        detail.closeViewer()
        assertNull(viewer.takeRegion { true })
        assertEquals(listOf(pin.key), detail.save())
        val again = restored()
        val old = assertNotNull(again.takeViewer(MODEL, true, PAGES))
        again.preview(MODEL, PART, true, SECOND)
        assertNull(old.takeRegion { true })
        val detached = restored()
        val delayed = assertNotNull(detached.takeViewer(MODEL, true, PAGES))
        detached.retire()
        detached.preview(MODEL, PART, true, SECOND)
        assertNull(delayed.takeRegion { true })
        assertNull(detached.save())
    }

    @Test
    fun lateImageCannotSelectAPartForTheNextQuestion() {
        clue.preview(MODEL, PART, true, SECOND)
        var current = ACTIVE
        val delayed = assertNotNull(BoardClue.restore(clue.save(), board) { current })
        val loading = assertNotNull(BoardClue.restore(clue.save(), board) { current })
        val opening = assertNotNull(loading.takeViewer(MODEL, true, PAGES))
        current = NEXT
        assertNull(delayed.takeViewer(MODEL, true, PAGES))
        assertNull(opening.takeRegion { true })
    }

    @Test
    fun changingQuestionBeforeRecreationExpiresTheLiveViewerAndItsSave() {
        var question = ACTIVE
        val first = BoardClue(pin) { question }
        first.preview(MODEL, PART, true, SECOND)
        assertEquals(ACTIVE, first.scope)
        assertNotNull(first.save())
        question = NEXT
        assertNull(first.save())
        val another = BoardClue(pin) { question }
        assertEquals(NEXT, another.scope)
        assertNull(another.takeViewer(MODEL, true, PAGES))
        question = ACTIVE
        assertNull(first.save())
        assertNull(another.save())
    }

    private fun restored() = assertNotNull(BoardClue.restore(clue.save(), board) { ACTIVE })

    private companion object {
        const val ACTIVE = "one"
        const val NEXT = "two"
        const val SAMPLE = 1
    }
}

/** Rebuild both the activity and board plugin. Only registry values survive. */
internal fun checkRestoredClue(
    run: VirtualDirector<TitleSession, SessionState>,
    title: TitlePack,
    photos: PhotoServices,
    pin: PinDef,
) {
    val session = run.director
    val before = session.state.value
    val scope = assertNotNull(session.selectors.clueScope())
    val route = AppRoute(AppId("evidence"))
    var registry = SaveableStateRegistry(null) { true }
    var restored = false
    repeat(ACTIVITIES) { count ->
        var detail: BoardClue? = null
        val plugin = cluePlugin(pin) { detail = it }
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
                    assertRestoredPage(held)
                    restored = true
                }
            }
        }
        assertNull(assertNotNull(detail).save())
    }
    assertTrue(restored)
    run.advanceUntilIdle()
    assertSame(before, session.state.value)
}

private fun cluePlugin(
    pin: PinDef,
    display: (BoardClue?) -> Unit,
): AppPlugin {
    val models =
        EvidenceModels({ id -> MODEL.takeIf { id == pin.id } }) {
            display(LocalBoardClue.current)
        }
    return evidenceApp(EvidenceActions(media = EvidenceMedia(models))) { id -> pin.takeIf { id == it.id } }
}

private fun assertRestoredPage(held: BoardClue) {
    val viewer = assertNotNull(held.takeViewer(MODEL, true, PAGES))
    assertTrue(viewer.stills)
    assertEquals(SECOND, viewer.page)
    assertEquals(PART, viewer.takeRegion { it == PART })
    assertNull(viewer.takeRegion { true })
    assertNull(held.takeViewer(MODEL, true, PAGES))
}

internal fun checkExpiredClue(
    host: AppPluginHost,
    pin: PinDef,
    run: VirtualDirector<TitleSession, SessionState>,
) {
    val scope = assertNotNull(host.session.clueScope())
    val route = AppRoute(AppId("evidence"))
    val registry = SaveableStateRegistry(null) { true }
    var detail: BoardClue? = null
    val plugin = cluePlugin(pin) { detail = it }
    withShell({
        CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
            StudioTheme { plugin.Screen(route, host) }
        }
    }) { view ->
        view.saveDetail(registry, scope) { detail }
        val selected = assertNotNull(detail)
        assertNotNull(selected.save())
        run.director.intent(Intent.Play(Input.Choose(INITIAL, INITIAL)))
        run.advanceUntilIdle()
        assertNull(run.director.state.value.lastRejection)
        assertTrue(host.session.clueScope() != scope)
        assertNull(selected.save())
        assertTrue(scope !in registry.performSave())
    }
}

private fun ComposeView.saveDetail(
    registry: SaveableStateRegistry,
    scope: String,
    selected: () -> BoardClue?,
): SaveableStateRegistry {
    assertNull(selected())
    val tile = shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
    val open = assertNotNull(tile.config[SemanticsActions.OnClick].action)
    assertTrue(open())
    settleShell()
    val held = assertNotNull(selected())
    held.preview(MODEL, PART, true, SECOND)
    assertFalse(open())
    settleShell()
    val saved = registry.performSave()
    val expected = listOf(held.key, MODEL, PART, "true", SECOND.toString())
    assertSame(held, selected())
    assertEquals(expected, saved[scope]?.single())
    return SaveableStateRegistry(saved) { true }
}

internal fun ComposeView.boardAction(label: String): () -> Boolean {
    val button =
        shellNodes().single {
            it.config.contains(SemanticsActions.OnClick) &&
                it.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.text == label } == true
        }
    return assertNotNull(button.config[SemanticsActions.OnClick].action)
}

/** Reopening the same saved message must not revive the previous detail's controls. */
internal fun ComposeView.revisitSavedPin(
    words: Lexicon,
    text: String,
    settle: () -> Unit = { settleShell() },
) {
    fun open() {
        assertTrue(boardAction(words.text(LexKeys.EVIDENCE_MINE))())
        settle()
        val tile = shellNodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action).invoke())
        settle()
        val labels = shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        assertTrue(labels.any { it.text == text })
    }
    open()
    val back = boardAction(words.text(LexKeys.CHAT_BACK))
    val remove = boardAction(words.text(LexKeys.EVIDENCE_REMOVE))
    assertTrue(back())
    assertFalse(remove())
    settle()
    open()
    assertFalse(back())
    assertFalse(remove())
}

private const val MODEL = "camera"
private const val PART = "dial"
private const val INITIAL = 0
private const val SECOND = 1
private const val PAGES = 2
private const val ACTIVITIES = 2
