package studio.platform

import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.kernel.TitleId
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SystemNotifierTest {
    @Test
    fun noOpOffersOnlyTheRequestedCallsToObservers() {
        val calls = mutableListOf<String>()
        val port: SystemNotifier =
            NoOpSystemNotifier(
                scheduled = { title, at, body -> calls.add("schedule $title $at $body") },
                cancelled = { title -> calls.add("cancel $title") },
            )
        val title = TitleId("sample")
        port.schedule(title, EPOCH, "Reminder")
        port.cancel(title)
        assertEquals(listOf("schedule sample 1000 Reminder", "cancel sample"), calls)
    }

    @Test
    fun appSourceManifestDoesNotRequestNotifications() {
        val module = File("").absoluteFile
        val root = if (module.name == "platform") module.parentFile else module
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText()
        assertFalse("android.permission.POST_NOTIFICATIONS" in manifest)
    }

    @Test
    fun gateBindingReschedulesOnlyOnDeadlineChangesAndNeverUsesTheReason() {
        val calls = mutableListOf<String>()
        val port =
            NoOpSystemNotifier(
                scheduled = { _, at, text -> calls.add("$at $text") },
                cancelled = { calls.add("cancel") },
            )
        val state = DirectorState(gate = Gate(EPOCH, "Private"), lockText = "Hidden", locked = false)
        GateReminder(TitleId("sample"), port, "Reminder").use { binding ->
            binding.update(state, EPOCH)
            binding.update(state, START)
            binding.update(state, START)
            binding.update(state.copy(gate = Gate(EPOCH.inc(), "Private"), locked = true, lockText = "Shown"), START)
            binding.update(state.copy(gate = null), START)
            binding.update(state, START)
        }
        assertEquals(listOf("1000 Reminder", "cancel", "1001 Shown", "cancel", "1000 Reminder", "cancel"), calls)
    }

    private companion object {
        const val START = 0L
        const val EPOCH = 1_000L
    }
}
