package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.About
import studio.engine.query.CaseFile.Scene
import studio.engine.query.shownName
import studio.engine.query.visibleFragment
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.StoryDate
import studio.script.model.ir.Body

private const val NONE = 0
private const val ONE = 1
private const val SOME = 3
private const val MOST_SCENES = 6
private const val DAY_MS = 86_400_000L
private const val WEEK = 7
private const val MONTH = 30

/**
 * What he is reminded of when he comes back after [awayMs]: the more, the longer he was away, and never more than [most].
 * In the order of the story, and at most one scene for each of its days.
 */
public fun CaseFile.previously(
    awayMs: Long,
    most: Int = MOST_SCENES,
): PersistentList<Scene> {
    val days = awayMs / DAY_MS
    val count =
        when {
            days >= MONTH -> MOST_SCENES
            days >= WEEK -> SOME
            days >= ONE -> ONE
            else -> NONE
        }
    return scenes.take(minOf(count, most)).sortedBy { it.date.epochDay() }.toPersistentList()
}

/**
 * The scenes that matter most stand first: what he decided last, what is still open, what he proved last, and how he met
 * somebody of tonight. Then the next of each. No day has a second one, so one evening is never told in several ways.
 */
internal fun Book.scenes(open: List<CaseFile.Question>): PersistentList<Scene> {
    val wanted = listOf(chosen().asReversed(), open.mapNotNull(::waiting), held().asReversed(), meetings())
    return (NONE until wanted.maxOf { it.size })
        .flatMap { turn -> wanted.mapNotNull { it.getOrNull(turn) } }
        .distinctBy { it.date }
        .toPersistentList()
}

private fun Book.chosen(): List<Scene> {
    val closed = sealed().filter { it.opened == null }.map { it.given.answer }
    return scenes(About.DECIDED) { it.seal != null || !it.proves }.map {
        if (it.answer in closed) it.copy(about = About.SEALED, answer = null) else it
    }
}

private fun Book.held(): List<Scene> = scenes(About.PROVED) { it.holds }

private fun Book.scenes(
    about: About,
    which: (Given) -> Boolean,
): List<Scene> =
    chapters.flatMap { evening ->
        evening.answers.filter(which).map { given ->
            val place = evening.place(given.from)
            val context =
                evening.view.raw.pending
                    .attempt(given.answer.interaction)
                    .context
            val before = evening.rows.lastOrNull { it.context == context && it.item.seq < given.from }?.item
            scene(evening.date(place), about, given.answer.asked)
                .copy(at = place.at, answer = given.answer, media = before?.let(evening::picture))
        }
    }

private fun Book.waiting(question: CaseFile.Question): Scene? =
    question.since?.let { scene(it.date, About.OPEN, question.words).copy(at = it) }

/** What those who are there tonight wrote to him first of all. */
private fun Book.meetings(): List<Scene> {
    val met =
        chapters
            .flatMap { evening -> evening.company().filter { it.first.from == it.contact }.map { evening to it } }
            .distinctBy { it.second.contact }
    val tonight =
        chapters
            .lastOrNull()
            ?.company()
            .orEmpty()
            .map { it.contact }
    return met.filter { it.second.contact in tonight }.map { (evening, meeting) ->
        scene(meeting.date, About.MET, meeting.first.visibleFragment()).copy(
            at = meeting.place.at,
            from = title.cast.shownName(meeting.contact),
            media = evening.picture(meeting.first),
        )
    }
}

private fun Book.scene(
    date: StoryDate,
    about: About,
    words: String,
) = Scene(day(date), date, about, words)

/** The photograph or clip in a message. */
private fun Chapter.picture(row: Item): AssetId? {
    val media = (row as? Item.Bubble)?.body as? Body.Media ?: return null
    return media.assets.firstOrNull().takeIf { media.kind != "voice" }
}
