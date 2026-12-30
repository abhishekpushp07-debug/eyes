package studio.engine.edit

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.Selectors
import studio.engine.query.heldThings
import studio.engine.query.mediaPreview
import studio.engine.query.sameTimeline
import studio.engine.query.timeline
import studio.engine.query.unreadCount
import studio.engine.search.Query
import studio.engine.search.RevealedSearch
import studio.engine.session.SessionState
import studio.engine.vm.evidenceId
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.Lexicons
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What everybody who reads a chat gets, before and after its last message was changed. */
@Suppress("MagicNumber")
internal class EditedRowsTest {
    @Suppress("LongParameterList")
    private data class Read(
        val rows: List<String>,
        val inTheList: String,
        val found: List<String>,
        val kept: List<String>,
        val unread: Int,
        val minute: StoryInstant?,
    )

    private var search = RevealedSearch.empty()

    private suspend fun SessionState.read(): Read {
        val selectors = Selectors(MutableStateFlow(this))
        val row = selectors.threadRows.first().single { it.id == well }
        search = search.update(view, setOf(open, OpContext.InThread(yard)))
        return Read(
            timeline(open).items.words(),
            row.preview,
            listOf("lamp", "rope", "nobody", "gate").filter { search.query(Query(it)).isNotEmpty() },
            listOfNotNull(selectors.kept(PlayerPin(well, 2, 1))).words(),
            unreadCount(well),
            row.at,
        )
    }

    @Test
    fun sixReadersHaveTheLastWordsAndThePinHasTheFirst() =
        runTest {
            val night = Night(evening)
            val lamp = listOf("Bring the lamp")
            val first = Read(listOf("The gate is open") + lamp, lamp[0], listOf("lamp", "gate"), lamp, 2, dusk + 1)
            assertEquals(first, night.at(2).read())
            for ((seq, words) in mapOf(3 to "Bring the rope", 4 to "Bring the rope", 5 to "Bring nobody")) {
                val rows = listOf("The gate is open", words)
                val now = first.copy(rows, words, listOf(words.substringAfterLast(' '), "gate"))
                assertEquals(now, night.at(seq).read(), "after line $seq")
            }
        }

    @Test
    fun aLineThatOnlyBringsNewWordsIsStillNewToTheOpenThread() {
        val night = Night(evening)
        val moments = (2..5).map(night::at)
        val changes = moments.zipWithNext { old, next -> !sameTimeline(old.timeline(open), next.timeline(open)) }
        assertEquals(listOf(true, false, true), changes)
        val minutes = moments.map<_, Map<Int, StoryInstant?>> { it.view.editedAt(open) }
        assertEquals(listOf(emptyMap(), mapOf(2 to dusk + 2), mapOf(2 to dusk + 2), mapOf(2 to dusk + 4)), minutes)
        // Nobody left the thread between the message and its new words.
        assertEquals(listOf(true, true, false), moments.take(3).map { it.timeline(open).items.unbrokenFrom(1) })
    }

    @Test
    fun oneTextIsOneObjectForAsLongAsThePlaybackLasts() {
        val night = Night(evening)
        val (first, second, third) = (3..5).map { night.at(it).view.worded(open)[1] }
        assertSame(first, second)
        assertEquals(listOf("Bring the rope", "Bring nobody"), listOf(second, third).words())
        val again = Night(evening).at(3).view.worded(open)[1]
        assertEquals(first, again)
        assertNotSame(first, again)
    }

    @Test
    fun aPinOnAnEditHoldsTheMessageAsThatEditLeftIt() {
        val state = Night(evening).at()
        assertEquals(listOf(2, 3, 5), state.view.sources(open, 2))
        assertEquals(listOf(1), state.view.sources(open, 1))
        assertEquals(Item.Bubble(3, dusk + 2, ann.id, Body.Text("Bring the rope")), state.kept(3))
        assertEquals(Item.Bubble(5, dusk + 4, ann.id, Body.Text("Bring nobody")), state.kept(5))
        assertEquals("Bring the lamp", listOfNotNull(state.kept(2)).words().single())
        assertNull(state.kept(PlayerPin(well, 2, 2)))
        assertNull(Night(evening).at(2).kept(3))
    }

