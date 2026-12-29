package androidx.activity

open class ComponentActivity : android.app.Activity()

class SystemBarStyle private constructor() {
    companion object {
        @JvmStatic fun dark(scrim: Int) = SystemBarStyle()
        @JvmStatic fun light(scrim: Int, darkScrim: Int) = SystemBarStyle()
    }
}

class BackEventCompat(val touchX: Float, val touchY: Float, val progress: Float, val swipeEdge: Int)

fun ComponentActivity.enableEdgeToEdge(statusBarStyle: SystemBarStyle, navigationBarStyle: SystemBarStyle) = Unit
