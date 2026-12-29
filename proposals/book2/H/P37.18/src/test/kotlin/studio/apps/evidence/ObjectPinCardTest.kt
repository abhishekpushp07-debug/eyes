package studio.apps.evidence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.evidence.card.ObjectPinCard
import studio.apps.evidence.card.ObjectPinCard.Origin
import studio.apps.evidence.card.ObjectPinCard.State
import studio.media.image.PreviewFirst
import studio.script.compiler.assets.MicroPreview

internal class ObjectPinCardTest : ObjectPinCard.SharedHost {
    override var canTurn = true
    private val first = Origin("p", "z", "z2")
    private var ready = setOf(first, first.copy(pin = "q"))
    override val availableOrigins: Set<Origin>
        get() {
            check(canTurn) { "Disabled cards need no item lookup" }
            return ready
        }
    private var viewerStarts = true
    private var duringStart: () -> Unit = {}
    private val details = mutableListOf<Origin>()
    private val viewers = mutableListOf<Origin>()
    private val stills = mutableListOf<Origin>()
    private lateinit var tapView: () -> Unit

    override fun detail(origin: Origin, view: () -> Unit) {
        details.add(origin)
        tapView = view
    }

    override fun tryViewer(origin: Origin): Boolean {
        viewers.add(origin)
        duringStart()
        return viewerStarts
    }

    override fun stills(origin: Origin) {
        stills.add(origin)
    }

    private val requests = mutableListOf<String>()
    private val images = PreviewFirst<String>(MicroPreview::decode)
    private val preview = MicroPreview.encode(intArrayOf(0x336699ff), 1, 1)
    private val cards = ObjectPinCard({ id ->
        requests.add(id)
        if (id == "missing") null else images.bind(id, 320, 160, preview)
    }, this)
    private val states = listOf(State("z", listOf("z2", "z1")), State("a", listOf("a1", "a2")))

    @Test
    fun fortyPinsUseOnlyTheirFirstBoundStillAndNeverStartAViewer() {
        ready = (0 until 40).map { Origin("p$it", "z", "s$it") }.toSet()
        val list = List(40) { i ->
            cards.bind("p$i", listOf(State("z", listOf("s$i", "other")), states.last()))!!
        }
        list.forEachIndexed { i, card ->
            val frame = card.slot.frame(0)
            assertEquals("s$i", frame.assetId)
            assertEquals(320, frame.width)
            assertEquals(160, frame.height)
            assertEquals(0x336699ff, frame.preview!![0])
            assertNull(frame.image)
            assertTrue(card.showTurnGlyph)
        }
        assertEquals(List(40) { "s$it" }, requests)
        assertTrue(details.isEmpty() && viewers.isEmpty() && stills.isEmpty())
    }

    @Test
    fun detailPrecedesViewAndPreservesOriginAcrossListReuse() {
        val angles = mutableListOf("z2", "z1")
        val card = cards.bind("p", listOf(State("z", angles)) + states.last())!!
        angles.reverse()
        card.open()
        assertEquals(listOf(first), details)
        assertTrue(viewers.isEmpty() && stills.isEmpty())
        cards.bind("next", states.reversed())
        tapView()
        assertEquals(listOf(first), viewers)
        assertTrue(stills.isEmpty())
    }

    @Test
    fun disabledOrUnavailableOpensStillsWithoutAGlyphEvenIfCapabilityReturns() {
        canTurn = false
        val card = cards.bind("p", states)!!
        assertFalse(card.showTurnGlyph)
        canTurn = true
        card.open()
        assertEquals(listOf(first), details)
        assertTrue(stills.isEmpty())
        tapView()
        assertEquals(listOf(first), stills)
        assertTrue(viewers.isEmpty())
        assertTrue(cards.bind("p", states)!!.showTurnGlyph)
    }

    @Test
    fun lossAtDetailSuppressesGlyphAndViewer() {
        val card = cards.bind("p", states)!!
        card.open()
        canTurn = false
        assertFalse(card.showTurnGlyph)
        tapView()
        assertTrue(viewers.isEmpty())
        assertEquals(listOf(first), stills)
    }

    @Test
    fun sharedListChecksEachPinEvenWhenTheOpeningStillIsTheSame() {
        ready -= first
        val missing = cards.bind("p", states)!!
        val other = cards.bind("q", states)!!
        assertFalse(missing.showTurnGlyph)
        assertTrue(other.showTurnGlyph)
        ready += first
        missing.open()
        tapView()
        assertEquals(listOf(first), stills)
        assertTrue(viewers.isEmpty())
        assertTrue(cards.bind("p", states)!!.showTurnGlyph)
    }

