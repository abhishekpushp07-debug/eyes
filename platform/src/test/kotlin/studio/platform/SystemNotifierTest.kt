package studio.platform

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

    private companion object {
        const val EPOCH = 1_000L
    }
}
