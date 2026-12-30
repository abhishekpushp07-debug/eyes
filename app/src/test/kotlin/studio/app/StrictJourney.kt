package studio.app

import android.os.Looper
import android.os.StrictMode
import android.os.strictmode.Violation
import java.util.concurrent.CopyOnWriteArrayList

/** Install on the UI thread for the entire player journey, never on the worker doing pack IO. */
internal class StrictJourney : AutoCloseable {
    private val previous = StrictMode.getThreadPolicy()
    private val violations = CopyOnWriteArrayList<Violation>()

    init {
        check(Looper.myLooper() == Looper.getMainLooper())
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy
                .Builder(previous)
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyListener(Runnable::run) { violations.add(it) }
                .build(),
        )
    }

    override fun close() {
        StrictMode.setThreadPolicy(previous)
        // The first one is the cause, so that a red test says which line asked the disk.
        val first = violations.firstOrNull() ?: return
        throw IllegalStateException("Main-thread disk or network violations: ${violations.size}", first)
    }
}
