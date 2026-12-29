@file:Suppress("PackageDirectoryMismatch", "unused", "UNUSED_PARAMETER")

package androidx.activity

/** A desktop has no system bars. */
open class ComponentActivity

class SystemBarStyle private constructor() {
    companion object {
        fun dark(scrim: Int): SystemBarStyle = SystemBarStyle()

        fun light(scrim: Int, darkScrim: Int): SystemBarStyle = SystemBarStyle()
    }
}

fun ComponentActivity.enableEdgeToEdge(statusBarStyle: SystemBarStyle, navigationBarStyle: SystemBarStyle) = Unit
