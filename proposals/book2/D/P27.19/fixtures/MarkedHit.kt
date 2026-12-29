package studio.engine

import studio.engine.query.RecordingRow
import studio.engine.search.Query
import studio.engine.search.RecordingDestination
import studio.engine.search.RecordingIndex
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

/** Synthetic, already-resolved marks. Only the immutable hit crosses the module boundary. */
fun markedHit(): RecordingDestination {
    val index = RecordingIndex()
    val take = index.start(ThreadId("room"), "Room")
    val at = StoryInstant(31)
    check(index.reveal(take, 1, at, RecordingRow(200, ContactId("a"), "Blue", false), "first"))
    check(index.reveal(take, 2, at, RecordingRow.notification(300)))
    check(index.reveal(take, 3, at, RecordingRow(5000, null, "Amber", true), "selected"))
    check(index.reveal(take, 4, at, RecordingRow(7000, ContactId("b"), "Green", false), "last"))
    check(index.stop(take, 8000))
    return checkNotNull(index.playback(index.query(Query("amber")).single()))
}
