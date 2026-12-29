package studio.surfaces.bench

import studio.kernel.Lexicon
import studio.script.model.story.LayerKind

/** The words of the bench. A title may say each of them in its own way. */
internal object BenchWords {
    const val PLACE: String = "bench.place"
    const val PLACE_SECONDS: String = "bench.place.seconds"
    const val PLACE_MINUTES: String = "bench.place.minutes"
    const val LEVEL: String = "bench.level"
    const val MUTE: String = "bench.mute"
    const val BRING_BACK: String = "bench.back"

    private val english =
        mapOf(
            PLACE to "Place in the recording",
            PLACE_SECONDS to "{seconds} seconds",
            PLACE_MINUTES to "{minutes} minutes {seconds} seconds",
            layer(LayerKind.VOICE) to "Voice",
            layer(LayerKind.ROOM) to "Room",
            layer(LayerKind.BEHIND) to "Behind",
            LEVEL to "{level} percent",
            MUTE to "Turn off",
            BRING_BACK to "Bring back",
        )

    fun layer(kind: LayerKind): String = "bench.layer." + kind.name.lowercase()

    fun under(title: Lexicon): Lexicon = Lexicon.layered(Lexicon(english), title)
}

internal fun Lexicon.spokenPlace(ms: Long): String {
    val minutes = ms / MINUTE_MS
    val seconds = "${ms % MINUTE_MS / SECOND_MS}.${ms % SECOND_MS / TENTH_MS}".removeSuffix(".0")
    if (minutes == START) return text(BenchWords.PLACE_SECONDS, "seconds" to seconds)
    return text(BenchWords.PLACE_MINUTES, "minutes" to minutes.toString(), "seconds" to seconds)
}

private const val MINUTE_MS = 60_000L
