package studio.app

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class HeadphoneRoutesTest {
    @Test
    fun initialEnumerationAndRepeatedCallbacksDoNotResumeAmbience() {
        var previous = ZERO
        val initial = setOf(EXISTING)
        val routes = HeadphoneRoutes(initial) { previous++ }
        routes.changed(initial)
        routes.changed(initial + USB)
        routes.unplugged()
        routes.changed(initial + USB)
        routes.changed(initial)
        assertEquals(ZERO, previous)
        routes.changed(initial + USB)
        routes.changed(initial + USB)
        routes.changed(initial + USB + WIRELESS)
        assertEquals(ONE, previous)
    }

    @Test
    fun removalBeforeTheNoisyBroadcastStillAllowsTheSameDeviceToReturn() {
        var resumed = ZERO
        val routes = HeadphoneRoutes(setOf(USB)) { resumed++ }
        routes.changed(emptySet())
        routes.unplugged()
        routes.changed(setOf(USB))
        routes.unplugged()
        routes.changed(emptySet())
        routes.changed(setOf(WIRELESS))
        assertEquals(TWO, resumed)
    }

    @Test
    fun microphonesAndSpeakersNeverRestoreThePrivateRoute() {
        for (type in listOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        )) {
            assertFalse(headphoneOutput(type, true) { false })
        }
        assertFalse(headphoneOutput(AudioDeviceInfo.TYPE_WIRED_HEADSET, false) { true })
        assertTrue(headphoneOutput(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, true) { true })
        for (type in listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
        )) {
            assertTrue(headphoneOutput(type, true) { false })
        }
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val EXISTING = 12
        const val USB = 25
        const val WIRELESS = 34
    }
}
