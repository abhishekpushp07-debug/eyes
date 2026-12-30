package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.IOException

/** One live session per slot of an installed title, even when multiple launchers share a file root. */
private object OpenTitles {
    private val leases = mutableSetOf<Pair<TitleId, Loader.Slot>>()

    fun take(
        id: TitleId,
        slot: Loader.Slot,
    ): Boolean = synchronized(leases) { leases.add(id to slot) }

    fun release(
        id: TitleId,
        slot: Loader.Slot,
    ) {
        synchronized(leases) { leases.remove(id to slot) }
    }
}

/** [stores] opens the folder of [slot]. */
@OptIn(ExperimentalVersionOverloading::class)
@Suppress("LongParameterList")
public class Loader(
    private val scope: CoroutineScope,
    private val source: PackSource,
    private val stores: (TitleId) -> AtomicStore,
    private val clock: WallClock,
    private val io: CoroutineDispatcher,
    private val dispatcher: CoroutineDispatcher? = null,
    private val seed: Long = 0L,
    private val autoSend: Boolean = false,
    private val debug: Boolean = false,
    @IntroducedAt("1.1")
    private val slot: Slot = Slot.Main,
) {
    /** The playthrough that a session owns. Each slot has a private folder, so a replay cannot reach the first save. */
    public enum class Slot { Main, Replay }

    public suspend fun open(titleId: TitleId): Outcome<TitleSession> {
        if (!OpenTitles.take(titleId, slot)) {
            return issue(ProblemCode.SAVE_SESSION_OPEN, "This title is already open")
        }
        var session: TitleSession? = null
        return try {
            val boot = withContext(io) { read(titleId) }
            when (boot) {
                is Outcome.Err -> {
                    boot
                }

                is Outcome.Ok -> {
                    val launched = launch(boot.value)
                    session = launched
                    launched.state.first { it.status != SessionStatus.BOOTING }
                    Outcome.Ok(launched)
                }
            }
        } finally {
            if (session == null) OpenTitles.release(titleId, slot)
        }
    }

    private fun launch(start: Start): TitleSession {
        val (title, storage, resume) = start
        storage.boot = resume
        storage.source = source
        storage.debug = debug
        storage.release = { OpenTitles.release(title.manifest.id, slot) }
        return TitleSession(
            scope = scope,
            title = title,
            pack = resume.pack,
            clock = clock,
            carry = resume.carry,
            seed = resume.seed,
            dispatcher = dispatcher,
            autoSend = autoSend,
            storage = storage,
        )
    }

    private suspend fun read(id: TitleId): Outcome<Start> =
        try {
            val store = stores(id)
            var fromBackup = false
            val loaded = if (store.exists()) store.load { fromBackup = true } else Outcome.Ok(null)
            val title = source.title(id)
            when {
                loaded is Outcome.Err -> {
                    loaded
                }

                title is Outcome.Err -> {
                    title
                }

                else -> {
                    val installed = checkNotNull(title.getOrNull())
                    val file = loaded.getOrNull()
                    if (installed.manifest.id != id || (file != null && file.titleId != id)) {
                        issue(ProblemCode.SAVE_CORRUPT, "Save belongs to another title")
                    } else {
                        source.restore(installed, file, seed).map {
                            Start(installed, SessionStorage(store, io), it.withRecoveryNotice(fromBackup))
                        }
                    }
                }
            }
        } catch (_: IOException) {
            issue(ProblemCode.SAVE_UNRECOVERABLE, "Cannot read the automatic save")
        }
}

private data class Start(
    val title: TitlePack,
    val storage: SessionStorage,
    val restored: Restored,
)

internal suspend fun PackSource.restore(
    title: TitlePack,
    file: SaveFile?,
    seed: Long,
): Outcome<Restored> {
    val manifest = title.manifest
    val season = manifest.seasons.firstOrNull()?.id ?: return issue(ProblemCode.PACK_WRONG_EPISODE, "Missing season")
    val finished = file?.season?.results?.size ?: INITIAL
    val current = file?.current
    val key = current?.key ?: EpisodeKey(manifest.id, season, finished.coerceAtLeast(FIRST))
    return if (key.title != manifest.id || key.episode < FIRST) {
        issue(ProblemCode.SAVE_CORRUPT, "Invalid saved episode")
    } else {
        when (val installed = episode(key)) {
            is Outcome.Err -> installed
            is Outcome.Ok -> begun(title, installed.value, file, seed) ?: rebuild(title, installed.value, file, seed)
        }
    }
}

/**
 * A corrected build must not cost him his evening: he finishes the episode in the edition in which he began it, and finds
 * its end as he left it as long as the next one has not begun.
 */
private suspend fun PackSource.begun(
    title: TitlePack,
    installed: EpisodePack,
    file: SaveFile?,
    seed: Long,
): Outcome<Restored>? {
    val edition = file?.playedIn(installed)?.takeIf { it.isNotEmpty() } ?: return null
    val key = installed.header.run { EpisodeKey(title.manifest.id, season, episode) }
    val pack = earlier(key, edition)?.takeIf { it.isEpisode(key) } ?: return null
    // An edition in which his answers do not play is as good as none. Then he starts the installed one again.
    val restored =
        rebuild(title, pack, file, seed).takeIf { it is Outcome.Ok && it.value.notice == null } ?: return null
    (this as? CachedPacks)?.begun = pack
    return restored
}

/** The edition of the episode on his screen, if it is not the installed one. */
private fun SaveFile.playedIn(installed: EpisodePack): String? {
    val now =
        current ?: return season.results
            .lastOrNull()
            ?.edition
            ?.takeIf { it != installed.header.structureHash }
    return now.structureHash.takeIf { now.update(installed) == Update.RESTART }
}

internal fun EpisodePack.isEpisode(key: EpisodeKey): Boolean =
    header.title == key.title && header.season == key.season && header.episode == key.episode

internal fun issue(
    code: ProblemCode,
    message: String,
): Outcome.Err = Outcome.Err(listOf(Problem(code, Severity.ERROR, message)))

private const val FIRST = 1
