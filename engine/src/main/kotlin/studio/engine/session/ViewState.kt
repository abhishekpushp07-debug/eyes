@file:UseSerializers(
    SavedThreadId::class,
)

package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.director.ItemsPrefix
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedThreadId
import studio.engine.world.EpisodeKey
import studio.kernel.ThreadId
import studio.script.model.ir.Target

@Serializable
public data class ScrollAnchor(
    val seq: Int,
    val offset: Int,
)

@Serializable
@OptIn(ExperimentalVersionOverloading::class)
public data class ViewState(
    @Serializable(with = SavedMap::class)
    val readThrough: PersistentMap<ThreadId, Int> = persistentMapOf(),
    val openThread: ThreadId? = null,
    @Serializable(with = SavedMap::class)
    val scroll: PersistentMap<ThreadId, ScrollAnchor> = persistentMapOf(),
    val route: String = "home",
    @Serializable(with = SavedList::class)
    val searches: PersistentList<String> = persistentListOf(),
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @IntroducedAt("1.2")
    val player: Player = Player(),
) {
    @Serializable
    @OptIn(ExperimentalSerializationApi::class)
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
    )

    public val coached: PersistentList<String> get() = player.coached
    public val draft: Draft? get() = player.draft
    public val pagePins: PersistentList<PagePin> get() = player.pagePins
    public val linePins: PersistentList<Target.Line> get() = player.linePins

    /** A save belongs to one title. The season and episode disambiguate reused page numbers. */
    @Serializable
    public data class PagePin(
        val season: String,
        val episode: Int,
        val number: Int,
    )

    @Serializable
    public data class Draft(
        val page: Int,
        @Serializable(with = SavedList::class)
        val words: PersistentList<String?>,
    )

    internal fun starting(key: EpisodeKey): ViewState {
        val prior = pagePins.filter { it.season == key.season.value && it.episode < key.episode }
        return ViewState(player = Player(coached, pagePins = prior.distinct().toPersistentList()))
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
        val boundary = items.binarySearchBy(mark) { it.seq }
        val count = if (boundary < START) boundary.inv() else boundary.inc()
        return items.size - count
    }
}

private const val START = 0
