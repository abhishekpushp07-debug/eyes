package studio.ui.phone.lock

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.pack.TitlePack
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.maskedNumber

/** An episode with a known day may deliberately have no opening clock. A row that only inherited midnight sets none. */
internal fun DirectorState.opening(
    view: RevealedWorld,
    selection: NoticeSelection<NoticeTarget>,
    openingDay: StoryDate?,
    firstAuthoredTime: StoryInstant?,
): ColdOpen<NoticeTarget>? {
    if (!locked || ending != null || lockText != null || revealed != view.revealed) return null
    val minute = firstAuthoredTime?.let { maxOf(it, view.storyClock ?: it) }
    val center = NotificationCenter<NoticeTarget>().advance(selection, START_MS)
    val first =
        center.lockStack
            .firstOrNull()
            ?.newest
            ?.context as? NoticeTarget.Open
    val nudged = first != null && nudge?.context == first.context
    return ColdOpen(minute, center.lockStack.toPersistentList(), nudged, openingDay = openingDay)
}

/** Start the UI sequence once, on the frame where the director completes its own end hold. */
internal fun DirectorState.beginEnding(
    nowMs: Long,
    sleep: SleepWake,
    sender: String,
    minute: StoryInstant? = null,
    title: TitlePack? = null,
): EndingStep<Unit>? {
    val end = ending ?: return null
    // Keep a written alias on screen. Only an exact public speaker prefix may disclose a face.
    val name = end.text.substringBefore(": ", missingDelimiterValue = "")
    val lock = title?.endingLock(name, minute) ?: EndingLock(minute)
    val line =
        if (lock.contact == null) {
            Arrival(revealed.toLong(), Unit, sender, end.text)
        } else {
            val label = if (lock.contact.kind == ContactKind.UNKNOWN_NUMBER) lock.contact.name else name
            Arrival(revealed.toLong(), Unit, label, end.text.substringAfter(": "))
        }
    val timing = EndingTiming(nowMs, sleep.sleepMs, sleep.arrivalMs)
    return EpisodeEnding(line, timing, lock = lock).advance(nowMs)
}

private fun TitlePack.endingLock(
    name: String,
    minute: StoryInstant?,
): EndingLock {
    val contact = cast.resolve(name) ?: return EndingLock(minute)
    if (contact.kind == ContactKind.UNKNOWN_NUMBER) {
        return EndingLock(minute, Contact(contact.id, maskedNumber(name), kind = contact.kind))
    }
    val photo =
        contact.avatar?.let { id ->
            val hash = assets[id.value]
            if (hash.isNullOrBlank()) null else PhoneImage(AssetRef(id.value, "image", false, hash = hash))
        }
    return EndingLock(minute, contact, photo)
}

internal fun EpisodeEnding<Unit>.advance(
    director: DirectorState,
    nowMs: Long,
): EndingStep<Unit> {
    if (stage == EndingStage.HELD && director.mode != DirectorMode.ENDED) return EndingStep(this)
    return advance(nowMs)
}

private const val START_MS = 0L

/** A scripted pause preserves the blocker and outstanding rows. The following scene stays hidden until unlock. */
internal fun DirectorState.midLock(
    view: RevealedWorld,
    center: NotificationCenter<NoticeTarget>,
): LockScreen<NoticeTarget>? {
    val text = lockText ?: return null
    if (!locked || ending != null || revealed != view.revealed) return null
    return LockScreen(
        view.storyClock,
        center.lockStack.toPersistentList(),
        lockText = text,
        openingDay = view.episodeDate,
    )
}
