package studio.surfaces.hearing

import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.InteractionView
import studio.engine.query.argumentFiles
import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.heldPins
import studio.engine.query.revealedPages
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target

/** A paper and what the engine knows it by: the whole thing, and every line that can be marked. */
internal class HisPaper(
    val paper: TablePaper,
    private val whole: Target,
    private val lines: List<Target> = emptyList(),
) {
    /** What is laid down: the marked line, or the whole paper. */
    fun tendered(mark: Int?): Target = mark?.let(lines::getOrNull) ?: whole

    /** The line that [target] is, or -1. */
    fun line(target: Target): Int = lines.indexOf(target)

    fun has(target: Target): Boolean = target == whole || target in lines
}

/** What he brought: the things he kept, then every document with lines. They lie there before anybody asks for one. */
internal fun TitleSession.hisPapers(
    frame: SessionState,
    pins: List<PinDef>,
): List<HisPaper> {
    val kept =
        frame.heldPins.map { id ->
            val pin = pins.firstOrNull { it.id == id }
            val target = Target.Pin(id)
            HisPaper(TablePaper(target.toString(), pin?.title ?: id.value, pin?.description.orEmpty()), target)
        }
    val written =
        revealedPages(frame).filter { it.passages.isNotEmpty() }.map { page ->
            val whole = Target.File(page.file.id)
            val lines = page.passages.map { it.second }.toPersistentList()
            HisPaper(
                TablePaper(whole.toString(), page.file.details.name, lines = lines),
                whole,
                page.passages.map { it.first },
            )
        }
    return kept + written
}

/** Something he fetched from the phone. A message comes with the name of its chat as the heading. */
internal fun TitleSession.fetched(
    frame: SessionState,
    question: InteractionView,
    target: Target,
): HisPaper? {
    val names = argumentView(frame, question)?.evidence.orEmpty()
    val message = target as? Target.Message
    val source = if (message == null) target else Target.Thread(message.thread)
    val title =
        names.firstOrNull { it.first == source }?.second
            ?: argumentFiles(frame)
                .firstOrNull { Target.File(it.file.id) == source }
                ?.file
                ?.details
                ?.name
            ?: return null
    return HisPaper(TablePaper(target.toString(), title, message?.fragment.orEmpty()), target)
}

/** The same out of the save, which knows a message by its row alone: it comes as it reads now. */
internal fun TitleSession.fetchedAgain(
    frame: SessionState,
    question: InteractionView,
    thing: Target,
): HisPaper? {
    val message = thing as? Target.Message ?: return fetched(frame, question, thing)
    val now = message.row?.let { argumentMessage(frame, message.thread, it) } ?: return null
    return fetched(frame, question, now)
}

/** Whether a message he fetched stands in his phone as he fetched it. Everything else he brought stays his. */
internal fun TitleSession.stillSays(thing: Target): Boolean {
    val message = thing as? Target.Message ?: return true
    val row = message.row ?: return true
    return argumentMessage(state.value, message.thread, row) == message
}
