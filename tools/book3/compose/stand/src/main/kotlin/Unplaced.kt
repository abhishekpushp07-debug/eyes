@file:Suppress("PackageDirectoryMismatch")

package androidx.compose.ui.node

/** Newer than the desktop version used here: nobody calls it. */
interface UnplacedAwareModifierNode : DelegatableNode {
    fun onUnplaced()
}
