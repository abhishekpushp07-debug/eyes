package studio.engine.director

import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.Graphemes
import studio.kernel.Split
import studio.kernel.ThreadId
import studio.script.model.PacingProfile
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

internal val PacingProfile.nudgeMs: Long get() = silenceMs

/**
 * A single banners op is one reveal. Commas inside a long banner are punctuation, not extra events. The same name may
 * head a chat on two phones: a line means the one [here].
 */
internal fun TitlePack.banners(
    context: Ctx,
    item: Item,
    here: (ThreadId) -> Boolean = { true },
): List<Notice> {
    val event = (item as? Item.Pill)?.event ?: return emptyList()
    if (event.kind != "banners") return emptyList()
    val list = event.fields["list"] ?: return emptyList()
    val lines =
        if ('"' in list) {
            Split.outsideQuotes(list).value.flatMap { part -> quoted.findAll(part).map { it.groupValues.last() } }
        } else {
            list.split(if (strongSeparator.containsMatchIn(list)) strongSeparator else comma)
        }
    return lines.mapIndexedNotNull { index, part ->
        val line = part.trim()
        if (line.isEmpty()) null else banner(context, line, item.seq, index, here)
    }
}

private fun TitlePack.banner(
    context: Ctx,
    line: String,
    seq: Int,
    part: Int,
    here: (ThreadId) -> Boolean,
): Notice {
    val label = line.substringBefore(':').trim()
    val sender = cast.resolve(label)
    val thread = bannerThread(label, sender?.id, here)
    val preview = Graphemes.take(line, PREVIEW)
    if (thread != null) {
        val kind = if (thread.kind == ThreadKind.GROUP) NoticeKind.GROUP else NoticeKind.MESSAGE
        return Notice(OpContext.InThread(thread.id), sender?.id, preview, kind, seq, part)
    }
    // The app labels an unaddressed line but is not its destination.
    val origin =
        when (context) {
            is OpContext.InThread -> {
                cast.threads
                    .firstOrNull { it.id == context.id }
                    ?.host
                    ?.let(OpContext::InApp)
            }

            else -> {
                context
            }
        }
    return Notice(origin ?: OpContext.InScene, null, preview, NoticeKind.BURST, seq, part)
}

private fun TitlePack.bannerThread(
    label: String,
    sender: ContactId?,
    here: (ThreadId) -> Boolean,
): ThreadDef? {
    val chats = cast.threads.filter { here(it.id) }
    return chats.firstOrNull { it.title == label || it.id.value == label }
        ?: chats.firstOrNull { it.kind == ThreadKind.CHAT && sender != null && sender in it.members }
}

private val quoted = Regex("\"([^\"]+)\"")
private val strongSeparator = Regex("""\s*(?:·|\||;|\n)\s*""")
private val comma = Regex("""\s*,\s*""")
private const val PREVIEW = 80

/** A late timer never nudges a new conversation or repeats the same request. */
internal fun Playback.nudge(ctx: Ctx) {
    if (current.mode != DirectorMode.WAITING_FOCUS || target != ctx || current.nudge != null) return
    current = current.copy(nudge = Nudge(ctx))
}
