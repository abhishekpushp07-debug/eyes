package studio.engine.query

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.choiceDirection
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import java.time.YearMonth

/** A fallback label cannot point at evidence outside the named artifact's revealed clock. */
internal fun TitleSession.visibleClockTarget(
    frame: SessionState,
    input: Input.Submit,
): Boolean {
    val pack = frame.view.pack ?: return false
    val binding = pack.choiceDirection(input.interaction) ?: return false
    val reference = (binding["artifact"] as? JsonPrimitive)?.content ?: return false
    val (kind, id) = ARTIFACT.matchEntire(reference)?.destructured ?: return false
    val target = input.target
    return when (kind) {
        "info" -> {
            frame.visibleInfoTarget(pack, id, target)
        }

        "pins" -> {
            frame.visiblePinTarget(pack, id, target)
        }

        else -> {
            val file = revealedFiles(frame)?.files?.singleOrNull { it.id.value == id } ?: return false
            pack.visibleFileTarget(kind, file, target)
        }
    }
}

private fun SessionState.visibleInfoTarget(
    pack: EpisodePack,
    id: String,
    target: Target,
): Boolean {
    val thread = ThreadId.of(id).getOrNull() ?: return false
    val page = view.raw.infoAt(pack, thread, view.revealed) ?: return false
    return when (target) {
        is InfoTarget -> page.target(target.row) == target
        is Target.Time -> page.dots().containsInterval(target)
        else -> false
    }
}

private fun VisibleInfo.dots(): List<StoryInstant> =
    buildList {
        if (!page.createdDated) add(page.createdOn)
        addAll(members.values.filterNotNull())
        for (entry in previous) {
            val added = entry.added ?: continue
            if (!entry.addedDated) add(added)
            if (!entry.removedDated) add(entry.removed)
        }
    }

private fun SessionState.visiblePinTarget(
    pack: EpisodePack,
    id: String,
    target: Target,
): Boolean {
    if (target !is Target.Pin) return false
    val required = id.split(',').map { PinId.of(it).getOrNull() ?: return false }
    if (target.id !in required || required.distinct().size != required.size) return false
    return visiblePins().held.containsAll(required) && required.all { key -> pack.pins.count { it.id == key } == FIRST }
}

private fun EpisodePack.visibleFileTarget(
    kind: String,
    file: FileDef,
    target: Target,
): Boolean {
    val date = file.details.date
    if (date.year !in FIRST..LAST_YEAR || date.month !in FIRST..LAST_MONTH) return false
    if (!YearMonth.of(date.year, date.month).isValidDay(date.day)) return false
    return when (kind) {
        "doc" -> documentTarget(file, target)
        "log" -> registerTarget(file, target)
        else -> false
    }
}

private fun EpisodePack.documentTarget(
    file: FileDef,
    target: Target,
): Boolean {
    val doc = file.source as? FileContent.Document ?: return false
    if (doc.origin != FileOrigin(header.season, header.episode)) return false
    if (direction["doc.${doc.id}"]?.get("id") != JsonPrimitive(doc.id)) return false
    return target is Target.Line && filePage(file).passages.any { it.first == target }
}

private fun EpisodePack.registerTarget(
    file: FileDef,
    target: Target,
): Boolean {
    val log = file.source as? FileContent.Log ?: return false
    if (log.origin != FileOrigin(header.season, header.episode)) return false
    val date = file.details.date
    val record = direction["log.${log.id}"] ?: return false
    if (record["id"] != JsonPrimitive(log.id)) return false
    val rows =
        FileContent.Log.Table
            .read(record)
            ?.rows ?: return false
    return when (target) {
        is Target.Time -> rows.map { StoryInstant(date, it.time) }.containsInterval(target)
        is LogRowTarget -> target.file == file.id && target.number in FIRST..rows.size
        else -> false
    }
}

/** Target.Time has no date. Both endpoints must be displayed in order on a span shorter than a day. */
private fun List<StoryInstant>.containsInterval(target: Target.Time): Boolean {
    if (size < PAIR || max() - min() >= DAY) return false
    val start = firstOrNull { it.clock == target.from } ?: return false
    val finish = firstOrNull { it.clock == target.to } ?: return false
    return start < finish
}

private val ARTIFACT = Regex("""(info|pins|log|doc)\(([^()]+)\)""")
private const val FIRST = 1
private const val PAIR = 2
private const val LAST_YEAR = 9_999
private const val LAST_MONTH = 12
private const val DAY = 1_440L
