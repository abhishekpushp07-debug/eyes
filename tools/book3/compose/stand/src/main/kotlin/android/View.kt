@file:Suppress("PackageDirectoryMismatch", "unused")

package android.view

import android.content.Context

open class View(val context: Context) {
    fun post(action: Runnable): Boolean = false

    fun removeCallbacks(action: Runnable): Boolean = false
}

class Surface
