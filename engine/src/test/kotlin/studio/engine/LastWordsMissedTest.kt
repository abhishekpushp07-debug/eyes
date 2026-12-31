package studio.engine

import studio.engine.director.Recap
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Ways to miss the last words of an evening although they had their time: it ran while he could not see them. */
internal class LastWordsMissedTest {
    private val fixture = sample()
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val friend = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    private val me = title.cast.contacts.first { it.kind == ContactKind.ME }
    private val said = Op.Say(friend.id, Body.Text("x".repeat(LONG)))
    private val mine = Op.Say(me.id, Body.Text("y".repeat(SHORT)))

    private fun evening(vararg last: Op): EpisodePack =
        EpisodePack(fixture.second.header, listOf(Op.Enter(chat), *last, Op.Lock("End", true))).withHashes()

    private fun VirtualDirector<*, *>.passes(done: () -> Boolean) {
        repeat(MINUTE) {
            if (done()) return
            advance(TICK)
        }
        error("The evening stands still")
    }

    private fun VirtualDirector<*, *>.untilTheLock(session: TitleSession): Long {
        val from = nowMs
        passes { session.state.value.director.ending != null }
        return nowMs - from
    }

    /** The evening up to its last row, half a second after it came. */
    private fun lastSeconds(
        pack: EpisodePack = evening(said),
        check: SaveRig.(TitleSession) -> Unit,
    ) = SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
        val session = rig.open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(chat))
        rig.time.advance(NOW)
        rig.time.passes { session.state.value.view.ended }
        rig.time.advance(HALF)
        rig.check(session)
    }

    /** A picture lies over the whole phone, or a paper. The last words came behind it, and after the evening nobody finds them. */
    @Test
    fun behindAPictureTheyWaitForHim() =
        lastSeconds { session ->
            session.intent(Intent.Covered(on = true))
            time.advance(NIGHT)
            assertNull(session.state.value.director.ending, "The evening ended behind the picture")
            session.intent(Intent.Covered(on = false))
            time.advance(NOW)
            assertEquals(WHOLE, time.untilTheLock(session))
        }

    /** He comes back after hours, and first a page tells him what has happened. */
    @Test
    fun behindThePageOfAReturnTheyWaitForHim() =
        lastSeconds { session ->
            session.intent(Intent.Pause)
            time.advance(Recap.RETURN_AFTER_MS.inc())
            session.intent(Intent.Resume)
            time.advance(NOW)
            assertEquals(true, assertNotNull(session.state.value.director.recap).page)
            time.advance(NIGHT)
            assertNull(session.state.value.director.ending, "The evening ended behind the page")
            session.intent(Intent.DismissRecap(session.state.value.playback))
            time.advance(NOW)
            assertEquals(WHOLE, time.untilTheLock(session))
        }

    /** Somebody rang, and he looks at the chat again after some minutes. */
    @Test
    fun afterAnotherAppTheyHaveTheirWholeTime() =
        lastSeconds { session ->
            time.advance(WHOLE - HALF - TICK)
            session.intent(Intent.Pause)
            time.advance(NIGHT)
            session.intent(Intent.Resume)
            time.advance(NOW)
            assertEquals(WHOLE, time.untilTheLock(session))
        }

    /** A voice reads them to him. It begins anew too, and needs twice as long as before. */
    @Test
    fun whoeverHearsThemHasTwiceTheTimeAfterThePictureToo() =
        lastSeconds { session ->
            session.intent(Intent.ReadOn(slowly = true))
            session.intent(Intent.Covered(on = true))
            time.advance(NIGHT)
            session.intent(Intent.Covered(on = false))
            time.advance(NOW)
            assertEquals(WHOLE + WHOLE, time.untilTheLock(session))
        }

    /** The app is gone half a second after they came. When he is back they are new to his eyes. */
    @Test
    fun afterAnAppThatWasEndedAtOnceTheyHaveTheirWholeTime() =
        lastSeconds { session ->
            session.intent(Intent.Pause)
            time.advance(NOW)
            close(session)
            assertEquals(WHOLE, time.untilTheLock(open()))
        }

    /** His own line went by itself. He has done nothing, so he may still read what stands above it. */
    @Test
    fun aLineThatWentByItselfDoesNotEndTheReading() =
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            source =
                SamplePacks {
                    _,
                    _,
                    ->
                    title to evening(said, mine)
                },
        ).use { rig ->
            val session = rig.open()
            session.setAutoSend(true)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advance(NOW)
            rig.time.passes { session.state.value.director.revealed == ONE }
            val from = rig.time.nowMs
            rig.time.untilTheLock(session)
            val stayed = rig.time.nowMs - from
            assertEquals(true, stayed >= WHOLE, "They stayed $stayed ms and need $WHOLE")
            assertEquals(listOf<Input>(Input.Send), session.journal.inputs.toList())
        }

    private companion object {
        const val SHORT = 24
        const val LONG = 240
        const val ONE = 1
        const val NOW = 0L
        const val TICK = 10L
        const val HALF = 500L
        const val MINUTE = 6_000
        const val NIGHT = 60_000L

        /** 240 letters at 24 in a second, and half as long again. */
        const val WHOLE = 15_000L
    }
}
