package studio.app

import android.os.Looper
import android.os.StrictMode
import java.util.concurrent.atomic.AtomicInteger

/** Install on the UI thread for the entire player journey, never on the worker doing pack IO. */
internal class StrictJourney : AutoCloseable {
    private val previous = StrictMode.getThreadPolicy()
    private val violations = AtomicInteger()

    init {
        check(Looper.myLooper() == Looper.getMainLooper())
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy
                .Builder(previous)
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyListener(Runnable::run) { violations.incrementAndGet() }
                .build(),
        )
    }

    override fun close() {
        StrictMode.setThreadPolicy(previous)
        check(violations.get() == NO_VIOLATIONS) { "Main-thread disk or network violations: ${violations.get()}" }
    }
}

private const val NO_VIOLATIONS = 0
