package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.query.clueScope
import studio.engine.query.proofOptionDelayMs
import studio.engine.query.proofOptions
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.session.allows
import studio.engine.vm.Input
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
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ProofRules
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class PinFactsTest {
    private val fixture = sample()
    private val pin =
        fixture.second.pins
            .first()
            .id
    private val thread = ThreadId("nell")
    private val sender = ContactId("nell")
    private val start = StoryInstant(MIDNIGHT)
    private val line = Item.Bubble(FIRST, start, sender, Body.Text("Map of the desk"))

    @Test
    fun anonymousRecipientsNeverExposeTheirNumberInProofHistory() {
        val base = frame(SECOND)
        val released = base.view.raw
        val peer = Contact(sender, "+1 202 555 0150", kind = ContactKind.UNKNOWN_NUMBER)
        val cast = Cast(listOf(peer), released.cast.threads)
        val visible = RevealedWorld(released.copy(cast = cast), SECOND, fixture.second)
        val state = MutableStateFlow(base.copy(view = visible))
        val facts = assertNotNull(Selectors(state).pinFacts(pin.value))
        assertTrue(facts.shownTo.isEmpty())
        assertTrue(facts.alreadyShown)
    }

    @Test
    fun theVisibleHistoryHasARecipientAndTimeWithNoOutcome() {
        val state = MutableStateFlow(frame(FIRST))
        val selectors = Selectors(state)
        assertNull(selectors.pinFacts(pin.value))
        state.value = frame(SECOND)
        val facts = assertNotNull(selectors.pinFacts(pin.value))
        val name =
            fixture.first.cast.contacts
                .single { it.id == sender }
                .name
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

    @Test
    fun otherPromptsAndAttemptsNeverBecomeRecipients() {
        val base = frame(SECOND)
        val proof = Attempt(anchor = ProofAnchor(thread, FIRST, sender), presentation = Presentation.PROOF)
        val attempts =
            persistentMapOf(
                INDEX to proof,
                FIRST to proof,
                SECOND to proof.copy(presentation = Presentation.DIALOG),
                THIRD to proof.copy(pins = persistentListOf(pin)),
                FOURTH to proof.copy(anchor = ProofAnchor(thread, SECOND, sender)),
            )
        val pending = Pending(INDEX, optional = persistentSetOf(FIRST, SECOND, THIRD, FOURTH), attempts = attempts)
        val visible = RevealedWorld(base.view.raw.copy(pending = pending), SECOND, fixture.second)
        val idle = base.director.copy(locked = false, mode = DirectorMode.IDLE)
        val state = MutableStateFlow(base.copy(view = visible, director = idle))
        val selectors = Selectors(state)
        assertTrue(selectors.proofChoices("unknown").isEmpty())
        assertEquals(listOf(INDEX, FIRST), selectors.proofChoices(pin.value).map { it.index })
        val submit = Input.Present(FIRST, pin)
        assertFalse(state.value.allows(state.value, idle, submit))
        val chat = idle.copy(focus = OpContext.InThread(thread))
        val active = state.value.copy(director = chat)
        assertTrue(active.allows(active, chat, submit))
        assertFalse(active.allows(active, chat, Input.Present(SECOND, pin)))
        assertFalse(active.allows(active, chat, Input.Present(THIRD, pin)))
        state.value = active.copy(director = idle.copy(locked = true))
        assertTrue(selectors.proofChoices(pin.value).isEmpty())
    }

    @Test
    fun onlyOptedInProofsCanListHeldNamedPinsThatHaveNotBeenUsed() {
        val base = frame(SECOND)
        val ask = OptionDef("Show", pins = listOf(PinId("future"), pin))
        val prompt = InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, "?", null, listOf(ask))
        val pack = EpisodePack(fixture.second.header, emptyList(), listOf(prompt), pins = fixture.second.pins)
        val revealed = Inventory().grant(pin, SECOND).grant(PinId("unlisted"), SECOND)
        val idle = base.director.copy(locked = false, mode = DirectorMode.IDLE)
        val fresh = Attempt(anchor = ProofAnchor(thread, FIRST, sender), presentation = Presentation.PROOF)

        fun available(
            rules: ProofRules,
            attempt: Attempt = fresh,
        ): SessionState {
            val asks = Pending(interaction = INDEX, attempts = persistentMapOf(INDEX to attempt))
            val world = base.view.raw.copy(inventory = revealed, pending = asks, proof = rules)
            return base.copy(director = idle, view = RevealedWorld(world, SECOND, pack))
        }

        assertTrue(available(ProofRules()).proofOptions(INDEX).isEmpty())
        val enabled = ProofRules(showOptions = true)
        assertEquals(listOf(pin), available(enabled).proofOptions(INDEX))
        assertTrue(available(enabled).proofOptions(FIRST).isEmpty())
        assertTrue(available(enabled.copy(hint = ProofRules.Hint.None)).proofOptions(INDEX).isEmpty())
        val hidden = fresh.copy(anchor = ProofAnchor(thread, THIRD, sender))
        assertTrue(available(enabled, hidden).proofOptions(INDEX).isEmpty())
        val shown = fresh.copy(pins = persistentListOf(pin))
        assertTrue(available(enabled, shown).proofOptions(INDEX).isEmpty())
        val tried = fresh.copy(tried = persistentSetOf(INDEX))
        assertTrue(available(enabled, tried).proofOptions(INDEX).isEmpty())
    }

    @Test
    fun questionLocksCanOnlyNarrowTheTitlesProofList() {
        val active = ProofRules(showOptions = true)
        val locked = buildJsonObject { put("optionPolicy", "never") }
        val always = buildJsonObject { put("optionPolicy", "always") }
        val delayed = buildJsonObject { put("optionDelayMs", WAIT_MS) }
        val attempts = buildJsonObject { put("missLimit", FIRST) }
        assertTrue(directed(active, locked).proofOptions(INDEX, WAIT_MS).isEmpty())
        assertTrue(directed(ProofRules(), always).proofOptions(INDEX).isEmpty())
        assertNull(directed(ProofRules(), delayed).proofOptionDelayMs(INDEX))
        assertEquals(listOf(pin), directed(active, always).proofOptions(INDEX))
        val waiting = directed(active, delayed)
        assertEquals(WAIT_MS, waiting.proofOptionDelayMs(INDEX))
        assertTrue(waiting.proofOptions(INDEX, WAIT_MS.dec()).isEmpty())
        assertEquals(listOf(pin), waiting.proofOptions(INDEX, WAIT_MS))
        assertTrue(directed(active, attempts).proofOptions(INDEX).isEmpty())
        assertEquals(listOf(pin), directed(active, attempts, tried = true).proofOptions(INDEX))
    }

    @Test
    fun anOpenClueCannotCrossAReplayOrAChangedOrHiddenQuestion() {
        val frame = directed(ProofRules(), buildJsonObject {})
        val key = assertNotNull(frame.clueScope())
        val inactive = frame.view.raw.copy(pending = Pending())
        assertTrue(frame.copy(view = RevealedWorld(inactive, SECOND, fixture.second)).clueScope() != key)
        assertTrue(frame.copy(committedInputs = frame.committedInputs.inc()).clueScope() != key)
        assertTrue(frame.copy(playback = frame.playback.inc()).clueScope() != key)
        assertNull(frame.copy(director = frame.director.copy(locked = true)).clueScope())
        assertNull(frame.copy(view = RevealedWorld(frame.view.raw, FIRST, fixture.second)).clueScope())
    }

    private fun directed(
        rules: ProofRules,
        fields: JsonObject,
        tried: Boolean = false,
    ): SessionState {
        val base = frame(SECOND)
        val ask = OptionDef("Show", pins = listOf(pin))
        val prompt = InteractionDef(Presentation.PROOF, null, Resolution.COMMIT, "?", null, listOf(ask))
        val pack =
            EpisodePack(
                fixture.second.header,
                listOf(Op.Ask(INDEX)),
                listOf(prompt),
                pins = fixture.second.pins,
                direction = mapOf("choice.$INDEX" to fields),
            )
        val sent = if (tried) persistentListOf(PinId("earlier")) else persistentListOf()
        val idle = base.director.copy(locked = false, mode = DirectorMode.IDLE)
        val attempt =
            Attempt(pins = sent, anchor = ProofAnchor(thread, FIRST, sender), presentation = Presentation.PROOF)
        val pending = Pending(interaction = INDEX, attempts = persistentMapOf(INDEX to attempt))
        val world = base.view.raw.copy(pending = pending, proof = rules)
        return base.copy(director = idle, view = RevealedWorld(world, SECOND, pack))
    }

    private fun frame(through: Int): SessionState {
        val (title, pack) = fixture
        val base = World.start(title, pack)
        val attempt = Attempt(pins = persistentListOf(pin), anchor = ProofAnchor(thread, FIRST, sender))
        val history = base.inventory.grant(pin, SECOND).use(pin, INDEX, ChoiceResult.PARTIAL, base.episode.episode)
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
        const val THIRD = 3
        const val FOURTH = 4
        const val MIDNIGHT = 0L
        const val WAIT_MS = 1_000L
        const val INDEX = 0
        const val FIRST = 1
        const val SECOND = 2
        const val LIMIT = 60
    }
}
