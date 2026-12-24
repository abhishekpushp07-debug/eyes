package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.world.Attempt
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.Pending
import studio.engine.world.PinOffer
import studio.engine.world.ProofAnchor
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.grant
import studio.engine.world.use
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PinFactsTest {
    private val fixture = sample()
    private val pin = fixture.second.pins.first().id
    private val thread = ThreadId("nell")
    private val sender = ContactId("nell")
    private val start = StoryInstant(MIDNIGHT)
    private val line = Item.Bubble(FIRST, start, sender, Body.Text("Map of the desk"))

    @Test
    fun theVisibleHistoryHasARecipientAndTimeWithNoOutcome() {
        val state = MutableStateFlow(frame(FIRST))
        val selectors = Selectors(state)
        assertNull(selectors.pinFacts(pin.value))
        state.value = frame(SECOND)
        val facts = assertNotNull(selectors.pinFacts(pin.value))
        val name = fixture.first.cast.contacts.single { it.id == sender }.name
        assertEquals(listOf(name), facts.shownTo)
        assertEquals("${start.date.format()} · ${start.clock.format()}", facts.savedAt)
        assertTrue(facts.alreadyShown)
        assertNull(selectors.pinFacts("missing"))
        state.value = frame(FIRST)
        assertNull(selectors.pinFacts(pin.value))
    }

    @Test
    fun aVisibleOfferMatchesOnlyItsOwnMessageAndSavedPagesCountTowardTheLimit() {
        val base = frame(SECOND)
        val world = base.view.raw
        val pending = Pending(offers = persistentMapOf(pin to PinOffer("message(nell, 00:00, \"Map\")")))
        val visible = RevealedWorld(world.copy(pending = pending, inventory = Inventory()), SECOND, fixture.second)
        val state = MutableStateFlow(base.copy(view = visible))
        val selectors = Selectors(state)
        assertNull(selectors.matchingOffer(thread, FIRST))
        state.value = state.value.copy(director = base.director.copy(locked = false))
        assertEquals(pin, selectors.matchingOffer(thread, FIRST))
        assertNull(selectors.matchingOffer(thread, SECOND))
        assertTrue(selectors.canSavePin())
        val pages = List(LIMIT) { ViewState.PagePin("s1", FIRST, it) }.toPersistentList()
        state.value = base.copy(viewState = ViewState(player = ViewState.Player(pagePins = pages)))
        assertNull(selectors.matchingOffer(thread, FIRST))
        assertFalse(selectors.canSavePin())
    }

    private fun frame(through: Int): SessionState {
        val (title, pack) = fixture
        val base = World.start(title, pack)
        val attempt = Attempt(pins = persistentListOf(pin), anchor = ProofAnchor(thread, FIRST, sender))
        val history = base.inventory.grant(pin, SECOND).use(pin, INDEX, ChoiceResult.PARTIAL)
        val rows = persistentListOf(line, Item.PinDrop(SECOND, start, pin))
        val world =
            base.copy(
                seq = SECOND,
                inventory = history,
                threads = persistentMapOf(thread to ThreadState(rows)),
                pending = Pending(interaction = INDEX, attempts = persistentMapOf(INDEX to attempt)),
            )
        return SessionState(
            RevealedWorld(world, through, pack),
            DirectorState(revealed = through),
            SessionStatus.PLAYING,
        )
    }

    private companion object {
        const val MIDNIGHT = 0L
        const val INDEX = 0
        const val FIRST = 1
        const val SECOND = 2
        const val LIMIT = 60
    }
}
