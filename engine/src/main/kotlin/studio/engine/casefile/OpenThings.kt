package studio.engine.casefile

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.CaseFile
import studio.script.model.story.Mark

/** What was promised on his road and has not come yet, oldest first, and then what he was asked and left lying. */
internal fun Book.openThings(): PersistentList<CaseFile.Question> =
    (owed() + chapters.lastOrNull()?.lying.orEmpty()).toPersistentList()

/**
 * Each evening brings its own part of a promise, so the parts are joined here. An evening that cannot be read any more may
 * have kept it. Then nobody knows, and the file does not say that it is owed.
 */
private fun Book.owed(): List<CaseFile.Question> =
    chapters
        .flatMap { it.promises }
        .groupBy { it.id }
        .mapNotNull { (id, parts) ->
            val words = parts.firstNotNullOfOrNull { it.words } ?: return@mapNotNull null
            val made = first(parts.flatMap { it.opens }) ?: return@mapNotNull null
            val question = CaseFile.Question(id, words, made.at)
            (made to question).takeIf { first(parts.flatMap { it.closes }) == null && isWhole(made.episode) }
        }.sortedBy { it.first }
        .map { it.second }

private fun Book.first(marks: List<Mark>): Place? = marks.mapNotNull(::reached).minOrNull()
