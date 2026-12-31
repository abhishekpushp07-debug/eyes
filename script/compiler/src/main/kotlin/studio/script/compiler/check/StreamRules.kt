package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Op
import studio.script.model.story.StoryLine
import studio.script.model.words.P63Words

/** A broadcast opens with a notice of its own app, and whatever its block names must be seen before it is over. */
internal object StreamRules : SeasonCheck {
    private const val FIRST = 1

    override fun check(input: SeasonInput): List<Problem> {
        val lines = SeasonLines(input)
        val words = StreamCounts.words(input)
        return input.episodes.mapNotNull { it.tables.of(StreamTable.TABLE) }.flatMap { table ->
            val streams = table.value.stream
            val faults = table.faults("stream", streams, ProblemCode.BIND_STREAM_CUE) { Broadcast(it, lines).fault() }
            faults +
                table
                    .faults("stream", streams, ProblemCode.BIND_STREAM_CUE) { uncounted(it, lines, words) }
                    .map { it.copy(severity = Severity.WARNING) }
        }
    }

    /** A part of a line begins with a number, and the phone names none: this story says "watching" in words of its own. */
    private fun uncounted(
        stream: StreamDef,
        lines: SeasonLines,
        words: StreamWords,
    ): Fault? {
        val told = stream.counts + StreamCounts.found(stream, lines, words)
        if (told.any { it.viewers != null }) return null
        for (line in StreamCounts.read(stream)) {
            val parts = lines.op(line).numbered().flatMap { (beat, text) -> text.split(" · ").map { beat to it } }
            val (beat, part) = parts.find { (_, text) -> StreamWords.begins(text) != null } ?: continue
            val known = words.viewers.joinToString(" or ") { "\"$it\"" }
            val says = "\"$part\" on ${lines.number(line)} is no number of viewers for the phone, which says $known"
            val where = if (beat == FIRST) "" else "beat = $beat, "
            val counts = "counts = [{ at = that line, ${where}viewers = ${StreamWords.begins(part)} }]"
            val own = "or your own word as ${P63Words.STREAM_WATCHING_COUNT} in lexicon.toml"
            return Fault("open", "$says. If so many watch, write $counts, $own")
        }
        return null
    }
}

private class Broadcast(
    private val stream: StreamDef,
    private val lines: SeasonLines,
) {
    private val ops = lines.ops(stream.open)
    private val open = stream.open.pc
    private val opens = lines.number(stream.open)
    private val cues =
        stream.captions.map { "captions" to it } + stream.effects.map { "effects" to it.at } +
            stream.counts.map { "counts" to it.at } +
            listOfNotNull(stream.end).map { "end" to it }

    fun fault(): Fault? = opening() ?: outside() ?: late() ?: silent()

    private fun opening(): Fault? {
        val app = lines.apps.first { it.id == stream.app }
        val text = lines.event(stream.open)
        val caption = stream.captions.find { lines.op(it) !is Op.Narrate }
        val notice = "${app.label} · "
        return when {
            app.kind != "stream" -> {
                Fault("app", "'${app.id}' has kind = \"${app.kind}\". A broadcast needs kind = \"stream\"")
            }

            !text.startsWith(notice) && !text.substringAfter(" · ").startsWith(notice) -> {
                Fault("open", "$opens is not a notice of ${app.label}, like * 21:04 · ${notice}Name is live")
            }

            caption != null -> {
                Fault("captions", "${lines.number(caption)} does not tell what the picture shows. $ROOM")
            }

            else -> {
                null
            }
        }
    }

    private fun outside(): Fault? {
        val until = open..(stream.end?.pc ?: ops.size)
        val (key, line) = cues.find { (_, line) -> line.pc !in until } ?: return null
        val ends = stream.end?.let { " and ends on ${lines.number(it)}" }.orEmpty()
        return Fault(key, "${lines.number(line)} is outside the broadcast, which opens on $opens$ends")
    }

    /** A scene in another place ends a broadcast, so what comes after it never shows. */
    private fun late(): Fault? {
        val scenes = ops.withIndex().mapNotNull { (pc, op) -> (op as? Op.Scene)?.let { pc to it.place } }
        val before = scenes.filter { it.first < open }
        val sure = before.findLast { passes(it.first, open) }
        val here = before.filter { sure == null || it.first >= sure.first }.map { it.second }
        for ((key, line) in cues) {
            val left =
                scenes.find { (pc, place) -> pc in open..line.pc && place !in here && passes(pc, line.pc) } ?: continue
            val scene = lines.number(stream.open.copy(pc = left.first))
            val says = "$scene goes to another place and ends the broadcast, so ${lines.number(line)} never shows"
            return Fault(key, says)
        }
        return null
    }

    /** A number for a part that the line does not have would never come. */
    private fun silent(): Fault? {
        val (at, beat) = stream.counts.find { it.beat !in FIRST..last(it.at) } ?: return null
        return Fault("counts", "${lines.number(at)} has no part $beat. Between its dots it has ${last(at)}")
    }

    private fun last(line: StoryLine): Int = lines.op(line).numbered().maxOfOrNull { (beat) -> beat } ?: FIRST

    /** Whether everybody who gets to [later] has been at [pc]. */
    private fun passes(
        pc: Int,
        later: Int,
    ): Boolean = ops.withIndex().none { (at, op) -> op is Op.JumpUnless && pc in at..<op.to && later !in at..<op.to }

    private companion object {
        const val FIRST = 1
        const val ROOM = "What people write in the room are messages and need no block"
    }
}
