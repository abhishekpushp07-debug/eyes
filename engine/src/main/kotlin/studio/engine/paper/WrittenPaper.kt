package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.story.Sitting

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
    /** Only a record has one. */
    public val room: Room? = null,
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
        internal val says: PersistentList<String> = persistentListOf(),
        public val mark: String? = null,
        public val called: String? = null,
    )

    public class Signature internal constructor(
        public val by: ContactId,
        public val at: StoryInstant?,
    )

    /**
     * Who sat there, and in [called] what stood under each seat. Whoever is missing there was a figure without a name when he
     * saw the last of it, and no page that shows this paper may say who it was.
     */
    public class Room internal constructor(
        public val seats: PersistentList<Sitting.Seat>,
        public val called: PersistentMap<ContactId, String>,
    )
}
