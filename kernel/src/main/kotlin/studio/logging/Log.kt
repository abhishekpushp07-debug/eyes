package studio.logging

import studio.kernel.Level
import studio.kernel.LogEvent

/** Installs one process-wide destination. The platform chooses the minimum level before attaching a sink. */
public object Log {
    @Volatile
    public var sink: (Level, String, String) -> Unit = { _, _, _ -> }

    @Volatile
    public var minLevel: Level = Level.INFO

    public inline fun d(
        tag: String,
        msg: () -> String,
    ) {
        if (minLevel == Level.DEBUG) {
            try {
                sink(Level.DEBUG, tag, msg())
            } catch (_: Throwable) {
                return
            }
        }
    }

    public inline fun i(msg: () -> LogEvent): Unit = event(Level.INFO, msg)

    public inline fun w(msg: () -> LogEvent): Unit = event(Level.WARN, msg)

    public inline fun e(msg: () -> LogEvent): Unit = event(Level.ERROR, msg)

    @PublishedApi
    internal inline fun event(
        level: Level,
        msg: () -> LogEvent,
    ) {
        if (level < minLevel) return
        try {
            val diagnostic = msg()
            sink(level, diagnostic.tag, diagnostic.name)
        } catch (_: Throwable) {
            return
        }
    }
}
