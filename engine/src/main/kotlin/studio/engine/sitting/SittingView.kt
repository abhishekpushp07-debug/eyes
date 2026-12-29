package studio.engine.sitting

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import studio.engine.paper.WrittenPaper
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.Sitting

/** A sitting as far as it has been revealed. What may still be asked, shown or decided is not in here. */
@Suppress("LongParameterList")
public class SittingView internal constructor(
    public val id: String,
    public val name: String,
    public val kind: Sitting.Kind,
    public val seats: PersistentList<Sitting.Seat>,
    /** Who may ask and show now. */
    public val floor: ContactId?,
    /** Who spoke last. Null too when it was a number and he cannot know whose. */
    public val speaker: ContactId?,
    public val record: WrittenPaper,
    public val exhibits: PersistentList<Exhibit>,
    /** The open move of this sitting. A paper he may lay down comes before a question that is asked at the same time. */
    public val move: Move?,
    public val custody: Custody?,
    /** The outcome in the writer's words, once the sitting is over. */
    public val outcome: String?,
    /** What stands under a seat. Whoever is missing here is a figure without a name, until he speaks. */
    public val called: PersistentMap<ContactId, String>,
    /** The line of the record that a paper would answer now: the last thing the other side has said. */
    public val asked: Int?,
    /** What he saw and heard in the room and no clerk takes down, in its order. */
    public val asides: PersistentList<Aside>,
) {
    /** Something that happened after the first [after] lines of the record. */
    public class Aside internal constructor(
        public val after: Int,
        public val words: String,
    )

    /** A paper on the table. [mark] is its number in the record, for example `D-2`. */
    public class Exhibit internal constructor(
        public val mark: String,
        public val by: ContactId,
        public val item: Target,
        public val label: String,
    )

    public class Move internal constructor(
        public val ask: Int,
        public val kind: Sitting.MoveKind,
        public val voices: Int,
        /** The option that is taken when nobody says anything. */
        public val silence: Int?,
    )

    /** [left] counts story minutes down to the moment the person must be let go or brought before the bench. */
    public class Custody internal constructor(
        public val who: ContactId,
        public val until: StoryInstant,
        public val left: Int,
    )
}
