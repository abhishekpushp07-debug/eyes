package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.session.SessionState
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant

/** A paper that came out of play: rebuilt from the pack and the journal every time, never saved. */
@Suppress("LongParameterList")
public class WrittenPaper internal constructor(
    public val id: AssetId,
    public val kind: Kind,
    public val title: String,
    public val episode: EpisodeKey,
    public val lines: PersistentList<Line>,
    /** Absent while the paper is still being written. */
    public val signed: Signature? = null,
) {
    public enum class Kind { RECORD, STATEMENT, CHRONOLOGY, SPEECH }

    /**
     * [says] are the writer's tags of a composed line, for the ledger of who knows what. [mark] stands beside what somebody
     * did, not said: the numbers of the papers he laid down, or nothing between the quotes for an answer without a paper.
     * [called] stands on the paper before the name of [by]: the name the script used for the speaker here, or what the phone
     * shows for a number. Then there is no [by], for nobody may learn from this line who writes behind it.
     */
    @Suppress("LongParameterList")
    public class Line internal constructor(
        public val text: String,
        public val by: ContactId? = null,
        public val at: StoryInstant? = null,
        public val struck: Boolean = false,
        public val says: PersistentList<String> = persistentListOf(),
        public val mark: String? = null,
        public val called: String? = null,
    )

    public class Signature internal constructor(
        public val by: ContactId,
        public val at: StoryInstant?,
    )
}

/** Every paper the player's road has written, as far as he has seen it. */
public interface WrittenPapers {
    /** This episode's papers at this frame, the newest first. */
    public fun now(frame: SessionState): PersistentList<WrittenPaper>

    /** What he signed in finished episodes and the records of them, the newest first. */
    public suspend fun earlier(frame: SessionState): PersistentList<WrittenPaper>
}
