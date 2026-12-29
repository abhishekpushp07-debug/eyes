package androidx.compose.foundation.layout

import androidx.compose.ui.Modifier

fun Modifier.padding(size: Int) = apply { check(size > 0) }
fun Column(modifier: Modifier = Modifier, block: () -> Unit) {
    check(!modifier.isHeading && (modifier === Modifier || modifier.group))
    block()
}

object RowScope {
    fun Modifier.weight(weight: Float) = apply { check(weight > 0f) }
}
fun Row(block: RowScope.() -> Unit) { RowScope.block() }
