@file:Suppress("PackageDirectoryMismatch", "unused")

package android.view

import android.content.Context

open class View(val context: Context) {
    fun post(action: Runnable): Boolean = false

    fun removeCallbacks(action: Runnable): Boolean = false

    fun playSoundEffect(effect: Int) = Unit
}

object SoundEffectConstants {
    const val CLICK = 0
}

class Surface
