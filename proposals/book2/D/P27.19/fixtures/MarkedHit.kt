package studio.engine

import studio.engine.query.RecordingRow
import studio.engine.search.Query
import studio.engine.search.RecordingDestination
import studio.engine.search.RecordingIndex
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.bind.RecordingAudioBinding as Binding

fun markedHit(): RecordingDestination = markedHistory()("Amber")

/** Synthetic producer. Only the selected history's search results cross into the recorder. */
fun markedHistory(silent: Boolean = false): (String) -> RecordingDestination {
    val index = RecordingIndex()
    val take = index.start(ThreadId("room"), "Room")
    val at = StoryInstant(31)
    val captions = listOf("Blue", "Amber", "Green").map { Binding.SpokenLine(it, 5000) }
    val lines = if (silent) captions else {
        val paths = listOf(Binding.Path("short", captions.take(2)), Binding.Path("full", captions))
        val result = Binding.bind(
            "room", Binding.Recording("room", paths), Binding.VoiceAsset("voice", 8000, 1024),
            Binding.Timing.ByBranch(listOf(
                Binding.Group("full", listOf(200, 5000, 7000)),
                Binding.Group("short", listOf(200, 3500)),
            )),
            Binding.VoiceLimits(9000, 2048),
        )
        check(result is Binding.Bound)
        result.paths.getValue("full")
    }
    val (blue, amber, green) = lines
    check(index.reveal(take, 1, at, RecordingRow(blue.offsetMs, ContactId("a"), blue.text, false), "first"))
    check(index.reveal(take, 2, at, RecordingRow.notification(if (silent) 5000 else 300)))
    check(index.reveal(take, 3, at, RecordingRow(amber.offsetMs, null, amber.text, true), "selected"))
    check(index.reveal(take, 4, at, RecordingRow(green.offsetMs, ContactId("b"), green.text, false), "last"))
    check(index.stop(take, 8000))
    return { term -> checkNotNull(index.playback(index.query(Query(term)).single())) }
}
