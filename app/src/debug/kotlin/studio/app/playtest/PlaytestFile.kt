package studio.app.playtest

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import java.io.File
import java.io.IOException
import java.io.OutputStream

/** Dispatched by one IO consumer. An export observes all rows queued before the button press. */
internal class PlaytestFile {
    private val queue = Channel<(File) -> Unit>(Channel.UNLIMITED)
    private var failed = false

    fun append(row: String) {
        queue.trySend { file ->
            if (!attempt {
                    if (!file.exists()) file.writeText(HEADER)
                    file.appendText(row)
                    true
                }
            ) {
                failed = true
            }
        }
    }

    suspend fun export(destination: () -> OutputStream?): Boolean {
        val result = CompletableDeferred<Boolean>()
        val request =
            queue.trySend { file ->
                val copied =
                    attempt {
                        if (failed || !file.isFile) return@attempt false
                        val output = destination() ?: return@attempt false
                        output.use { to -> file.inputStream().use { from -> from.copyTo(to) == file.length() } }
                    }
                result.complete(copied)
            }
        return request.isSuccess && result.await()
    }

    suspend fun persist(directory: File) {
        val file = File(directory, "playtest.csv")
        try {
            for (request in queue) request(file)
        } finally {
            queue.close()
            while (true) {
                val request = queue.tryReceive().getOrNull() ?: break
                request(file)
            }
        }
    }

    private inline fun attempt(block: () -> Boolean): Boolean =
        try {
            block()
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }

    private companion object {
        const val HEADER = "event,episode,revealed,prompt,durationMs\n"
    }
}
