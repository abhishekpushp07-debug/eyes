package androidx.compose.ui.semantics

import androidx.compose.ui.Modifier

class Receiver(var marked: Boolean = false)
fun Receiver.heading() { marked = true }
fun Modifier.semantics(block: Receiver.() -> Unit) = Modifier(Receiver().apply(block).marked)
