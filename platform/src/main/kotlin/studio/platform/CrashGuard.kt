package studio.platform

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.kernel.Level
import studio.kernel.Log
import studio.kernel.LogEvent
import studio.kernel.TitleId
import studio.kernel.WallClock
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

public class CrashReport internal constructor(
    public val title: TitleId?,
    public val episode: Int?,
    public val safeMode: Boolean,
    public val debugText: String,
)

/** Register on the application thread. Defer directory access until the first IO read or a fatal exception. */
public class CrashGuard(
    private val filesDir: () -> File,
    private val clock: WallClock,
    private val version: String,
) : Thread.UncaughtExceptionHandler,
    AutoCloseable {
    private val start = clock.monotonicMs()
    private val events = ArrayDeque<String>(HISTORY)
    private var delegate: Thread.UncaughtExceptionHandler? = null
    private var sink: ((Level, String, String) -> Unit)? = null
    private val recorder: (Level, String, String) -> Unit = ::log

    @Volatile
    private var location = Location(null, null)

    private val file: File get() = File(filesDir(), "crash/last.json")

    public fun install() {
        if (sink != null) return
        delegate = Thread.getDefaultUncaughtExceptionHandler()
        sink = Log.sink
        Log.sink = recorder
        Thread.setDefaultUncaughtExceptionHandler(this)
    }

    public fun enter(
        title: TitleId?,
        episode: Int? = null,
    ) {
        location = Location(title, episode.takeIf { title != null })
    }

    public fun previous(): CrashReport? {
        val record = read()?.takeIf { "exception" in it } ?: return null
        return record.asReport()
    }

    /** Consume the prompt on IO, retaining only the launch counter for a possible second crash. */
    @Synchronized
    public fun takePrevious(): CrashReport? {
        val record = read()?.takeIf { "exception" in it } ?: return null
        val history = JsonObject(record.filterKeys { it == "time" || it == "version" || it == "streak" })
        if (!replace(history)) normalExit()
        return record.asReport()
    }

    private fun JsonObject.asReport(): CrashReport {
        val record = this
        val title = record["title"]?.jsonPrimitive?.contentOrNull?.let { TitleId.of(it).getOrNull() }
        val episode = record["episode"]?.jsonPrimitive?.intOrNull
        val safe = record.streak() >= LIMIT && record["version"]?.jsonPrimitive?.content == version
        return CrashReport(title, episode, safe, record.toString())
    }

    /** The root calls this on IO after a normal exit, never on transient loss of focus. */
    @Synchronized
    public fun normalExit() {
        try {
            file.delete()
        } catch (_: SecurityException) {
            // Diagnostics must never prevent leaving a title.
            return
        }
    }

    /** Forget only an acknowledged counter. A new crash racing this timer must survive. */
    @Synchronized
    public fun clearStableLaunch() {
        if (clock.monotonicMs() - start < WINDOW_MS) return
        val record = read() ?: return
        if ("exception" !in record) normalExit()
    }

    override fun uncaughtException(
        thread: Thread,
        error: Throwable,
    ) {
        try {
            persist(error)
        } finally {
            delegate?.uncaughtException(thread, error)
        }
    }

    override fun close() {
        if (Thread.getDefaultUncaughtExceptionHandler() === this) Thread.setDefaultUncaughtExceptionHandler(delegate)
        if (Log.sink === recorder) sink?.let { Log.sink = it }
        sink = null
    }

    private fun log(
        level: Level,
        tag: String,
        message: String,
    ) {
        // The kernel emits a fixed diagnostic vocabulary above DEBUG. Never retain arbitrary sink input.
        if (level > Level.DEBUG && LogEvent.entries.any { it.tag == tag && it.name == message }) {
            synchronized(events) {
                if (events.size == HISTORY) events.removeFirst()
                events.addLast("${level.name} $tag $message")
            }
        }
        sink?.invoke(level, tag, message)
    }

    // A main-thread failure must not cause a second fatal StrictMode violation. The regular IO pool
    // might be the failed component, so create a worker only on this terminal path and bound the wait.
    private fun persist(error: Throwable) {
        val task = FutureTask { write(error) }
        Thread(task, "StudioCrashWriter").start()
        try {
            task.get(WRITE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: TimeoutException) {
            task.cancel(true)
        } catch (_: ExecutionException) {
            // Preserve the original failure even if diagnostics are unavailable.
            return
        }
    }

    @Synchronized
    private fun write(error: Throwable) {
        val now = clock.epochMs()
        replace(report(error, location, now, nextStreak()))
    }

    private fun replace(record: JsonObject): Boolean =
        try {
            val target = file
            val dir = checkNotNull(target.parentFile)
            if (dir.isDirectory || dir.mkdirs()) {
                val temp = File(dir, "last.tmp")
                temp.writeText(record.toString())
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
                true
            } else {
                false
            }
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }

    // Only time spent in each launch matters. The reader may wait hours between attempts.
    private fun nextStreak(): Int {
        if (clock.monotonicMs() - start !in ZERO_MS..WINDOW_MS) return NONE
        val last = read() ?: return FIRST
        val sameBuild = last["version"]?.jsonPrimitive?.content == version
        return if (sameBuild && last.streak() >= FIRST) LIMIT else FIRST
    }

    private fun report(
        error: Throwable,
        place: Location,
        now: Long,
        streak: Int,
    ): JsonObject =
        buildJsonObject {
            put("time", now)
            put("version", version)
            put("title", place.title?.value)
            put("episode", place.episode)
            put("exception", error.javaClass.name)
            put("streak", streak)
            putJsonArray("frames") {
                error.stackTrace
                    .asSequence()
                    .filterNot { frame -> SYSTEM_PACKAGES.any(frame.className::startsWith) }
                    .take(FRAMES)
                    .forEach { add(JsonPrimitive("${it.className}.${it.methodName}:${it.lineNumber}")) }
            }
            putJsonArray("logs") {
                val snapshot = synchronized(events) { events.toList() }
                for (line in snapshot) add(JsonPrimitive(line))
            }
        }

    private fun read(): JsonObject? =
        try {
            val source = file
            if (source.length() in MIN_BYTES..MAX_BYTES) {
                Json.parseToJsonElement(source.readText()).jsonObject.takeIf { it.valid() }
            } else {
                null
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun JsonObject.valid(): Boolean =
        this["time"]?.jsonPrimitive?.longOrNull != null &&
            this["version"]?.jsonPrimitive?.isString == true &&
            this["streak"]?.jsonPrimitive?.intOrNull?.let { it in NONE..LIMIT } == true &&
            (size == COUNTER_FIELDS || hasDetails())

    private fun JsonObject.hasDetails(): Boolean =
        this["exception"]?.jsonPrimitive?.isString == true &&
            this["title"] is JsonPrimitive &&
            this["episode"] is JsonPrimitive

    private fun JsonObject.streak(): Int = this["streak"]?.jsonPrimitive?.intOrNull ?: NONE

    private data class Location(
        val title: TitleId?,
        val episode: Int?,
    )
}

private val SYSTEM_PACKAGES = listOf("android.", "androidx.", "java.", "kotlin.", "kotlinx.", "dalvik.")
private const val WRITE_TIMEOUT_MS = 2_000L
private const val HISTORY = 20
private const val COUNTER_FIELDS = 3
private const val FRAMES = 10
private const val ZERO_MS = 0L
private const val WINDOW_MS = 60_000L
private const val NONE = 0
private const val FIRST = 1
private const val LIMIT = 2
private const val MIN_BYTES = 1L
private const val MAX_BYTES = 65_536L
