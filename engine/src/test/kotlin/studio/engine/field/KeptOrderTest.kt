package studio.engine.field

import studio.engine.EngineFixture
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.query.Field
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.WorldHash
import studio.engine.vm.given
import studio.engine.world.World
import studio.kernel.Outcome
import studio.script.model.ir.OpContext
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.Order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Between the plan and the end of the scene the order lies in the save, and nobody can look ahead or go back. */
class KeptOrderTest {
    private val raid = fieldFixture(FieldSamples.raid, FieldSamples.raidOrders)
    private val walk = fieldFixture(FieldSamples.walk, FieldSamples.walkOrders)
    private val watch = fieldFixture(FieldSamples.watch, FieldSamples.watchOrders)
    private val every =
        listOf(
            raid to FieldSamples.raidOrders,
            walk to FieldSamples.walkOrders,
            watch to FieldSamples.watchOrders,
        )

    private fun EngineFixture.rig() = SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> this })

    private val TitleSession.frame: SessionState get() = state.value

    private fun SaveRig.tell(
        session: TitleSession,
        intent: Intent,
    ) {
        session.intent(intent)
        time.advanceUntilIdle()
        assertNull(session.frame.lastRejection, "$intent")
    }

    private fun SaveRig.keep(
        session: TitleSession,
        order: Order,
        given: Boolean = false,
    ) = tell(session, Intent.KeepOrder(session.frame.playback, order, given))

    /** The clock of the question runs, and nobody touches anything until it has ended. */
    private fun SaveRig.runOut(session: TitleSession) {
        session.setTimePolicy(TimePolicy.Standard)
        time.advanceUntilIdle()
    }

    private fun SaveRig.playing(
        fixture: EngineFixture,
        policy: TimePolicy = TimePolicy.Standard,
    ): TitleSession {
        val session = open()
        session.setTimePolicy(policy)
        val thread =
            fixture.first.cast.threads
                .first()
        val here = listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(thread.id)))
        for (intent in here) tell(session, intent)
        return session
    }

    private fun Order.submitted() = Input.Submit(FieldSamples.QUESTION, target())

    /** The orders as they were given. What came of each one stands beside it in the journal. */
    private fun Iterable<Input>.given() =
        map { input ->
            input as Input.Submit
            assertNotNull(input.option)
            input.copy(option = null)
        }

    @Test
    fun `nobody learns what an order leads to before it is given`() {
        for ((fixture, orders) in every) {
            fixture.rig().use { rig ->
                val session = rig.playing(fixture)
                val elsewhere = ViewState.Ordering(FieldSamples.QUESTION.inc(), orders.first().target(), given = false)
                val other = session.frame.copy(viewState = ViewState(ViewState.Player(ordering = elsewhere)))
                assertNull(Field.run(other, orders.first()), "that order belongs to another question")
                assertEquals(orderOf(), Field.view(other)?.order)
                for (order in orders) assertNull(Field.run(session.frame, order), "nothing is kept")
                val last = orders.last()
                rig.keep(session, last)
                for (order in orders) assertNull(Field.run(session.frame, order), "it is only half finished")
                rig.keep(session, last, given = true)
                assertEquals(listOf(last), orders.filter { Field.run(session.frame, it) != null })
                assertTrue(session.journal.inputs.isEmpty(), "the story has not heard of it")
            }
        }
    }

    @Test
    fun `an order lives through a closed app and ends in the same world`() {
        for ((fixture, orders) in every) {
            for (order in orders) {
                val straight =
                    fixture.rig().use { rig ->
                        rig.playing(fixture).also { rig.tell(it, Intent.Play(order.submitted())) }.world
                    }
                fixture.rig().use { rig ->
                    val first = rig.playing(fixture)
                    rig.keep(first, order, given = true)
                    val run = assertNotNull(Field.run(first.frame, order))
                    rig.close(first)

                    val second = rig.playing(fixture)
                    assertEquals(order, assertNotNull(Field.view(second.frame)).order)
                    assertEquals(run, Field.run(second.frame, order))
                    rig.keep(second, orders.first { it != order }, given = true)
                    assertEquals(run, Field.run(second.frame, order), "there is no other plan once this one is given")
                    rig.tell(second, Intent.Play(order.submitted()))
                    assertNull(Field.run(second.frame, order), "the question is answered")
                    assertEquals(WorldHash.of(straight), WorldHash.of(second.world))
                    assertEquals(order.target(), second.world.given(fixture.second, FieldSamples.QUESTION))
                    rig.close(second)

                    val past = assertNotNull(rig.open().world.result)
                    val codes = ReplayCodes(fixture.first, fixture.second, past)
                    assertEquals(listOf(order.submitted()), codes.journalOrNull()?.inputs?.given())
                }
            }
        }
    }

    /** He puts the phone away in the middle of it, and the phone ends the app without a word. */
    @Test
    fun `what is half finished waits for him as he left it and is not given by that`() {
        for ((fixture, orders) in every) {
            val whole = orders.first()
            val half = if (fixture === walk) Order(whole.moves.take(ONE)) else orders.last()
            val store = AtomicStore(MemoryFileSpace())
            val packs = SamplePacks { _, _ -> fixture }
            val left =
                SaveRig(store, source = packs).use { rig ->
                    val session = rig.playing(fixture)
                    rig.keep(session, half)
                    assertNotNull(Field.view(session.frame))
                }
            assertEquals(half, left.order)
            SaveRig(store, source = packs).use { rig ->
                val session = rig.playing(fixture)
                assertEquals(left, Field.view(session.frame))
                assertNull(Field.run(session.frame, half), "nobody has given it")
                rig.keep(session, whole, given = true)
                assertEquals(true, Field.run(session.frame, whole)?.over, "he can still finish it")
            }
        }
    }

    /** The title is mended while he stands in the middle of a scene, and the phone starts anew. */
    private fun mended(
        before: FieldScene,
        order: Order,
        after: FieldScene,
        given: Boolean,
        play: SaveRig.(TitleSession) -> Unit,
    ) {
        var installed = fieldFixture(before, FieldSamples.raidOrders)
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> installed }).use { rig ->
            val first = rig.playing(installed)
            rig.keep(first, order, given)
            rig.close(first)
            installed = fieldFixture(after, FieldSamples.raidOrders)
            rig.play(rig.playing(installed))
        }
    }

    @Test
    fun `a mended letter in a call begins no evening again`() {
        val scene = FieldSamples.raid
        val calls = scene.calls.map { it.copy(line = it.line.replace("Stop", "Halt")) }
        val order = FieldSamples.raidOrders[ONE]
        mended(scene, order, scene.copy(calls = calls), given = true) { session ->
            assertEquals(order, Field.view(session.frame)?.order)
            val said = assertNotNull(Field.run(session.frame, order)).moments.flatMap { it.calls }.map { it.line }
            assertEquals(listOf("At the gate.", "Halt there!"), said)
            tell(session, Intent.Play(order.submitted()))
            assertEquals(ONE, session.journal.inputs.size)
        }
    }

    /** The gate is walled up in the new version. An order that nobody can play would hold him for ever. */
    @Test
    fun `an order that the mended scene does not know is laid anew`() {
        val scene = FieldSamples.raid
        val brief = scene.brief as FieldBrief.Raid
        val yard = orderOf("yard" to "two")
        val shut = brief.copy(doors = brief.doors - "gate", units = brief.units.map { it.copy(walk = it.walk - "gate") })
        for (given in listOf(false, true)) {
            mended(scene, FieldSamples.raidOrders[ONE], scene.copy(brief = shut), given) { session ->
                assertEquals(orderOf(), Field.view(session.frame)?.order)
                keep(session, yard)
                assertEquals(yard, Field.view(session.frame)?.order)
                keep(session, yard, given = true)
                assertNotNull(Field.run(session.frame, yard))
            }
        }
    }

    @Test
    fun `nobody gives an order on a phone that does not play`() {
        raid.rig().use { rig ->
            val frame = rig.playing(raid).frame
            val order = FieldSamples.raidOrders.last()
            for (status in SessionStatus.entries) {
                val kept = frame.copy(status = status).giving(order).keptOrder()
                assertEquals(order.takeIf { status == SessionStatus.PLAYING }, kept, "$status")
            }
        }
    }

    /** The words of a target are taken out of a journal before it is saved. An order has none that belong to the story. */
    @Test
    fun `an order that is given stands whole in the file of an open evening`() {
        val (title, pack) = raid
        val episode = World.start(title, pack).episode
        for (order in every.flatMap { it.second }) {
            val journal = Journal().append(order.submitted().copy(option = TAKEN))
            val current = CurrentEpisode(episode, "a", "b", journal = journal)
            val slot = AtomicStore(MemoryFileSpace())
            assertIs<Outcome.Ok<Unit>>(
                slot.save(SaveFile(title.manifest.id, title.manifest.version, current = current)),
            )
            assertEquals(
                journal,
                slot
                    .load()
                    .getOrNull()
                    ?.current
                    ?.journal,
            )
        }
    }

    @Test
    fun `a plan may change until it is given and a walk only goes on`() {
        raid.rig().use { rig ->
            val session = rig.playing(raid)
            val (nobody, two, three) = FieldSamples.raidOrders
            for (plan in listOf(two, three, nobody, two)) {
                rig.keep(session, plan)
                assertEquals(plan, Field.view(session.frame)?.order)
            }
            for (wrong in listOf(orderOf("cellar" to "one"), orderOf("gate" to "nine"))) {
                rig.keep(session, wrong)
                rig.keep(session, wrong, given = true)
                assertEquals(two, Field.view(session.frame)?.order)
            }
            rig.tell(session, Intent.KeepOrder(session.frame.playback.dec(), three))
            assertEquals(two, Field.view(session.frame)?.order, "that was another evening")
        }
        walk.rig().use { rig ->
            val session = rig.playing(walk)
            val moves = FieldSamples.walkOrders.first().moves
            val corner = Order(moves.take(ONE))
            rig.keep(session, corner)
            rig.keep(session, corner, given = true)
            assertNull(Field.run(session.frame, corner), "he stands in the middle of the walk")
            for (back in listOf(orderOf(), orderOf("shop" to "right.near"))) {
                rig.keep(session, back)
                rig.keep(session, back, given = true)
                assertEquals(corner, Field.view(session.frame)?.order)
            }
            val seen = assertNotNull(Field.view(session.frame)).brief as FieldBrief.Follow
            assertEquals(listOf("shop", "bridge"), seen.corners.map { it.at })
            rig.keep(session, Order(moves), given = true)
            assertEquals(true, Field.run(session.frame, Order(moves))?.over)
        }
    }

    /** Without this the silence of the question would win over the order he is watching. */
    @Test
    fun `the time of a question stands still once the order is given`() {
        val hurried =
            fieldFixture(FieldSamples.raid, FieldSamples.raidOrders, *FieldSamples.silence(FieldSamples.QUESTION))
        val order = FieldSamples.raidOrders[ONE]
        val late = Intent.Play(Input.Timeout(FieldSamples.QUESTION))
        hurried.rig().use { rig ->
            val session = rig.playing(hurried, TimePolicy.Untimed)
            rig.keep(session, order)
            rig.runOut(session)
            assertNull(session.frame.interaction, "a plan that is not given does not stop it")
        }
        hurried.rig().use { rig ->
            val session = rig.playing(hurried, TimePolicy.Untimed)
            rig.keep(session, order, given = true)
            rig.tell(session, late)
            rig.runOut(session)
            assertNotNull(Field.run(session.frame, order), "he still watches it")
            rig.tell(session, Intent.Play(order.submitted()))
            assertEquals(listOf(order.submitted()), session.journal.inputs.given())
            assertEquals(order.target(), session.world.given(hurried.second, FieldSamples.QUESTION))
        }
        hurried.rig().use { rig ->
            val first = rig.playing(hurried, TimePolicy.Untimed)
            rig.keep(first, order, given = true)
            rig.close(first)
            val second = rig.playing(hurried, TimePolicy.Untimed)
            rig.runOut(second)
            assertNotNull(Field.run(second.frame, order), "nor does it run again when he comes back to it")
        }
    }

    private companion object {
        const val TAKEN = 0
        const val ONE = 1
    }
}
