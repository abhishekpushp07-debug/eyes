package studio.app

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/** Ignore the initial device list and restore ambience just once after a noisy route change. */
internal class HeadphoneRoutes(
    initial: Set<Int>,
    private val restore: () -> Unit,
) {
    private var known = initial
    private var waiting = false

    fun unplugged() {
        waiting = true
    }

    fun changed(current: Set<Int>) {
        val restoreNow = waiting && current.any { it !in known }
        known = current
        if (restoreNow) {
            waiting = false
            restore()
        }
    }
}

internal class HeadphoneMonitor(
    private val manager: AudioManager,
    restore: () -> Unit,
) : AudioDeviceCallback(),
    AutoCloseable {
    val routes = HeadphoneRoutes(headphones(), restore)
    private var active = true

    init {
        manager.registerAudioDeviceCallback(this, null)
    }

    override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
        if (active) routes.changed(headphones())
    }

    override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
        if (active) routes.changed(headphones())
    }

    override fun close() {
        active = false
        manager.unregisterAudioDeviceCallback(this)
    }

    private fun headphones(): Set<Int> {
        val devices = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.mapNotNullTo(mutableSetOf()) { device ->
            val privateRoute =
                headphoneOutput(device.type, device.isSink) {
                    classicHeadset(device, devices)
                }
            device.id.takeIf { privateRoute }
        }
    }
}

internal fun headphoneOutput(
    type: Int,
    sink: Boolean,
    classicHeadset: () -> Boolean,
): Boolean =
    sink &&
        when (type) {
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            -> true

            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> classicHeadset()

            else -> false
        }

// Classic Bluetooth also reports speakers as A2DP. Match a headset profile locally, never persist an address.
private fun classicHeadset(
    media: AudioDeviceInfo,
    outputs: Array<AudioDeviceInfo>,
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
    val address = media.address
    if (address.isBlank() || address == MASKED_ADDRESS) return false
    return outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO && it.isSink && it.address == address }
}

private const val MASKED_ADDRESS = "02:00:00:00:00:00"
