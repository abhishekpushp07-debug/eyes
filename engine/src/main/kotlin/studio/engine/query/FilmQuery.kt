package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.director.RevealedWorld
import studio.engine.phone.hasHeld
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.choiceDirection
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.OpContext
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.WallClock
import studio.script.model.story.WallTable

/** The question on the screen and what its page opens: one film, two takes of one, or a wall. */
public class FilmQuestion internal constructor(
    public val asks: PersistentSet<Ask>,
    public val films: PersistentList<FilmDef>,
    public val wall: WallClock?,
) {
    /** What it wants pointed at. The form only: the place never leaves the engine. */
    public enum class Ask { MOMENT, STRETCH, THING, CAMERA, WAY, GAP }
}

/** Null until a message has shown the film, or the wall it belongs to. */
public fun SessionState.film(id: AssetId): FilmDef? {
    val pack = view.pack ?: return null
    val film = FilmTable.TABLE.of(pack)?.get(id) ?: return null
    return film.takeIf { view.shows(id) || view.shownWalls(pack).any { id in it.films } }
}

/** The film that this message brought. Null before it has come, and for every other message. */
public fun SessionState.film(
    thread: ThreadId,
    seq: Int,
): FilmDef? {
    val items = view.items(OpContext.InThread(thread))
    val row = items.getOrNull(items.binarySearchBy(seq) { it.seq }) as? Item.Bubble
    return (row?.body as? Body.Media)?.assets?.firstNotNullOfOrNull { film(it) }
}

/** Null until the wall was handed over. No name of a camera and no length is given out before. */
public fun SessionState.wall(id: String): WallClock? =
    view.pack?.let { pack -> view.shownWalls(pack).firstOrNull { it.wall.id == id } }

/** Null while no such question is open, or while anything its page would show has not come yet. */
public fun TitleSession.filmQuestion(frame: SessionState): FilmQuestion? =
    if (state.value === frame && frame.decisionContext != null) frame.filmQuestion() else null

/** Whether the open question is about this film, or a wall with it. True already while he may not answer yet. */
public fun SessionState.asksAbout(film: AssetId): Boolean = filmQuestion()?.clip(film) != null

/** Whether the player can point at this on the page. Whether it is right, only the question knows. */
internal fun TitleSession.visibleFilmTarget(
    frame: SessionState,
    target: Target,
): Boolean = filmQuestion(frame)?.canPoint(target) == true

private fun SessionState.filmQuestion(): FilmQuestion? {
    val prompt = interaction?.takeIf { it.tool == "film" } ?: return null
    val pack = view.pack ?: return null
    val (kind, names) = pack.artifact(prompt.index) ?: return null
    val films = if (kind == "film") names.map { film(AssetId(it)) ?: return null } else emptyList()
    val wall = if (kind == "wall") wall(names.single()) ?: return null else null
    val tried =
        view.raw.pending
            .attempt(prompt.index)
            .tried
    val open = pack.interactions[prompt.index].options.filterIndexed { index, _ -> index !in tried }
    val asks = open.flatMap { it.targets }.mapNotNull(::ask)
    return FilmQuestion(asks.toPersistentSet(), films.toPersistentList(), wall)
}

/** `film(a)`, `film(a,b)` or `wall(a)`, as the clock names its papers. */
private fun EpisodePack.artifact(index: Int): Pair<String, List<String>>? {
    val name = (choiceDirection(index)?.get("artifact") as? JsonPrimitive)?.content ?: return null
    val (kind, ids) = ARTIFACT.matchEntire(name)?.destructured ?: return null
    return (kind to ids.split(',')).takeIf { (_, all) -> all.size == ONE || (kind == "film" && all.size == TWO) }
}

private fun ask(target: Target): FilmQuestion.Ask? =
    when (target) {
        is Moment -> FilmQuestion.Ask.MOMENT
        is Stretch -> FilmQuestion.Ask.STRETCH
        is RegionAt -> FilmQuestion.Ask.THING
        is Target.Hotspot -> FilmQuestion.Ask.CAMERA
        is Target.Sequence -> FilmQuestion.Ask.WAY
        is SpanTarget -> FilmQuestion.Ask.GAP
        else -> null
    }

private fun FilmQuestion.canPoint(target: Target): Boolean =
    when (target) {
        is Moment -> clip(target.clip).holds(target.frame)
        is Stretch -> clip(target.clip).holds(target.to)
        is RegionAt -> clip(target.clip)?.shows(target) == true
        else -> wall?.holds(target) == true
    }

/** A question about a wall can also want something in one of its films. */
private fun FilmQuestion.clip(id: AssetId): FilmDef? = films.firstOrNull { it.id == id } ?: wall?.films?.get(id)

/** The last frame of a target is enough: no target begins before zero or after its own end. */
private fun FilmDef?.holds(last: Int): Boolean = this != null && last < size.frames

private fun FilmDef.shows(thing: RegionAt): Boolean = things.any { it.id == thing.region && it.at(thing.frame) != null }

private fun WallClock.holds(target: Target): Boolean =
    when (target) {
        is Target.Hotspot -> isCamera(target)
        is Target.Sequence -> target.items.size > ONE && target.items.all(::isCamera)
        is SpanTarget -> isInside(target)
        else -> false
    }

private fun WallClock.isCamera(target: Target): Boolean =
    target is Target.Hotspot && target.asset.value == wall.id && wall[target.region] != null

private fun WallClock.isInside(gap: SpanTarget): Boolean {
    val span = wall.span
    val ends = span.starts + (span.lengthMs + MINUTE_MS - ONE) / MINUTE_MS
    return gap.lane == wall.id && gap.from >= span.starts && gap.to <= ends
}

private fun RevealedWorld.shownWalls(pack: EpisodePack): List<WallClock> {
    val films = FilmTable.TABLE.of(pack) ?: FilmTable()
    val walls =
        WallTable.TABLE
            .of(pack)
            ?.walls
            .orEmpty()
    return walls.filter { came(it.item) }.map { told(WallClock(it, films)) }
}

/** A clock that the story has told of by now is set right, as if the player had done it. */
private fun RevealedWorld.told(clock: WallClock): WallClock =
    clock.wall.feeds
        .filter { it.camera.told?.let(::came) == true }
        .fold(clock) { set, feed -> set.shifted(feed, feed.camera.fastMs) }

/** A wall from an earlier episode has no operation here. */
private fun RevealedWorld.came(item: Int): Boolean = item < FIRST || playedAt(item) != null

private fun RevealedWorld.shows(film: AssetId): Boolean = bodies().any { it is Body.Media && film in it.assets }

private fun RevealedWorld.bodies(): Sequence<Body> =
    raw.cast.threads
        .asSequence()
        .filter { hasHeld(it.id) }
        .flatMap { items(OpContext.InThread(it.id)) }
        .mapNotNull { (it as? Item.Bubble)?.body }

private val ARTIFACT = Regex("""(film|wall)\(([^()]+)\)""")
private const val FIRST = 0
private const val ONE = 1
private const val TWO = 2
private const val MINUTE_MS = 60_000L
