package studio.surfaces.cross

internal fun <T : Any> OrderRow<T>.earlier(index: Int): Boolean = move(index, index.dec())

internal fun <T : Any> OrderRow<T>.later(index: Int): Boolean = move(index, index.inc())
