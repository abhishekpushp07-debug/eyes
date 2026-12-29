package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.blocks
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.OwnDevice
import studio.script.model.story.WatchBook

/** Where a line names a device of the player and a minute, the page of devices must not say another one. */
internal object DeviceMinutes : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val devices =
            input.books
                .of(WatchBook.TABLE)
                ?.value
                ?.device ?: return emptyList()
        // One that is let in on the way was in use then, and the line that lets it in says when.
        return devices.filter { it.from == null }.flatMap { device -> input.episodes.flatMap { lies(it, device) } }
    }

    private fun lies(
        episode: LoweredEpisode,
        device: OwnDevice,
    ): List<Problem> =
        episode.pack.ops.withIndex().mapNotNull { (pc, op) ->
            val said = op.minuteOf(device.name) ?: return@mapNotNull null
            val holder = device.by
            val shown = if (holder == null) emptySet() else episode.pack.lastWords(holder, pc) ?: return@mapNotNull null
            if (said in shown) return@mapNotNull null
            val page = shown.joinToString(" or ").ifEmpty { "no minute" }
            val cure = "It is the last thing that its holder wrote before this line, and 'by' says who holds it"
            val words = "'${device.name}' was last active at $said here, but the page of devices says $page. $cure"
            Problem(WatchCodes.ROW, Severity.WARNING, words, episode.sources.refs[pc])
        }

    /** The first time of day behind the name of the device. */
    private fun Op.minuteOf(name: String): String? {
        val words =
            (this as? Op.Sys)
                ?.event
                ?.fields
                ?.values
                ?.firstOrNull { name in it } ?: told
        if (name !in words) return null
        return TIME.find(words.substringAfter(name))?.destructured?.let { (hour, minute) -> "$hour:$minute" }
    }

    /** Every minute at which he can have written last before [pc]. Null when an answer lets him write: it may come at any time. */
    private fun EpisodePack.lastWords(
        person: ContactId,
        pc: Int,
    ): Set<String>? {
        val blocks = ops.blocks()
        val minutes = mutableSetOf<String>()
        for (before in ops.indices.take(pc).asReversed()) {
            val op = ops[before]
            if (op is Op.Ask &&
                interactions[op.interaction].options.any { way -> way.outcome.any { it.isBy(person) } }
            ) {
                return null
            }
            if (!op.isBy(person)) continue
            minutes += (op as Op.Say).at?.clock?.format() ?: return null
            // A line that everybody sees hides all that came before it.
            if (blocks[before] == null || blocks[before] == blocks[pc]) break
        }
        return minutes
    }

    private fun Op.isBy(person: ContactId): Boolean = (this as? Op.Say)?.from == person

    private val TIME = Regex("""\b([01]\d|2[0-3])[.:]([0-5]\d)\b""")
}
