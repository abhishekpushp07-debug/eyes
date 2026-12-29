package studio.engine.bench

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable

/** Everything a screen may ask about recordings that can be taken apart. */
public object Bench {
    /** What an ear catches of a sound: the sound itself, something without a name, or nothing. */
    public enum class Clarity { CLEAR, SMUDGE, SILENT }

    /** The faders from 0 to 100 and the turn of the head from -100, left, to 100, right. As it opens it is the plain note. */
    public data class Mix(
        val voice: Int = FULL,
        val room: Int = FULL,
        val behind: Int = FULL,
        val turn: Int = AHEAD,
    ) {
        public fun level(kind: LayerKind): Int =
            when (kind) {
                LayerKind.VOICE -> voice
                LayerKind.ROOM -> room
                LayerKind.BEHIND -> behind
            }.coerceIn(NOTHING, FULL)

        public fun with(
            kind: LayerKind,
            level: Int,
        ): Mix =
            when (kind) {
                LayerKind.VOICE -> copy(voice = level)
                LayerKind.ROOM -> copy(room = level)
                LayerKind.BEHIND -> copy(behind = level)
            }

        /** What the turned head leaves of a side, in hundredths. The near side and the middle stay whole. */
        public fun share(side: SoundSide): Int =
            when (side) {
                SoundSide.LEFT -> FULL - turn
                SoundSide.MIDDLE -> FULL
                SoundSide.RIGHT -> FULL + turn
            }.coerceIn(NOTHING, FULL)

        private companion object {
            const val NOTHING = 0
            const val AHEAD = 0
            const val FULL = 100
        }
    }

    /**
     * The recordings that a message of this episode has brought, in the order in which they came, and the hours whose source
     * has been shown. Null when [frame] is no longer the newest, and while the phone is locked or paused: keep what you had.
     */
    public fun revealed(
        session: TitleSession,
        frame: SessionState,
    ): SoundTable? = session.revealedSound(frame)

    /** The message that brought a recording: this is how a player tells two of them apart. */
    public data class Sent(
        val name: String,
        val at: StoryInstant?,
    )

    /** Null for a recording that no message has brought yet. */
    public fun sent(
        frame: SessionState,
        note: AssetId,
    ): Sent? = frame.view.sent(note)

    /** Whether the player has read the words of a voice note in this playback, so that the bench opens with words as well. */
    public fun readsNotes(
        session: TitleSession,
        frame: SessionState,
    ): Boolean = session.shownTranscripts.snapshot(frame).isNotEmpty()

    /** The kind of answer a question takes: where in the recording, from which side, when it began, or which other recording. */
    public enum class Form { MOMENT, SIDE, CLOCK, ROOMS }

    /** Null when the open question is not for the bench, or has only a list. */
    public fun form(
        session: TitleSession,
        frame: SessionState,
    ): Form? = session.benchForm(frame)

    /** "Here", in the 20 ms that [ms] lies in. How near is near enough only the question knows. */
    public fun moment(
        note: AssetId,
        ms: Long,
    ): Target = Moment(note, SoundBench.frameAt(ms))

    /** "From this side." By the clock it is [studio.script.model.story.SoundClock.answer], and another room is a `Target.File`. */
    public fun side(
        note: AssetId,
        side: SoundSide,
    ): Target = Target.Hotspot(note, side.name.lowercase())
}
