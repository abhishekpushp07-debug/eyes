@file:UseSerializers(
    SavedPhoneId::class,
    SavedThreadId::class,
)

package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.director.ItemsPrefix
import studio.engine.query.Timelines
import studio.engine.save.SavedDraftIndex
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedPhoneId
import studio.engine.save.SavedSet
import studio.engine.save.SavedThreadId
import studio.engine.vm.hasText
import studio.engine.world.EpisodeKey
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

@Serializable
public class ViewState(
    @Serializable(with = SavedMap::class)
    public val readThrough: PersistentMap<ThreadId, Int> = persistentMapOf(),
    public val openThread: ThreadId? = null,
    @Serializable(with = SavedMap::class)
    public val scroll: PersistentMap<ThreadId, ScrollAnchor> = persistentMapOf(),
    public val route: String = "home",
    @Serializable(with = SavedList::class)
    public val searches: PersistentList<String> = persistentListOf(),
) {
    // Keep the five original constructor, copy and destructuring fields binary-compatible.
    // Set the optional saved extension only while constructing a new value.
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public var player: Player = Player()
        private set

    public constructor(player: Player) : this() {
        this.player = player
    }

    public fun copy(
        readThrough: PersistentMap<ThreadId, Int> = this.readThrough,
        openThread: ThreadId? = this.openThread,
        scroll: PersistentMap<ThreadId, ScrollAnchor> = this.scroll,
        route: String = this.route,
        searches: PersistentList<String> = this.searches,
    ): ViewState = ViewState(readThrough, openThread, scroll, route, searches).also { it.player = player }

    @JvmSynthetic
    internal fun copy(player: Player): ViewState = copy().also { it.player = player }

    public operator fun component1(): PersistentMap<ThreadId, Int> = readThrough

    public operator fun component2(): ThreadId? = openThread

    public operator fun component3(): PersistentMap<ThreadId, ScrollAnchor> = scroll

    public operator fun component4(): String = route

    public operator fun component5(): PersistentList<String> = searches

    // Kotlin requires Any? on this inherited method. There is no new untyped entry point.
    @Suppress("PublicAny")
    override fun equals(other: Any?): Boolean =
        this === other ||
            (
                other is ViewState && readThrough == other.readThrough && openThread == other.openThread &&
                    scroll == other.scroll && route == other.route && searches == other.searches &&
                    player == other.player
            )

    override fun hashCode(): Int {
        var result = readThrough.hashCode()
        result = FACTOR * result + openThread.hashCode()
        result = FACTOR * result + scroll.hashCode()
        result = FACTOR * result + route.hashCode()
        result = FACTOR * result + searches.hashCode()
        return FACTOR * result + player.hashCode()
    }

    override fun toString(): String = "ViewState(route=$route, threads=${readThrough.size}, searches=${searches.size})"

    @Serializable
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    @Suppress("LongParameterList") // Append-only serialized fields preserve older player saves and callers.
    public data class Player(
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val coached: PersistentList<String> = persistentListOf(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val draft: Draft? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val pagePins: PersistentList<PagePin> = persistentListOf(),
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val linePins: PersistentList<Target.Line> = persistentListOf(),
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val infoPins: PersistentList<InfoTarget> = persistentListOf(),
        @IntroducedAt("1.2")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val dismissedNotices: PersistentList<Int> = persistentListOf(),
        /** Where the player laid each phone down. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val phones: PersistentMap<PhoneId, PhoneView> = persistentMapOf(),
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val rowPins: PersistentList<LogRowTarget> = persistentListOf(),
        /** Posts of other people's day that were opened, by their id. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedSet::class)
        val watched: PersistentSet<String> = persistentSetOf(),
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val reelAt: Int? = null,
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val callsThrough: Int? = null,
        /** What the player opened on somebody's phone, in order. No flag and no right answer may depend on it. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val looks: PersistentList<Look> = persistentListOf(),
        /**
         * What lies on a table before it is handed in, one part for each question. The first row of a part says whose
         * table it is: a [Target.Pick] with the number of the question. The rows behind it belong to that tool.
         */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val laid: PersistentList<Target> = persistentListOf(),
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val writing: Writing? = null,
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val ordering: Ordering? = null,
        /** The names after the last episode run once. Killed in the dark, they come again. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val creditsSeen: Boolean = false,
        /** What he keeps for himself that is neither a row nor a line, such as a distance he measured. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedList::class)
        val kept: PersistentList<Target> = persistentListOf(),
        /** What he calls the lines he kept, by the id of the pin. A line he gives back takes its name with it. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val names: PersistentMap<String, String> = persistentMapOf(),
        /** How he left the line on which he lays a night out. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val night: Timelines.Hand? = null,
    ) {
        // The codec reads any exception here as a damaged file, so the backup can take over.
        init {
            require(maxOf(phones.size, rowPins.size, watched.size) <= MAX_ENTRIES)
            require(maxOf(looks.size, laid.size, kept.size) <= MAX_ENTRIES && kept.none { it.hasText() })
            require(rowPins.all { it.number > START } && watched.all { it.isName() })
            require((reelAt ?: START) >= START && (callsThrough ?: START) >= START)
            require(names.size <= MAX_ENTRIES && names.all { (pin, name) -> pin.isName() && pinName(name) == name })
        }
    }

    /** How a phone was laid down. The app stands in [route], as in the view itself, and so do the calls and the reels he has seen on it. */
    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    public data class PhoneView(
        val route: String,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val thread: ThreadId? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val look: Target? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val callsThrough: Int? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val reelAt: Int? = null,
    ) {
        init {
            require(route.isName() && (reelAt ?: START) >= START && (callsThrough ?: START) >= START)
        }
    }

    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    public data class Look(
        val season: String,
        val episode: Int,
        val phone: PhoneId,
        val target: Target,
        /**
         * How often the phone had come before in this episode: one that comes twice is looked through twice.
         * No row, so that a message more in front changes nothing in an old save.
         */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val since: Int = START,
    ) {
        init {
            require(season.isName() && episode > START && since >= START)
        }
    }

    /** A statement that is not signed yet. [picked] has the form of the paper itself. */
    @Serializable
    public data class Writing(
        val ask: Int,
        @Serializable(with = SavedList::class)
        val picked: PersistentList<String>,
    ) {
        init {
            require(ask >= START && picked.size <= MAX_ENTRIES && picked.all { it.isName() })
        }
    }

    /** An order in the field: half finished without [given], else what was given and whether it went out. */
    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
    public data class Ordering(
        val ask: Int,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val target: Target? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val given: Boolean? = null,
    ) {
        init {
            require(ask >= START)
        }
    }

    public val coached: PersistentList<String> get() = player.coached
    public val draft: Draft? get() = player.draft
    public val pagePins: PersistentList<PagePin> get() = player.pagePins
    public val linePins: PersistentList<Target.Line> get() = player.linePins
    public val infoPins: PersistentList<InfoTarget> get() = player.infoPins

    /** A save belongs to one title. The season and episode disambiguate reused page numbers. */
    @Serializable
    public data class PagePin(
        val season: String,
        val episode: Int,
        val number: Int,
    )

    @Serializable
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class Draft(
        @Serializable(with = SavedDraftIndex::class)
        val page: Int,
        @Serializable(with = SavedList::class)
        val words: PersistentList<String?>,
        @IntroducedAt("1.3")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedDraftIndex::class)
        val selected: Int? = null,
    )

    internal fun starting(key: EpisodeKey): ViewState {
        val prior = pagePins.filter { it.season == key.season.value && it.episode < key.episode }
        val pages = prior.distinct().toPersistentList()
        val looks = player.looks.removingAll { it.season == key.season.value && it.episode >= key.episode }
        // All else points into one episode: its questions, its papers, its rows. What was seen stays seen.
        return ViewState(Player(coached, pagePins = pages, watched = player.watched, looks = looks))
    }

    public fun markRead(
        thread: ThreadId,
        seq: Int,
    ): ViewState {
        val previous = readThrough[thread] ?: Int.MIN_VALUE
        return if (seq > previous) copy(readThrough = readThrough.putting(thread, seq)) else this
    }

    public fun unread(
        thread: ThreadId,
        items: ItemsPrefix,
    ): Int {
        val mark = readThrough[thread] ?: return items.size
        val row = items.binarySearchBy(mark) { it.seq }
        return items.size - if (row < START) row.inv() else row.inc()
    }
}

private const val START = 0
private const val FACTOR = 31
internal const val MAX_ENTRIES = 4_096
private const val MAX_TEXT = 1_000

private fun String.isName(): Boolean = isNotBlank() && length <= MAX_TEXT