    @Test
    fun itemLostAfterOpeningDetailFallsBackToItsOwnStill() {
        val card = cards.bind("p", states)!!
        val other = cards.bind("q", states)!!
        card.open()
        ready -= first
        assertFalse(card.showTurnGlyph)
        assertTrue(other.showTurnGlyph)
        tapView()
        assertEquals(listOf(first), details)
        assertEquals(listOf(first), stills)
        assertTrue(viewers.isEmpty())
    }

    @Test
    fun samePinMustMatchTheOpeningStateAndStillIncludingTheDefaultState() {
        val legacy = first.copy(state = null)
        ready = setOf(legacy, first.copy(still = "z1"), first.copy(state = "a"))
        val missing = cards.bind(first.pin, states)!!
        val available = cards.bind(first.pin, listOf(State(null, listOf(first.still))))!!
        assertFalse(missing.showTurnGlyph)
        assertTrue(available.showTurnGlyph)
        missing.open()
        tapView()
        available.open()
        tapView()
        assertEquals(listOf(first, legacy), details)
        assertEquals(listOf(first), stills)
        assertEquals(listOf(legacy), viewers)
    }

    @Test
    fun emptyInventoryAtDetailKeepsThatOpeningInStillsEvenAfterRefresh() {
        val card = cards.bind("p", states)!!
        assertTrue(card.showTurnGlyph)
        ready = emptySet()
        card.open()
        ready = setOf(first)
        tapView()
        assertEquals(listOf(first), stills)
        assertTrue(viewers.isEmpty())
        cards.bind("p", states)!!.open()
        tapView()
        assertEquals(listOf(first), viewers)
    }

    @Test
    fun failedStartReturnsToTheExactStill() {
        viewerStarts = false
        cards.bind("p", states)!!.open()
        duringStart = tapView
        tapView()
        tapView()
        assertEquals(listOf(first), viewers)
        assertEquals(listOf(first), stills)
    }

    @Test
    fun reopeningTheSamePinRetiresOnlyTheEarlierAction() {
        val card = cards.bind("p", states)!!
        card.open()
        val stale = tapView
        card.open()
        stale()
        assertTrue(viewers.isEmpty() && stills.isEmpty())
        tapView()
        tapView()
        assertEquals(listOf(first), viewers)
        assertTrue(stills.isEmpty())
    }

    @Test
    fun dismissBeforeViewCancelsEvenTheStillsRoute() {
        canTurn = false
        val card = cards.bind("p", states)!!
        card.open()
        cards.dismissDetail()
        tapView()
        assertTrue(viewers.isEmpty() && stills.isEmpty())
        card.open()
        tapView()
        assertEquals(listOf(first), stills)
    }

    @Test
    fun replacedPackCannotOpenAnOldCardOrActionEvenWithIdenticalIds() {
        val old = cards.bind("p", states)!!
        old.open()
        val stale = tapView
        cards.replacePack()
        stale()
        assertFalse(old.showTurnGlyph)
        val fresh = cards.bind("p", states)!!
        fresh.open()
        val active = tapView
        old.open()
        stale()
        assertEquals(listOf(first, first), details)
        assertTrue(viewers.isEmpty() && stills.isEmpty())
        active()
        assertEquals(listOf(first), viewers)
    }

    @Test
    fun failureWhileSwitchingPinsCannotCoverTheNewDetailWithOldStills() {
        val next = cards.bind("q", states)!!
        cards.bind("p", states)!!.open()
        viewerStarts = false
        duringStart = { next.open() }
        tapView()
        assertTrue(stills.isEmpty())
        assertEquals(listOf(first, first.copy(pin = "q")), details)
        canTurn = false
        tapView()
        assertEquals(listOf(first), viewers)
        assertEquals(listOf(first.copy(pin = "q")), stills)
    }

    @Test
    fun defaultStateAndBrokenImageRemainNavigableInStillsMode() {
        canTurn = false
        val card = cards.bind("p", listOf(State(null, listOf("one", "two"))))!!
        card.slot.complete(null, 1)
        val frame = card.slot.frame(2)
        assertTrue(frame.broken)
        assertEquals(0x336699ff, frame.preview!![0])
        card.open()
        tapView()
        assertEquals(listOf(Origin("p", null, "one")), stills)
        assertTrue(viewers.isEmpty())
    }

    @Test
    fun missingFirstEntryNeverBorrowsADifferentStateOrAngle() {
        assertNull(cards.bind(" ", states))
        assertNull(cards.bind("p", emptyList()))
        for (bad in listOf(State(" ", listOf("s")), State("z", emptyList()), State("z", listOf("", "s")))) {
            assertNull(cards.bind("p", listOf(bad) + states))
        }
        assertTrue(requests.isEmpty())
        assertNull(cards.bind("p", listOf(State("z", listOf("missing", "s"))) + states))
        assertEquals(listOf("missing"), requests)
        assertTrue(details.isEmpty() && viewers.isEmpty() && stills.isEmpty())
    }
}
