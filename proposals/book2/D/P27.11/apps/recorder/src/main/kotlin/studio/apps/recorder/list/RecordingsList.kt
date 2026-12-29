package studio.apps.recorder.list

import studio.engine.session.RecorderState
import studio.kernel.ThreadId

/** Finished and seeded entries share one route. Sort on story time, never the localized date. */
internal class RecordingsList(
    emptyText: String,
    finished: List<Recording>,
    live: RecorderState.Live?,
    liveDate: String?,
) {
    data class Recording(
        val thread: ThreadId,
        val place: String,
        val storyDate: String,
        val storyStartMs: Long,
        val durationMs: Long,
    ) {
        init {
            require(place.isNotBlank() && storyDate.isNotBlank() && durationMs >= 0)
        }
    }

    class Row(
        val thread: ThreadId,
        val place: String,
        val storyDate: String,
        val durationMs: Long,
        val isLive: Boolean,
    ) {
        /** Sample interpolated recording time, independent of the decorative meter clock. */
        fun time(interpolatedMs: Long = durationMs): String {
            val seconds = (if (isLive) maxOf(durationMs, interpolatedMs) else durationMs) / 1_000
            return (seconds / 60).toString().padStart(2, '0') +
                ":" + (seconds % 60).toString().padStart(2, '0')
        }

        fun meterPhase(frameMs: Long, reduceMotion: Boolean): Float? = when {
            !isLive -> null
            reduceMotion -> 0.5f
            else -> frameMs.mod(1_000L) / 1_000f
        }
    }

    val rows = buildList {
        if (live != null) add(Row(live.thread, live.place, checkNotNull(liveDate), live.elapsedMs, true))
        for (item in finished.sortedByDescending { it.storyStartMs }) {
            add(Row(item.thread, item.place, item.storyDate, item.durationMs, false))
        }
    }
    val emptyLine = emptyText.takeIf { rows.isEmpty() }
}
