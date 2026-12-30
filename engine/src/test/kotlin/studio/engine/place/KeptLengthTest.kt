package studio.engine.place

import kotlinx.collections.immutable.toPersistentList
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A length he has kept lies in his save until he lets it go, and the story never hears of it. */
internal class KeptLengthTest {
    private val cell = PlaceSample.cell
    private val gap = checkNotNull(Places.evidence(cell, "gap-left", "gap-right"))
    private val box = checkNotNull(Places.evidence(cell, "box-right", "box-left"))
    private val wide = checkNotNull(Places.evidence(cell, "gap-left", "box-right"))
    private val sack = Target.Hotspot(cell.id, "sack")

    private inner class Phone(
        private val rig: SaveRig,
        val session: TitleSession,
    ) {
        val room get() = Places.held(session.state.value).singleOrNull()
        val lengths get() = room?.let { Places.lengths(session.state.value, it) }.orEmpty()

        fun tell(vararg intents: Intent) {
            intents.forEach(session::intent)
            rig.time.advanceUntilIdle()
        }

        fun keep(names: List<PinId>): List<PinId> {
            for (name in names) tell(Intent.KeepLength(name, kept = true))
            return lengths
        }

        fun drop(name: PinId): List<PinId> {
            tell(Intent.KeepLength(name, kept = false))
            return lengths
        }

        /** The one step before he is given the room. */
        fun enter() = tell(Intent.Play(Input.Choose(STEP, STEP)))
    }

    /** The app from its start until the phone goes dark in his pocket: nothing closes it, and only [store] goes on. */
    private fun app(
        store: AtomicStore,
        room: PlaceRef = cell,
        play: Phone.() -> Unit,
    ) {
        val (title, episode) = PlaceSample.episode(PlaceSample.ask(sack), room)
        val pack = episode.withHashes()
        SaveRig(store, source = SamplePacks { _, _ -> title to pack }).use { rig ->
            Phone(rig, rig.open()).run {
                tell(Intent.SetPace(Pace.INSTANT), Intent.Unlock())
                play()
            }
        }
    }

    @Test
    fun aLengthOutlivesThePhoneThatWentDarkUntilHeLetsItGo() {
        val store = AtomicStore(MemoryFileSpace())
        app(store) { enter() }
        app(store) {
            assertEquals(emptyList(), lengths, "a save from before he kept one")
            assertEquals(listOf(box, gap), keep(listOf(box, gap, box)), "once each, as he kept them")
        }
        app(store) {
            assertEquals(listOf(box, gap), lengths)
            assertNull(session.state.value.notice, "the save itself is whole")
            assertEquals(BOX_WIDTH, Places.kept(cell, lengths.first())?.centimetres)
            assertEquals(listOf(gap), drop(box))
        }
        app(store) { assertEquals(listOf(gap), lengths, "what he has let go stays away") }
    }

    @Test
    fun heKeepsOnlyWhatTheTapeReadsInARoomThatHeHolds() =
        app(AtomicStore(MemoryFileSpace())) {
            fun saved() = session.state.value.viewState.player.kept
            keep(listOf(gap))
            assertEquals(emptyList<Target>(), saved(), "nobody gave him the room yet")
            enter()
            val strange =
                listOf("tape:cell:gap-left:nothing", "tape:yard:gap-left:gap-right", "tape:cell:sack:box", "P05")
            keep(strange.map(::PinId))
            keep(listOf(PinId("tape:cell:gap-right:gap-left")))
            assertEquals(emptyList<Target>(), saved(), "one length has one name")
            assertEquals(listOf(gap), keep(listOf(gap)))
        }

    /** The same evening twice, once with two lengths: one journal, one world, and the question is given in the same second. */
    @Test
    fun theStoryNeverHearsOfIt() {
        fun evening(names: List<PinId>): Pair<Any, String> {
            var end: Pair<Any, String>? = null
            app(AtomicStore(MemoryFileSpace())) {
                enter()
                val seen = session.state.value
                for (name in names) session.intent(Intent.KeepLength(name, kept = true))
                var given = false
                session.playFrom(seen, Input.Submit(ASKED, sack)) { accepted, _ -> given = accepted }
                tell()
                assertTrue(given, "${session.state.value.lastRejection}")
                assertEquals(names, lengths)
                end = session.journal.inputs to WorldHash.of(session.world)
            }
            return checkNotNull(end)
        }
        assertEquals(evening(emptyList()), evening(listOf(gap, box)))
    }

    @Test
    fun whatAnUpdateTookOutIsLeftOutAndBreaksNothing() {
        val store = AtomicStore(MemoryFileSpace())
        app(store) {
            enter()
            keep(listOf(gap, box))
        }
        app(store, cell.without("gap-left")) {
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertEquals(listOf(box), lengths, "a point is gone")
        }
        app(store, PlaceRef(AssetId("yard"), cell.label, cell.floors, cell.stands, cell.things)) {
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertEquals(emptyList(), lengths, "the room is gone")
            val name = checkNotNull(Places.evidence(checkNotNull(room), "box-left", "box-right"))
            assertEquals(listOf(name), keep(listOf(name)), "he goes on measuring")
        }
    }

    private fun PlaceRef.without(point: String): PlaceRef {
        val stands =
            stands.map { stand ->
                val still = checkNotNull(stand.pictures).still
                stand.copy(pictures = StandPictures(StandPicture(still.asset, still.regions.filter { it.id != point })))
            }
        return PlaceRef(id, label, floors, stands, RoomThings(things.spots, things.tape.filter { it.id != point }))
    }

    @Test
    fun atTheLimitNothingMoreIsKeptAndLettingGoWorks() {
        val store = AtomicStore(MemoryFileSpace())
        app(store) {
            enter()
            keep(listOf(gap))
        }
        val file = assertNotNull(store.load().getOrNull())
        val player = file.view.player
        val others = List(PLAYER_PIN_LIMIT - TWO) { Target.Hotspot(AssetId("yard"), "$it") }
        val almost = player.copy(kept = (player.kept + others).toPersistentList())
        assertNotNull(store.save(file.copy(view = ViewState(almost))).getOrNull())
        app(store) {
            assertEquals(listOf(gap, box), keep(listOf(box, wide)), "there is no place for a third")
            assertEquals(listOf(box), drop(gap))
            assertEquals(listOf(box, wide), keep(listOf(wide)))
        }
    }

    private companion object {
        const val STEP = 0
        const val ASKED = 1
        const val TWO = 2
        const val BOX_WIDTH = 120
    }
}
