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

    suspend fun ready(): Boolean = read { true }

    suspend fun export(destination: () -> OutputStream?): Boolean =
        read { file ->
            val output = destination() ?: return@read false
            output.use { to -> file.inputStream().use { from -> from.copyTo(to) == file.length() } }
        }

    private suspend fun read(action: (File) -> Boolean): Boolean {
        val result = CompletableDeferred<Boolean>()
        val request =
            queue.trySend { file ->
                result.complete(attempt { !failed && hasRows(file) && action(file) })
            }
        return request.isSuccess && result.await()
    }

    private fun hasRows(file: File): Boolean =
        file.isFile &&
            file.bufferedReader().use { reader ->
                reader.readLine() == HEADER.trimEnd() && !reader.readLine().isNullOrBlank()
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
