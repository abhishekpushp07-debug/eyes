@file:Suppress("PackageDirectoryMismatch", "unused")

package android.media

class AudioManager {
    val ringerMode: Int = RINGER_MODE_NORMAL

    companion object {
        const val RINGER_MODE_SILENT: Int = 0
        const val RINGER_MODE_VIBRATE: Int = 1
        const val RINGER_MODE_NORMAL: Int = 2
    }
}
