package studio.app

import android.app.Application
import android.os.Looper
import android.os.StrictMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class, manifest = Config.NONE)
internal class StrictJourneyTest {
    @Test
    fun androidDiskReportsFailTheJourneyAndRestoreThePreviousListener() {
        val saved = StrictMode.getThreadPolicy()
        var restored = false
        val policy =
            StrictMode.ThreadPolicy
                .Builder()
                .detectCustomSlowCalls()
                .penaltyListener(Runnable::run) { restored = true }
                .build()
        StrictMode.setThreadPolicy(policy)
        try {
            for (signal in listOf("noteDiskRead", "noteDiskWrite")) {
                val failure =
                    assertFailsWith<IllegalStateException> {
                        StrictJourney().use {
                            // Robolectric uses the host JDK for files. Signal Android's real policy directly.
                            StrictMode::class.java.getMethod(signal).invoke(null)
                            shadowOf(Looper.getMainLooper()).idle()
                        }
                    }
                assertEquals("Main-thread disk or network violations: 1", failure.message)
            }
            StrictMode.noteSlowCall("after close")
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(restored)
        } finally {
            StrictMode.setThreadPolicy(saved)
        }
    }
}
