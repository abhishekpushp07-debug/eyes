package studio.ui.phone.scene

import studio.kernel.StoryInstant
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup

/** Retain with the shell. Only a successful writer commit may stage a fresh return. */
internal class ReturnToPhone<C : Any>(private val shell: AwayScene, private val open: (C) -> Unit) {
    data class Timed<C : Any>(val notice: Arrival<C>, val at: StoryInstant) {
        val time: String get() = at.clock.format()
        val row = NoticeGroup(notice, 1)
    }

    class LockStack<C : Any> internal constructor(val rows: List<Timed<C>>)

    /** Expose presentation data without granting authority to resume through the lock. */
    class Receipt internal constructor(exit: AwayScene.Exit) {
        val departure = exit.departure
        val haptic = exit.haptic
        val searchNarration = exit.searchNarration
    }

    var stack: LockStack<C>? = null
        private set
    private var pendingExit: AwayScene.Exit? = null
    private var pendingCue = false

    /** Use the ordered, already accepted notices from the same return. Never regroup by conversation. */
    fun present(
        departure: Long,
        joinedInHand: Boolean,
        previousRoute: C,
        notices: List<Timed<C>>,
        requestCue: Boolean,
    ): Receipt? {
        val rows = buildList { addAll(notices) }
        val exit = shell.leave(departure, joinedInHand) ?: return null
        if (rows.isEmpty()) {
            if (shell.resume(exit)) open(previousRoute)
        } else {
            pendingExit = exit
            stack = LockStack(rows)
            pendingCue = requestCue
        }
        return Receipt(exit)
    }

    /** Claim before calling the host. An interrupted callback might already have played. */
    fun wakeAndCue(origin: LockStack<C>, request: () -> Unit) {
        if (stack !== origin || !pendingCue) return
        pendingCue = false
        request()
    }

    fun choose(origin: LockStack<C>, index: Int): Boolean {
        if (stack !== origin) return false
        val target = origin.rows.getOrNull(index)?.notice?.context ?: return false
        val exit = pendingExit ?: return false
        if (!shell.resume(exit)) return false
        pendingExit = null
        stack = null
        pendingCue = false
        open(target)
        return true
    }
}
