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
        /** One paused chat deadline. The host reads only its exact receipt while it still owns the wait. */
        fun <H : Any> deadline(
            saved: Saved,
            labels: Labels,
            pausedMs: () -> Long?,
            holdForReturn: () -> (() -> Boolean),
            pause: (H) -> Unit,
            restart: () -> H?,
        ): AccessibleTimedReturn<H>? {
            val ms = saved.windows.deadlineMs ?: return null
            if (ms <= 0 || saved.scene != null || saved.windows.spanMs != null || saved.windows.ring != null) return null
            if (pausedMs() != ms) return null
            val view = AccessibleTimedReturn(saved, labels, { error("No scene on a chat deadline") }) start@{
                // Replace the released hold synchronously, before lifecycle callbacks can publish.
                val publish = holdForReturn()
                val active = restart() ?: return@start null
                if (publish()) active else {
                    pause(active)
                    null
                }
            }
            val release = holdForReturn()
            view.releaseDeadline = { pausedMs() == ms && release() }
            return view
        }
    }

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
    var button: Button? = null
        private set

    fun takeSpeech(): Speech? {
        if (advancing || speaking != null || button != null) return null
        val parts = when (val shown = screen) {
            is Recap -> recap
            is ResumeNotice -> listOf(shown.line)
            is Heading -> listOf(checkNotNull(scene))
            is Playing, Closed -> return null
        }
        return Speech(parts).also { speaking = it }
    }

    fun finish(speech: Speech, completed: Boolean): Boolean {
        if (speech !== speaking) return false
        speaking = null
        if (completed) button = Button(Action.Continue, labels.proceed)
        return true
    }

    fun perform(shown: Button): Boolean {
        if (shown !== button) return false
        // Consume before external selection. A refusal never leaves a live button.
        button = null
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
        button = null
        return saved
    }

    fun revealNext(): Int? = visit.revealNext()
}
