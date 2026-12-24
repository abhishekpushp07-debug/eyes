package studio.apps.chat.composer

private const val INITIAL_VERSION = 0L

/**
 * Use the same object identity that the session writer validates. An equal copy is still a new draw.
 * InputGuard serializes version reads. Only its most recently observed publication is retained.
 */
internal fun <T : Any> publicationGuard(current: () -> T): InputGuard {
    var previous: T? = null
    var version = INITIAL_VERSION
    return InputGuard {
        val frame = current()
        if (previous !== frame) {
            previous = frame
            version++
        }
        version
    }
}
