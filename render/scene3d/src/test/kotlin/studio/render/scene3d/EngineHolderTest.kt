package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.EngineDriver
import studio.render.scene3d.filament.EngineHolder
import studio.render.scene3d.filament.Probe
import studio.render.scene3d.filament.Refusal
import studio.render.scene3d.filament.Resource

internal class EngineHolderTest {
    private class Native

    private val supported = Probe(GLES_3, floor = false, titleAllowsFloor = false, allowed = true)
    private val freed = mutableListOf<Resource>()
    private var attempts = BEFORE_LOAD
    private var now = ORIGIN_MS
    private var due = ORIGIN_MS
    private var cancelAction: () -> Unit = {}
    private var alarm: (() -> Unit)? = null
    private val ready = ArrayDeque<() -> Unit>()

    private fun holder(allocate: () -> Native = { Native() }): EngineHolder<Native> {
        val driver =
            object : EngineDriver<Native> {
                override fun create(): Native {
                    attempts++
                    return allocate()
                }

                override fun destroy(
                    engine: Native,
                    resource: Resource,
                ) {
                    freed += resource
                }
            }
        return EngineHolder(Thread.currentThread(), driver) { delay, action ->
            if (delay == ORIGIN_MS) {
                ready.addLast(action)
                return@EngineHolder { ready.remove(action) }
            }
            due = now + delay
            alarm = action
            val cancel = {
                alarm = null
                cancelAction()
            }
            cancel
        }
    }

    @Test
    fun criticalTrimFollowsAReplacementUntilTheSafePoint() {
        val engine = holder()
        val first = requireNotNull(engine.open(supported))
        var active = first
        val retired = mutableListOf<EngineHolder<Native>.Lease>()
        val critical = {
            retired += active
            active.close()
        }
        engine.trimCritical(critical)
        engine.trimCritical(critical)
        active = requireNotNull(engine.open(supported) { first.close() })
        assertSame(first.instance, active.instance)
        assertTrue(retired.isEmpty())
        assertTrue(freed.isEmpty())
        ready.single().invoke()
        assertEquals(listOf(active), retired)
        assertEquals(Resource.entries, freed)
        val fresh = requireNotNull(engine.open(supported))
        assertTrue(fresh.instance !== first.instance)
        fresh.close()
        engine.trim()
        assertEquals(Resource.entries + Resource.entries, freed)
    }

    @Test
    fun criticalTrimOfAnIdleEngineStillAppliesIfReopenedInTheGap() {
        val engine = holder()
        val first = requireNotNull(engine.open(supported))
        first.close()
        var active = first
        var retired: EngineHolder<Native>.Lease? = null
        engine.trimCritical {
            retired = active
            active.close()
        }
        active = requireNotNull(engine.open(supported))
        ready.single().invoke()
        assertSame(active, retired)
        assertEquals(Resource.entries, freed)
    }

    @Test
    fun delayedCriticalTrimCannotRetireANewEngine() {
        val engine = holder()
        requireNotNull(engine.open(supported)).close()
        engine.trimCritical { error("stale critical trim") }
        engine.trim()
        val fresh = requireNotNull(engine.open(supported))
        ready.single().invoke()
        assertEquals(Resource.entries, freed)
        fresh.close()
        engine.trim()
        assertEquals(Resource.entries + Resource.entries, freed)
    }

    private fun advance(ms: Long) {
        now += ms
        if (now >= due) alarm?.invoke()
    }

    @Test
    fun eligibilityBeforeNativeLoad() {
        val engine = holder()
        assertNull(engine.open(supported.copy(glesVersion = GLES_2)))
        assertEquals(Refusal.GLES, engine.refusal)
        assertNull(engine.open(supported.copy(floor = true)))
        assertEquals(Refusal.FLOOR, engine.refusal)
        assertNull(engine.open(supported.copy(allowed = false)))
        assertEquals(Refusal.GOVERNOR, engine.refusal)
        assertEquals(BEFORE_LOAD, attempts)
        val first = requireNotNull(engine.open(supported))
        val second = requireNotNull(engine.open(supported.copy(floor = true, titleAllowsFloor = true)))
        assertSame(first.instance, second.instance)
        assertEquals(SINGLE_LOAD, attempts)
        engine.release()
    }

