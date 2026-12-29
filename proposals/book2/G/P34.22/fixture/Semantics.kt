package androidx.compose.ui.semantics

import androidx.compose.ui.Modifier

class Receiver(var marked: Boolean = false, var group: Boolean = false)
fun Receiver.heading() { marked = true }
var Receiver.isTraversalGroup: Boolean
    get() = group
    set(value) { group = value }
fun Modifier.semantics(block: Receiver.() -> Unit) = Receiver().apply(block).let { Modifier(it.marked, it.group) }