    /** On a call he holds up what he kept, also when he kept a message that was changed before. */
    @Test
    fun whatHeCanHoldUpHasTheWordsHeTook() {
        val pins = listOf(2, 3, 5).map { PlayerPin(well, it, 1) }
        val held = Night(evening).run { at(world.seq, *pins.toTypedArray()) }.heldThings()
        val words = listOf("Bring the lamp", "Bring the rope", "Bring nobody")
        assertEquals(pins.map { it.evidenceId }.zip(words).toMap(), held.toMap())
    }

    /** The story gave him the very message that he kept himself. On a call it is one thing, and a word of it is another. */
    @Test
    fun whatTheStoryGaveHimTooIsOneThing() {
        val note = PinId("NOTE")
        val source = """message($well, ${dusk.clock}, "The gate")"""
        val pack =
            EpisodePack(
                evening.header,
                evening.ops.take(2) + Op.Grant(note) + evening.ops.last(),
                pins = listOf(PinDef(note, "A gate", "")),
                direction = mapOf("pin.2" to JsonObject(mapOf("source" to JsonPrimitive(source)))),
            )
        val own = PlayerPin(well, 1, 1)
        val word = own.copy(part = Target.Message(well, "gate"))
        val held = Night(pack).run { at(world.seq, own, word) }.heldThings()
        assertEquals(mapOf(note to "A gate", word.evidenceId to "The gate is open"), held.toMap())
    }

    /** Where the board and the picker go from a pin on line [seq], and the picture they show with it. */
    private fun Night.origin(seq: Int): Pair<Int?, String?> {
        val pin = PlayerPin(well, seq, 1)
        val origin = Selectors(MutableStateFlow(at(world.seq, pin))).pinOrigin(pin.evidenceId)
        return origin?.seq to origin?.image?.id
    }

    @Test
    fun aPinOnAnEditLeadsToTheMessageItChanged() {
        val night = Night(evening)
        val view = night.at().view
        assertEquals(
            listOf(1, 2, 2, null, 2, null),
            (1..6).map { view.messageBehind(open, it) },
            "line 4 is another chat",
        )
        assertEquals(listOf(1, 2, 2, 2), listOf(1, 2, 3, 5).map { night.origin(it).first })
        assertNull(night.at(4).view.messageBehind(open, 5), "not revealed")
    }

    @Test
    fun whatWasTakenDownLeavesItsPlaceAndIsNotFound() {
        val lamp = AssetRef("lamp", "image", placeholder = false)
        val photo = Body.Media("photo", caption = "Bring the lamp", assets = listOf(AssetId(lamp.id)))
        val ops = evening.ops.take(2) + Op.Say(ann.id, photo, dusk + 1) + Op.Sys(SysEvent(Edit.DELETED), dusk + 4)
        val night = Night(episode(1, ops, Edit(line(3), line(2))).withAssets(false, listOf(lamp)))
        assertEquals(listOf(2 to lamp.id, 2 to null), listOf(2, 3).map { night.origin(it) }, "the line has no picture")
        val previews =
            listOf(2, 3).map { seq ->
                val state = night.at(seq)
                val picture = state.view.items(open)[1]
                assertEquals(picture, state.kept(2))
                assertEquals(2, state.unreadCount(well))
                search = search.update(state.view, setOf(open))
                search.query(Query("lamp")).size to state.view.mediaPreview(well, picture, Lexicons.defaults)?.text
            }
        assertEquals(listOf(1 to "Photo — Bring the lamp", 0 to null), previews)
        val now = night.at()
        assertEquals(Item.Deleted(2, dusk + 1, ann.id), now.timeline(open).items.last())
        assertTrue(now.view.editedAt(open).isEmpty())
    }

    @Test
    fun anEditOfALineThePlayerNeverSawChangesNothingElse() {
        val seen = FlagExpr(listOf(FlagExpr.Term(FlagId("SEEN"), negated = false)))
        val ops =
            listOf(
                Op.Enter(open),
                Op.JumpUnless(seen, 3),
                Op.Say(ann.id, Body.Text("Behind the wall"), dusk),
                Op.Say(ann.id, Body.Text("The gate is open"), dusk),
                edited(ann, "Under the wall", 1),
            )
        val state = Night(episode(1, ops, Edit(line(4), line(2)))).at()
        assertEquals(listOf("The gate is open", "(Under the wall)"), state.timeline(open).items.words())
        assertTrue(state.view.editedAt(open).isEmpty())
        assertNull(state.view.messageBehind(open, 2))
        search = search.update(state.view, setOf(open))
        assertEquals(listOf(0, 1), listOf("wall", "gate").map { search.query(Query(it)).size })
    }
}
