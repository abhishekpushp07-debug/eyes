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
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.Target

/** Null while nobody asks for an hour, and while he cannot open the paper. */
internal fun TitleSession.gaps(frame: SessionState): Ledgers.Gaps? {
    if (clockInputs(frame)?.intervals != true) return null
    val question = frame.interaction?.index ?: return null
    val pack = frame.view.pack ?: return null
    val artifact = pack.choiceDirection(question)?.get("artifact") ?: return null
    val paper = revealedFiles(frame)?.files?.singleOrNull { JsonPrimitive("log(${it.id.value})") == artifact }
    val hours = paper?.let(pack::registerHours) ?: return null
    return Ledgers.Gaps(question, paper.id, hours.stretches().toPersistentList())
}

/** The hour of each line, from the top down. */
internal fun EpisodePack.registerHours(file: FileDef): List<StoryClock>? = register(file)?.rows?.map { it.time }

/** A register lies in the pack of its episode, and nowhere else. */
internal fun EpisodePack.register(file: FileDef): FileContent.Log.Table? {
    val log = file.source as? FileContent.Log ?: return null
    if (log.origin != FileOrigin(header.season, header.episode)) return null
    val record = direction["log.${log.id}"]?.takeIf { it["id"] == JsonPrimitive(log.id) } ?: return null
    return FileContent.Log.Table.read(record)
}

/** Between two lines of the same minute there is nothing. */
internal fun List<StoryClock>.stretches(): List<Target.Time> =
    zipWithNext { above, below -> Target.Time(above, below) }.filter { it.from != it.to }

/** The day comes from the file, and an hour that goes backwards is the next day. */
internal fun List<StoryClock>.from(date: StoryDate): List<StoryInstant> {
    var last = StoryInstant(date, StoryClock(MIDNIGHT))
    return map { hour ->
        val here = StoryInstant(last.date, hour)
        last = if (here < last) here + DAY else here
        last
    }
}

private const val MIDNIGHT = 0
private const val DAY = 1_440L
