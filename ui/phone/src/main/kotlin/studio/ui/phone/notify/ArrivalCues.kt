package studio.ui.phone.notify

import studio.engine.director.Cue
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** One owner per SessionNotices, retained when the display or lifecycle changes. */
internal class ArrivalCues(
    title: TitlePack,
) {
    private val kinds = NoticeKinds(title)
    private var generation = Long.MIN_VALUE
    private var last = Long.MIN_VALUE
    private var batch = Long.MIN_VALUE

    fun visible(
        frame: NoticeFrame,
        projectedAfter: Int? = null,
    ): CueKey? {
        if (frame.playback != generation) {
            generation = frame.playback
            last = Long.MIN_VALUE
            batch = Long.MIN_VALUE
        }
        if (frame.recap != null) return null
        frame.burst?.let { burst ->
            if (projectedAfter != null && burst.sequence <= projectedAfter) return null
            return tick(burst)
        }
        return single(frame, projectedAfter)
    }

    private fun single(
        frame: NoticeFrame,
        projectedAfter: Int?,
    ): CueKey? {
        val locked = frame.opening != null || frame.lock != null
        val row =
            (
                if (locked) {
                    frame.center.lockStack
                        .firstOrNull { projectedAfter == null || it.newest.context is NoticeTarget.External }
                        ?.newest
                } else {
                    frame.center.banner
                }
            ) ?: return null
        // The live stream owns every ordinary arrival, including messages inside an app.
        if (projectedAfter != null) {
            if (row.context !is NoticeTarget.External || row.sourceSequence <= projectedAfter) return null
        }
        if (frame.alreadyPlayed(row)) return null
        last = row.seq
        return CueKey(kind(row), if (locked) Situation.LOCKED else Situation.ELSEWHERE)
    }

    private fun NoticeFrame.alreadyPlayed(row: Arrival<NoticeTarget>): Boolean =
        row.seq <= last || (restoredThrough > NO_SAVED_ROWS && row.sourceSequence <= restoredThrough)

    private fun tick(burst: BurstFrame): CueKey? {
        val index = burst.lines.firstOrNull()?.index ?: return null
        val current = (burst.sequence.toLong() shl Int.SIZE_BITS) + index
        if (current <= batch) return null
        batch = current
        return CueKey(NoticeKind.BURST, Situation.ELSEWHERE)
    }

    fun focused(
        cue: Cue,
        state: SessionState,
    ): CueKey? {
        if (state.director.focus != cue.context || state.director.locked) return null
        val kind =
            when (cue.id) {
                "message.incoming" -> {
                    kinds.conversation(cue.context)
                }

                "member.removed" -> {
                    NoticeKind.REMOVAL
                }

                "call" -> {
                    val item = state.view.items(cue.context).lastOrNull() as? Item.Pill
                    kinds.callKind(item?.event?.kind) ?: return null
                }

                else -> {
                    return null
                }
            }
        return CueKey(kind, Situation.FOCUSED)
    }

    private fun kind(row: Arrival<NoticeTarget>): NoticeKind =
        when (val target = row.context) {
            is NoticeTarget.Reminder -> NoticeKind.REMINDER
            is NoticeTarget.External -> NoticeKind.APP
            is NoticeTarget.DismissBurst -> NoticeKind.BURST
            is NoticeTarget.Open -> kinds.callKind(row.glyph) ?: kinds.conversation(target.context)
        }
}

/** Shared classification for director cues and rendered notice rows. */
internal class NoticeKinds(
    title: TitlePack,
) {
    private val threads = title.cast.threads.associate { it.id to it.kind }

    fun conversation(context: OpContext): NoticeKind =
        when {
            context is OpContext.InApp -> NoticeKind.APP
            context is OpContext.InThread && threads[context.id] == ThreadKind.GROUP -> NoticeKind.GROUP
            else -> NoticeKind.DIRECT
        }

    fun callKind(glyph: String?): NoticeKind? =
        when (glyph) {
            "call.missed" -> NoticeKind.MISSED_CALL
            "call.dialing" -> NoticeKind.DIALING
            "call.ended" -> NoticeKind.CALL_ENDED
            else -> null
        }
}

private const val NO_SAVED_ROWS = 0
