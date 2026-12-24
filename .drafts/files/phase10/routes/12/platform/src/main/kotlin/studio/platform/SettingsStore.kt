package studio.platform

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.engine.save.AtomicFile
import studio.engine.session.FileSpace
import java.io.IOException
import kotlin.coroutines.CoroutineContext

/** One store per application. Changes become visible only after durable replacement succeeds. */
public class SettingsStore private constructor(
    private val files: FileSpace,
    private val io: CoroutineContext,
) {
    private val file = AtomicFile(files, MAIN, BACKUP, TEMP)
    private val mutex = Mutex()
    private val current = MutableStateFlow(load())
    public val state: StateFlow<Settings> = current.asStateFlow()

    public suspend fun update(change: (Settings) -> Settings): Boolean =
        withContext(io) {
            mutex.withLock {
                val next = change(current.value)
                val written = write(next, rotate = true)
                if (written) current.value = next
                written
            }
        }

    private fun load(): Settings {
        val bytes =
            try {
                files.read(MAIN) ?: return restore()
            } catch (_: IOException) {
                return Settings()
            }
        return decode(bytes) ?: Settings().also { write(it, rotate = false) }
    }

    /** A missing primary may be a stop between renames. A corrupt primary deliberately resets. */
    private fun restore(): Settings {
        val backup = files.read(BACKUP)?.let { decode(it) }
        return (backup ?: Settings()).also { write(it, rotate = false) }
    }

    private fun decode(bytes: ByteArray): Settings? =
        try {
            Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject.settings()
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        }

    private fun write(
        next: Settings,
        rotate: Boolean,
    ): Boolean =
        try {
            file.replace(next.json().toString().encodeToByteArray(), rotate && MAIN in files.list())
            true
        } catch (_: IOException) {
            false
        }

    public companion object {
        private const val MAIN = "settings.json"
        private const val BACKUP = "settings.bak"
        private const val TEMP = "settings.tmp"

        public suspend fun open(
            context: Context,
            io: CoroutineContext,
        ): SettingsStore = withContext(io) { SettingsStore(AndroidFileSpace.global(context), io) }

        internal suspend fun open(
            files: FileSpace,
            io: CoroutineContext,
        ): SettingsStore = withContext(io) { SettingsStore(files, io) }
    }
}
