@file:UseSerializers(ContactIdSerializer::class, FlagExprSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.script.model.ContactIdSerializer
import studio.script.model.ir.FlagExprSerializer

/** `book/watch.toml` as the writer types it. It never travels: each episode gets the [WatchTable] that is made of it. */
@Serializable
public data class WatchBook(
    val watch: List<ReadsAlong> = emptyList(),
    val device: List<OwnDevice> = emptyList(),
    val quote: List<Repeats> = emptyList(),
) {
    public companion object {
        public val TABLE: StoryTable<WatchBook> = StoryTable(WatchTable.NAME, serializer())
    }
}

/** Somebody reads along on an account or a phone that is not his. */
@Serializable
@Suppress("LongParameterList") // One row of the file, word by word.
public data class ReadsAlong(
    @Words(false) val id: String,
    val reader: ContactId,
    val through: ContactId,
    val way: WatchWay,
    /** Conversations by id, `app:<id>` for all of an app, `all` for everything he can reach this way. */
    @Words(false) val over: List<String>,
    /** The first line he reads. Without it he read along before the story began. */
    val from: StoryLine? = null,
    /** The first line he no longer reads. */
    val until: StoryLine? = null,
    val given: FlagExpr? = null,
    val past: Boolean = false,
    /** The line by which the player can find out when the phone itself shows nothing. */
    val told: StoryLine? = null,
    /** What the page of open devices calls it. */
    @Words val name: String = "",
    @Words val place: String = "",
)

/** A second device of the player's own. It stands on the same page, so that a row there is no verdict. */
@Serializable
@Suppress("LongParameterList")
public data class OwnDevice(
    @Words(false) val id: String,
    @Words val name: String,
    @Words val place: String = "",
    val from: StoryLine? = null,
    val until: StoryLine? = null,
    val given: FlagExpr? = null,
    /** Whoever holds it. It was in use when he last wrote. Without him the page knows no minute for it. */
    val by: ContactId? = null,
)

/** A line that repeats another one without quotation marks, or one whose quotation marks repeat nobody. */
@Serializable
public data class Repeats(
    val at: StoryLine,
    /** The line it repeats. Without it the words are nobody's, and nothing is asked. */
    val of: StoryLine? = null,
)
