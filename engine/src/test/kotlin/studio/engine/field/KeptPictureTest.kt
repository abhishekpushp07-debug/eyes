package studio.engine.field

import studio.engine.MemoryFileSpace
import studio.engine.SaveRig
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.query.KeptThings
import studio.engine.query.heldThings
import studio.engine.query.papers
import studio.engine.query.selectors
import studio.engine.query.visiblePins
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.story.Order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The small title of Phase 65 from the watch to the last question. What he photographed himself he lays before Ulme. */
@Suppress("MagicNumber") // Frames of the watch.
class KeptPictureTest {
    private val store = AtomicStore(MemoryFileSpace())
    private val umbrella = 980
    private val face = 1_500
    private val walk = orderOf("stalls" to "river.far", "stop" to "back.far")

    private fun rig() = SaveRig(store, TitleId("p65"))

    /** He opens whatever asks for him, until the story waits. */
    private fun SaveRig.settle(session: TitleSession) {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val director = session.state.value.director
            val here = director.notices.lastOrNull()
            when {
                // The last lock of an evening stays shut.
                director.mode == DirectorMode.ENDED -> return
                director.locked -> session.intent(Intent.Unlock(here))
                director.mode == DirectorMode.WAITING_FOCUS -> session.intent(Intent.Focus(assertNotNull(here).context))
                else -> return
            }
        }
        error("The story never came to a rest")
    }

    private fun SaveRig.playing(): TitleSession {
        val session = open()
        session.setTimePolicy(TimePolicy.Untimed)
        session.intent(Intent.SetPace(Pace.INSTANT))
        settle(session)
        return session
    }

    private fun SaveRig.play(
        session: TitleSession,
        input: Input,
    ) {
        session.intent(Intent.Play(input))
        settle(session)
        assertNull(session.state.value.lastRejection, "$input")
    }

    private fun SaveRig.give(
        session: TitleSession,
        order: Order,
    ) = play(session, Input.Submit(assertNotNull(session.state.value.interaction).index, order.target()))

    private fun kept(vararg frames: Int) = orderOf(*frames.map { "yard-gate" to "$it" }.toTypedArray())

    private fun TitleSession.saved(): PlayerPin =
        state.value
            .visiblePins()
            .saved
            .single()

    @Test
    fun `his best picture outlives the app says where and when and convinces somebody later`() {
        var pin: PlayerPin? = null
        rig().use { rig ->
            val session = rig.playing()
            assertTrue(
                session.state.value
                    .visiblePins()
                    .saved
                    .isEmpty(),
            )
            rig.give(session, kept(300, umbrella, face))
            pin = session.saved()
            val frame = session.state.value
            assertTrue(frame.papers().isEmpty(), "the line of Moss is not what he saved")
            val pack = assertNotNull(frame.view.pack)
            assertTrue(KeptThings(session, frame, pack, all = false).messages.isEmpty())
            rig.close(session)
        }
        rig().use { rig ->
            val session = rig.playing()
            val saved = session.saved()
            assertEquals(pin, saved)
            assertEquals(ThreadId("moss") to Moment(AssetId("yard-gate"), face), saved.thread to saved.part)
            val key = Input.Present(ASKED, saved).pin
            assertEquals("Yard gate · 19:09", session.selectors.pinOrigin(key)?.label)
            assertEquals("Yard gate · 19:09 · $SHINES", session.state.value.heldThings()[key])
            assertEquals(SHINES, assertIs<Body.Media>(session.held(saved)).caption)

            rig.give(session, walk)
            rig.give(session, orderOf())
            assertEquals(ASKED, session.state.value.interaction?.index)
            rig.play(session, Input.Present(ASKED, saved))
            assertEquals(FACE, session.world.pending.attempt(ASKED).settled)
            assertEquals(FOUR, session.journal.inputs.size, "the picture was no input of its own")
        }
    }

    /** The line it lies at is another thing. He may keep that too, and then each of them says its own words. */
    @Test
    fun `the message under his picture is another paper than the picture`() {
        rig().use { rig ->
            val session = rig.playing()
            rig.give(session, kept(face))
            val picture = session.saved()
            val rows = assertNotNull(session.world.threads[picture.thread]).items
            val row = assertIs<Item.Bubble>(rows.single { it.seq == picture.seq })
            val said = assertIs<Body.Text>(row.body).text
            assertTrue(said.isNotBlank())
            rig.play(session, Input.SavePin(picture.thread, picture.seq))
            val frame = session.state.value
            assertEquals(1, frame.papers().count { said in it.name }, "${frame.papers()}")
            assertEquals(1, frame.papers().size, "the picture is no message")
            val held = frame.heldThings()
            assertEquals(2, held.size, "$held")
            assertEquals("Yard gate · 19:09 · $SHINES", held[Input.Present(ASKED, picture).pin])
            assertEquals(1, held.values.count { said in it }, "$held")
        }
    }

    @Test
    fun `an umbrella convinces nobody and the way without a picture stays open`() {
        rig().use { rig ->
            val session = rig.playing()
            rig.give(session, kept(umbrella, 300))
            val saved = session.saved()
            assertEquals("Yard gate · 19:08", session.selectors.pinOrigin(Input.Present(ASKED, saved).pin)?.label)
            rig.give(session, walk)
            rig.give(session, orderOf())
            rig.play(session, Input.Present(ASKED, saved))
            assertNull(session.world.pending.attempt(ASKED).settled)
            rig.play(session, Input.Present(ASKED, PinId("P02")))
            assertEquals(SCRAP, session.world.pending.attempt(ASKED).settled)
        }
    }

    @Test
    fun `an empty roll brings nothing back`() {
        rig().use { rig ->
            val session = rig.playing()
            rig.give(session, orderOf())
            assertTrue(session.world.inventory.playerPins.isEmpty())
        }
    }

    private fun TitleSession.held(pin: PlayerPin): Body? = (selectors.kept(pin) as? Item.Bubble)?.body

    private companion object {
        const val SHINES = "He closes the umbrella to find the lock. The lamp shines on his face."
        const val LIMIT = 256
        const val ASKED = 3
        const val FACE = 0
        const val SCRAP = 1
        const val FOUR = 4
    }
}
