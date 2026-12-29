package androidx.compose.ui.node

/** Newer than the desk's Compose, which never calls it. */
interface UnplacedAwareModifierNode : DelegatableNode {
    fun onUnplaced()
}
