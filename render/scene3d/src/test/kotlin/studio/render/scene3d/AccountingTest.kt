package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.Accounting
import studio.render.scene3d.filament.Resources

internal class AccountingTest {
    private val counts = Accounting()
    private val cache = Resources(textures = RIG_TEXTURES, textureBytes = RIG_BYTES)
    private val model = Resources(ASSETS, TEXTURES, MATERIALS, ENTITIES, MODEL_BYTES)

    @Test
    fun fiftyCyclesReturnToCacheThenIdleReachesZero() {
        val releases = mutableListOf<String>()
        counts.cacheRig("desk", cache) { releases += "rig" }
        repeat(CYCLES) {
            val viewer = counts.track("desk", model) { releases += "viewer" }
            assertEquals(cache + model, counts.live)
            viewer.close()
            viewer.close()
            assertEquals(cache, counts.live)
        }
        assertEquals(CYCLES, releases.size)
        counts.releaseIdle { releases += "engine" }
        assertEquals(List(CYCLES) { "viewer" } + listOf("rig", "engine"), releases)
        assertEquals(Resources(), counts.live)
    }

    @Test
    fun lowKeepsActiveAssetsCriticalWaitsUntilSafe() {
        val calls = mutableListOf<String>()
        counts.cacheRig("desk", cache) { calls += "desk" }
        counts.cacheRig("office", cache) { calls += "office" }
        val viewer = counts.track("desk", model) { calls += "viewer" }
        counts.trimLow()
        counts.releaseIdle { calls += "unexpected" }
        assertEquals(cache + model, counts.live)
        counts.trimCritical()
        counts.trimCritical()
        assertEquals(listOf("office"), calls)
        counts.safePoint({ calls += "stills" }, { calls += "release" })
        counts.safePoint({ calls += "unexpected" }, { calls += "unexpected" })
        viewer.close()
        assertEquals("office stills viewer desk release", calls.joinToString(" "))
        assertEquals(Resources(), counts.live)
    }

    @Test
    fun failedNativeDestroyIsNotRecordedAsFreed() {
        counts.cacheRig("desk", cache) {}
        val lease = counts.track("desk", model) { error("destroy") }
        assertThrows(IllegalStateException::class.java) { lease.close() }
        counts.trimLow()
        assertEquals(cache + model, counts.live)
    }

    @Test
    fun reentrantCloseDecrementsOnlyOnce() {
        val released = mutableListOf<String>()
        counts.cacheRig("desk", cache) { released += "rig" }
        lateinit var viewer: Accounting.Viewer
        viewer =
            counts.track("desk", model) {
                released += "viewer"
                viewer.close()
            }
        viewer.close()
        assertEquals(cache, counts.live)
        counts.trimLow()
        assertEquals(Resources(), counts.live)
        assertEquals(listOf("viewer", "rig"), released)
    }

    @Test
    fun nativeFailureRetainsOnlyFailedResourcesAndContinuesCleanup() {
        val calls = mutableListOf<String>()
        counts.cacheRig("desk", cache) { calls += "desk" }
        counts.cacheRig("office", cache) { calls += "office" }
        var broken = true
        counts.track("desk", model) {
            calls += "first"
            if (broken) throw UnsatisfiedLinkError()
        }
        counts.track("office", model) { calls += "second" }
        counts.trimCritical()
        assertFalse(counts.safePoint({ calls += "stills" }, { calls += "engine" }))
        assertEquals(listOf("stills", "first", "second", "office"), calls)
        assertEquals(cache + model, counts.live)
        broken = false
        assertTrue(counts.safePoint({ calls += "duplicate" }, { calls += "engine" }))
        assertEquals("stills first second office first desk engine", calls.joinToString(" "))
        assertEquals(Resources(), counts.live)
    }

    @Test
    fun failedRigDoesNotKeepOtherIdleRigsAlive() {
        val calls = mutableListOf<String>()
        counts.cacheRig("desk", cache) { error("unavailable handle") }
        counts.cacheRig("office", cache) { calls += "office" }
        assertFalse(counts.releaseIdle { calls += "unexpected" })
        assertEquals(listOf("office"), calls)
        assertEquals(cache, counts.live)
    }

    private companion object {
        const val CYCLES = 50
        const val ASSETS = 1
        const val TEXTURES = 3
        const val MATERIALS = 2
        const val ENTITIES = 6
        const val MODEL_BYTES = 8_192L
        const val RIG_TEXTURES = 1
        const val RIG_BYTES = 64_000L
    }
}
