@file:Suppress("PackageDirectoryMismatch")

package androidx.activity

class BackEventCompat(val touchX: Float, val touchY: Float, val progress: Float, val swipeEdge: Int) {
    companion object {
        const val EDGE_LEFT: Int = 0
        const val EDGE_RIGHT: Int = 1
    }
}
