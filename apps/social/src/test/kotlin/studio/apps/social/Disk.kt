package studio.apps.social

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import studio.engine.session.FileSpace
import kotlin.coroutines.CoroutineContext

/** What was played, in memory. It answers at once, or when the test lets it. */
internal class Disk :
    CoroutineDispatcher(),
    FileSpace {
    private val slots = mutableMapOf<String, ByteArray>()
    private val asked = ArrayDeque<Runnable>()
    var waits = false

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) = if (waits) asked += block else block.run()

    fun answers() {
        waits = false
        while (asked.isNotEmpty()) asked.removeFirst().run()
    }

    override fun read(name: String) = slots[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) = slots.set(name, bytes.copyOf())

    override fun sync(name: String) = Unit

    override fun rename(
        from: String,
        to: String,
    ): Boolean = slots.remove(from)?.let { slots[to] = it } != null

    override fun delete(name: String) {
        slots.remove(name)
    }

    override fun list() = slots.keys.toPersistentList()
}
