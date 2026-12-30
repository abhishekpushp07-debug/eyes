@file:Suppress("PackageDirectoryMismatch", "unused")

package android.view

import android.content.Context

open class View(val context: Context) {
    fun post(action: Runnable): Boolean = false

    fun removeCallbacks(action: Runnable): Boolean = false

    fun playSoundEffect(effect: Int) = Unit

    val parent: ViewParent? = null
    var visibility: Int = VISIBLE

    companion object {
        const val VISIBLE = 0
        const val GONE = 8
    }
}

interface ViewParent

abstract class Window {
    abstract val decorView: View?
}

object SoundEffectConstants {
    const val CLICK = 0
}

class Surface
