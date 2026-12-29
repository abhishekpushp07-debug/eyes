package studio.ui.phone.lock

import studio.ui.phone.lock.MemoryA11y.Action
import studio.ui.phone.lock.MemoryA11y.Button
import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Speech
import studio.ui.phone.lock.MidEpisodeReturn.*

/** One serialized visit. TimedReturn alone owns the screens and the final director selection. */
internal class AccessibleTimedReturn<H : Any>(
    saved: Saved,
    private val labels: Labels,
    heading: (Int) -> String,
    attach: () -> H?,
) {
    companion object {
        /** All reads are passive. Capture ResumeAccess.current with the receipt and the original timer. */
        fun <H : Any> deadline(
            saved: Saved,
            labels: Labels,
            resumed: () -> Boolean,
            remainingMs: () -> Long?,
            holdForReturn: () -> (() -> Boolean),
            run: () -> H?,
            pause: (H) -> Unit,
            confirm: (H) -> Boolean,
            restart: () -> H?,
        ): AccessibleTimedReturn<H>? {
            val ms = saved.windows.deadlineMs ?: return null
            if (ms <= 0 || saved.scene != null || saved.windows.spanMs != null || saved.windows.ring != null) return null
            fun selected() = resumed() && remainingMs() == ms
            fun paused() = selected() && run() == null
            if (!paused()) return null
            val view = AccessibleTimedReturn(saved, labels, { error("No scene on a chat deadline") }) start@{
                val publish = holdForReturn()
                // Capture the exact transition before any reentrant projection or lifecycle notification.
                val active = restart() ?: return@start null
                var accepted = false
                try {
                    if (!selected() || run() !== active || !confirm(active)) return@start null
                    accepted = selected() && run() === active && publish()
                    active.takeIf { accepted }
                } finally {
                    if (!accepted && run() === active) pause(active)
                }
            }
            view.pausedDeadline = ::paused
            view.releaseDeadline = holdForReturn()
            return view
        }
    }

    private var pausedDeadline: (() -> Boolean)? = null
    private var releaseDeadline: (() -> Boolean)? = null
    private val visit = TimedReturn(saved, labels.resume) {
        if (releaseDeadline?.invoke() == false) null else attach()
    }
    private val scene = saved.scene?.let { heading(it.headingId) }
    private val recap = buildList {
        if (saved.question != null) add(labels.question)
        if (saved.page != null) add(labels.page)
        if (scene != null) add(scene)
        if (isEmpty()) add(labels.phone)
    }

    init {
        require(recap.none { it.isBlank() } && labels.proceed.isNotBlank())
    }

    val screen get() = visit.screen
    val host get() = visit.host
    private var speaking: Speech? = null
    private var advancing = false
    private var offered: Button? = null
    val button get() = offered?.takeIf { pausedDeadline?.invoke() != false }

    private fun ready(): Boolean {
        if (advancing) return false
        if (pausedDeadline?.invoke() != false) return true
        cancel()
        return false
    }

    fun takeSpeech(): Speech? {
        if (!ready() || speaking != null || offered != null) return null
        val parts = when (val shown = screen) {
            is Recap -> recap
            is ResumeNotice -> listOf(shown.line)
            is Heading -> listOf(checkNotNull(scene))
            is Playing, Closed -> return null
        }
        return Speech(parts).also { speaking = it }
    }

    fun finish(speech: Speech, completed: Boolean): Boolean {
        if (speech !== speaking || !ready()) return false
        speaking = null
        if (completed) offered = Button(Action.Continue, labels.proceed)
        return true
    }

    fun perform(shown: Button): Boolean {
        if (shown !== offered || !ready()) return false
        // Consume before external selection. A refusal never leaves a live button.
        offered = null
        advancing = true
        var moved = false
        try {
            moved = visit.dismiss(screen)
            return moved
        } finally {
            // A lost hold or refused restart requires a new receipt check and a fresh hold.
            if (!moved && releaseDeadline != null) visit.cancel()
            advancing = false
        }
    }

    fun cancel(): Saved? {
        val saved = visit.cancel() ?: return null
        speaking = null
        offered = null
        return saved
    }

    fun revealNext(): Int? = visit.revealNext()
}
