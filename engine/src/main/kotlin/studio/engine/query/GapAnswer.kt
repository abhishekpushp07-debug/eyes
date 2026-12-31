package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.choiceDirection
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.story.recordIn

/** Null while nobody asks for an hour, and while he cannot open the paper. */
internal fun TitleSession.gaps(frame: SessionState): Ledgers.Gaps? {
    val question = frame.interaction?.index ?: return null
    val (paper, hours) = askedRegister(frame) ?: return null
    return Ledgers.Gaps(question, paper.id, hours.stretches().toPersistentList())
}

/** Hours name no night. On a book of several nights only the very lines that a writer named count. */
internal fun TitleSession.ofAnotherNight(
    frame: SessionState,
    question: InteractionDef,
    answer: Target,
): Boolean {
    if (answer !is Target.Time || question.options.any { answer in it.targets }) return false
    val (paper, hours) = askedRegister(frame) ?: return false
    val lines = hours.from(paper.details.date)
    return lines.last() - lines.first() >= DAY
}

private fun TitleSession.askedRegister(frame: SessionState): Pair<FileDef, List<StoryClock>>? {
    if (clockInputs(frame)?.intervals != true) return null
    val question = frame.interaction?.index ?: return null
    val pack = frame.view.pack ?: return null
    val artifact = pack.choiceDirection(question)?.get("artifact") ?: return null
    val paper = revealedFiles(frame)?.files?.singleOrNull { JsonPrimitive("log(${it.id.value})") == artifact }
    return paper?.let { file -> pack.registerHours(file)?.let { file to it } }
}

/** The hour of each line, from the top down. */
internal fun EpisodePack.registerHours(file: FileDef): List<StoryClock>? = register(file)?.rows?.map { it.time }

/** A pack has its own registers, and of the earlier ones those that the ledger names. */
internal fun EpisodePack.register(file: FileDef): FileContent.Log.Table? {
    val log = file.source as? FileContent.Log ?: return null
    val record = direction[log.recordIn(header)]?.takeIf { it["id"] == JsonPrimitive(log.id) } ?: return null
    return FileContent.Log.Table.read(record)
}

/** Between two lines of the same minute there is nothing. */
internal fun List<StoryClock>.stretches(): List<Target.Time> =
    zipWithNext { above, below -> Target.Time(above, below) }.filter { it.from != it.to }

/** How many midnights lie before each line. An hour that goes backwards is the next day. */
internal fun List<StoryClock>.nights(): List<Int> {
    var night = FIRST
    return mapIndexed { line, hour ->
        if (line > FIRST && hour.minuteOfDay < get(line.dec()).minuteOfDay) night++
        night
    }
}

/** The day comes from the file. */
internal fun List<StoryClock>.from(date: StoryDate): List<StoryInstant> =
    zip(nights()) { hour, night -> StoryInstant(date, hour) + night * DAY }

private const val FIRST = 0
private const val DAY = 1_440L
