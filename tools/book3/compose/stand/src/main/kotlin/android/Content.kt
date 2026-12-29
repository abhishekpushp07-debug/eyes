@file:Suppress("PackageDirectoryMismatch", "unused")

package android.content

import android.content.pm.ApplicationInfo

/** A release build without services: whoever asks for a service gets nothing. */
class Context {
    val applicationInfo: ApplicationInfo = ApplicationInfo()

    fun <T> getSystemService(type: Class<T>): T? = null
}