    @Test
    fun onlyAnEligibleReplacementRetiresThePreviousViewer() {
        val engine = holder()
        val first = requireNotNull(engine.open(supported))
        assertNull(engine.open(supported.copy(allowed = false)) { error("refused swap") })
        assertEquals(Refusal.GOVERNOR, engine.refusal)
        val next =
            engine.open(supported) {
                first.close()
                assertNotNull(alarm)
                assertNull(engine.open(supported))
            }
        assertSame(first.instance, requireNotNull(next).instance)
        assertNull(alarm)
        first.close()
        advance(IDLE_MS)
        assertTrue(freed.isEmpty())
        next.close()
        engine.trim()
        assertEquals(Resource.entries, freed)
    }

    @Test
    fun teardownFailureCannotIssueALeaseForTheRetiredEngine() {
        val engine = holder()
        val first = requireNotNull(engine.open(supported))
        val replacement =
            engine.open(supported) {
                first.close()
                engine.fail()
            }
        assertNull(replacement)
        assertEquals(Refusal.ENGINE, engine.refusal)
        assertNull(engine.open(supported))
        assertEquals(SINGLE_LOAD, attempts)
        assertEquals(Resource.entries, freed)
    }

    @Test
    fun loadFailureIsPermanent() {
        val engine = holder { throw UnsatisfiedLinkError() }
        assertNull(engine.open(supported))
        assertNull(engine.open(supported))
        assertEquals(Refusal.ENGINE, engine.refusal)
        assertEquals(SINGLE_LOAD, attempts)
    }

    @Test
    fun idleTimerRestartsOnlyAfterLastClose() {
        val engine = holder()
        val lease = requireNotNull(engine.open(supported))
        lease.close()
        lease.close()
        val staleTimer = requireNotNull(alarm)
        advance(IDLE_MS - TICK)
        val next = requireNotNull(engine.open(supported))
        advance(TICK)
        engine.trim()
        assertTrue(freed.isEmpty())
        next.close()
        staleTimer()
        advance(IDLE_MS - TICK)
        assertTrue(freed.isEmpty())
        advance(TICK)
        assertEquals(Resource.entries, freed)
        engine.release()
        assertEquals("VIEWS SCENES ASSETS RENDERER SWAP_CHAIN ENGINE", freed.joinToString(" "))
    }

    @Test
    fun staleLeaseDoesNotReleaseNextTitle() {
        val engine = holder()
        val stale = requireNotNull(engine.open(supported))
        engine.release()
        val fresh = engine.open(supported)
        assertNotNull(fresh)
        stale.close()
        advance(IDLE_MS)
        assertEquals(Resource.entries, freed)
        fresh?.close()
        engine.trim()
        assertEquals(Resource.entries + Resource.entries, freed)
    }

    @Test
    fun throwingTimerCancellationNeverSkipsOrderedRelease() {
        val engine = holder()
        requireNotNull(engine.open(supported)).close()
        cancelAction = { throw IllegalStateException() }
        engine.release()
        engine.release()
        assertEquals(Resource.entries, freed)
        assertNull(engine.open(supported))
    }

    @Test
    fun throwingCancellationDuringOpenRetiresTheEngine() {
        val engine = holder()
        requireNotNull(engine.open(supported)).close()
        cancelAction = { throw UnsatisfiedLinkError() }
        assertNull(engine.open(supported))
        assertEquals(Refusal.ENGINE, engine.refusal)
        assertEquals(Resource.entries, freed)
        assertEquals(SINGLE_LOAD, attempts)
    }

    @Test
    fun closeDuringCreationRetiresUnpublishedInstance() {
        lateinit var engine: EngineHolder<Native>
        engine =
            holder {
                engine.release()
                Native()
            }
        assertNull(engine.open(supported))
        assertEquals(Resource.entries, freed)
    }

    private companion object {
        const val GLES_2 = 0x20000
        const val GLES_3 = 0x30000
        const val BEFORE_LOAD = 0
        const val SINGLE_LOAD = 1
        const val ORIGIN_MS = 0L
        const val TICK = 1L
        const val IDLE_MS = 60_000L
    }
}
