package studio.app

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * The opened sounds of one evening. The players of the phone want files, and those of a sealed title lie here in clear only
 * as long as they can be heard.
 */
internal class SoundFolder(
    cache: File,
) {
    private val all = File(cache, "title-audio")
    val files = File(all, "$run-${evenings.incrementAndGet()}")

    /** Does [load] and takes the sounds away when the evening is over, however it ends. */
    suspend fun during(
        io: CoroutineContext,
        load: suspend () -> Unit,
    ) {
        try {
            withContext(io) {
                // A phone that ended the app in the middle of an evening has left its folder here.
                all
                    .listFiles()
                    .orEmpty()
                    .filterNot { it.name.startsWith("$run-") }
                    .forEach(File::deleteRecursively)
                load()
            }
            awaitCancellation()
        } finally {
            withContext(NonCancellable + io) { files.deleteRecursively() }
        }
    }

    private companion object {
        /** Tells the folders of this start of the app from those of an earlier one. */
        val run = System.currentTimeMillis()
        val evenings = AtomicInteger()
    }
}
