package studio.services.core

import java.lang.reflect.Proxy
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import studio.platform.net.Connectivity
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.identity.Identity

/** A synthetic input/reveal loop. Only the harness receives platform and services ports. */
class StoryPathTest {
    private val calls = mutableListOf<String>()
    private inline fun <reified T> refuse(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            calls += method.name
            error("refused")
        } as T

    private val delivery = refuse<PackDelivery>()
    private val network = refuse<Connectivity>()
    private val identity = refuse<Identity>()
    private val unit = UnitId("a", "part", "v1")
    private val local = ChapterDelivery(unit, listOf(RequiredFile(unit, 12)), mapOf(unit to DeliveryState.Installed),
        setOf(unit), appTooOld = false, released = true, owned = true, bytesToFree = 0)

    private fun play(probe: () -> Unit): String {
        val access = AccessPolicy { error("no clock needed") }
        val title = TitleSnapshot(Handover.Next, Pace.Own, null)
        assertEquals(EpisodeAccess.Ready, access.access(title, unit, emptySet(), local))
        val hash = MessageDigest.getInstance("SHA-256")
        var shown = 0
        hash.update(shown.toByte())
        for (input in listOf(2, 3, 5)) {
            val before = calls.size
            probe()
            shown += input
            hash.update(shown.toByte())
            assertEquals("input $input through reveal $shown", before, calls.size)
        }
        assertEquals(10, shown)
        return hash.digest().toHexString()
    }

    @Test fun installedLocalDayFinishesWithRefusingPorts() {
        assertEquals("3030db179d732152a25b33b1572494c4befb806df69e2c5a5c5ecd9fe7b33fb9", play {})
        assertTrue(calls.isEmpty())
    }

    @Test fun evenSwallowedRefusalsBreakTheInputWindow() {
        val probes = listOf<() -> Unit>({ delivery.state(unit) }, { network.link }, { identity.state })
        for (probe in probes) {
            calls.clear()
            assertThrows(AssertionError::class.java) {
                play { check(runCatching(probe).isFailure) }
            }
            assertEquals(1, calls.size)
        }
    }
}
