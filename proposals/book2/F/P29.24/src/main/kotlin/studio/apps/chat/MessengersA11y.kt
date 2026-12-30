package studio.apps.chat

import studio.apps.chat.list.Receipt
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip.Site
import studio.apps.chat.media.WaitingPhoto
import studio.engine.query.OptionView
import studio.kernel.StoryInstant

/** UI-thread semantics for one deadline occurrence. Wording comes from the host lexicon. */
internal class MessengersA11y(
    private val totalMs: Long,
    optionViews: List<OptionView>,
    passLabel: String,
    private val speech: Speech,
    private val resolve: (Decision) -> Boolean,
) {
    data class Speech(val openingWithCloseTime: String, val half: String, val lastFifth: String)

    sealed interface Decision {
        data class Choose(val index: Int) : Decision
        data object Timeout : Decision
    }

    class Action(val label: String, val enabled: Boolean = true, val invoke: () -> Boolean)

    private var live = true
    private var resolving = false
    private var next = 0
    private var remaining = totalMs

    init {
        require(totalMs >= 0)
    }

    // Keep the same physical option and tried state as the ordinary reply tray across rebinds.
    private val choices = optionViews.toList()
    val options = choices.map { option ->
        val enabled = !option.tried && option.index >= 0
        Action(option.label, enabled) {
            enabled && live && remaining > 0 && finish(Decision.Choose(option.index))
        }
    }
    val letTimePass = Action(passLabel, invoke = ::onTimeout)

    /** The matching timer event and the explicit action enter the same timeout path. */
    fun onTimeout(): Boolean = finish(Decision.Timeout)

    private fun finish(decision: Decision): Boolean {
        if (!live || resolving) return false
        resolving = true
        try {
            val accepted = resolve(decision)
            if (accepted) live = false
            return accepted
        } finally {
            resolving = false
        }
    }

    /** Advance before delivery so a reentrant callback cannot repeat the same announcement. */
    fun progress(remainingMs: Long, announce: (String) -> Unit) {
        if (!live || remainingMs !in 0..remaining) return
        remaining = remainingMs
        if (remaining == 0L) return
        val due = when {
            remaining <= totalMs / 5 -> 3
            remaining <= totalMs / 2 -> 2
            else -> 1
        }
        // A late first frame still needs the closing time. Skip reminders already in the past.
        if (next == 0) {
            next = due
            announce(speech.openingWithCloseTime)
        }
        while (live && remaining > 0 && next < due) {
            val words = if (next == 1) speech.half else speech.lastFifth
            next++
            announce(words)
        }
    }

    /** Rebind the same wait once. The former view and all its retained gestures are retired. */
    fun rebind(optionViews: List<OptionView> = choices, resolve: (Decision) -> Boolean): MessengersA11y? {
        if (!live) return null
        live = false
        return MessengersA11y(totalMs, optionViews, letTimePass.label, speech, resolve).also {
            it.next = next
            it.remaining = remaining
        }
    }

    /** One binding shared by the header and travelling bar. Only the owner commits a decision. */
    class Deadline(
        private val slot: DeadlineSlot,
        occurrence: Long,
        interaction: Int,
        totalMs: Long,
        remainingMs: Long,
        closesAt: StoryInstant?,
        passLabel: String,
        speech: (String?) -> Speech,
        restored: Boolean,
        private val announce: (String) -> Unit,
        private val resolve: (Any, Decision) -> Boolean,
    ) {
        val strip = slot.replace(occurrence, interaction, totalMs, remainingMs, closesAt)
        private var header: DeadlineSlot.Surface? = null
        private var pending: DeadlineSlot.Surface? = null
        private var held: Hold? = null
        private var selection: Hold? = null
        private var resolving = false
        private var question = MessengersA11y(totalMs, emptyList(), passLabel, speech(strip.titleLabel)) {
            false
        }
        private var run: Any? = null
        private var anchorMs = Long.MIN_VALUE
        private var remaining = remainingMs

        init {
            // Consume elapsed thresholds silently, even if restored at the very first frame.
            if (restored) question.progress(remainingMs) {}
        }

        val actions: MessengersA11y?
            get() = question.takeIf { run != null && it.live && header?.isCurrent(strip) == true }

        private val presented get() = held == null && pending?.isMounted(strip) != true && slot.isPresented(strip)

        private val waiting get() = strip.live && question.live && remaining > 0

        private inner class Hold {
            init {
                // The same warning always releases its prior hold before taking another.
                if (held != null) selection = null
                held = this
                slot.route(strip)?.dispose()
            }

            val active get() = held === this && waiting

            fun release(): Boolean {
                if (!active) return false
                // Also revoke a lower-level strip mount captured while the lock owned input.
                slot.route(strip)?.dispose()
                held = null
                return true
            }
        }

        /** Only for a host whose open callback already means the destination is visible. */
        fun holdForReturn(): () -> Boolean = Hold()::release

        /** Selection may queue navigation behind a director lock. Wait for the exact committed route. */
        inner class PhoneReturn<R : Any>(
            private val visibleRoute: () -> R?,
            private val publish: PhoneReturn<R>.(R) -> Unit,
        ) {
            private val hold = Hold().also { selection = it }
            private var target: R? = null
            private var owner: (() -> Boolean)? = null
            private val current get() = selection === hold && waiting

            /** An unbound offer cannot borrow a later recap, even if it opens on the same page. */
            fun opened(route: R, selected: () -> Boolean = { true }) {
                if (!current || target != null) return
                target = route
                if (selected() && current) owner = selected
            }

            /** A replacement may keep the same playing presenter while confirming Continue. */
            fun stillSelected(): Boolean {
                val selected = owner ?: return false
                if (!current) return false
                // A synchronous shell update cannot publish on an unfinished owner check.
                owner = null
                return try {
                    selected() && current
                } finally {
                    if (current) owner = selected
                }
            }

            /** Revoke this warning before host cancellation, even during a synchronous Continue. */
            fun dispose() {
                if (selection === hold) selection = null
                owner = null
                target = null
            }

            /** Call after synchronous navigation and after each subsequent shell update. */
            fun afterNavigation(): Boolean {
                val route = target ?: return false
                if (!hold.active || !stillSelected() || visibleRoute() != route) return false
                // The committed page read can synchronously withdraw this owner without changing the route.
                if (!stillSelected() || !hold.release()) return false
                publish(this, route)
                return true
            }
        }

        /** Capture on navigation. Publish the exact projection before speech can synchronously act on it. */
        inner class Publication(
            private val occurrence: Long,
            private val interaction: Int?,
            private val site: Site,
            rows: List<OptionView> = emptyList(),
        ) {
            private val route = if (held == null) slot.route(strip) else null
            private val options =
                if (route != null && site == Site.HEADER && interaction != null) rows.toList() else emptyList()

            fun present(acceptHeader: (DeadlineSlot.Surface) -> Boolean = { true }): DeadlineSlot.Surface? {
                val surface = route?.present(occurrence, interaction, site) ?: return null
                if (site == Site.HEADER) {
                    val expected = run
                    var accepted = false
                    pending = surface
                    try {
                        accepted = acceptHeader(surface) && expected === run && surface.isCurrent(strip)
                    } finally {
                        if (pending === surface) pending = null
                        if (!accepted) surface.dispose()
                    }
                    if (!accepted) return null
                    publishOptions(surface, options)
                }
                announceProgress()
                // Speech may synchronously retire this playback or mount another page.
                return surface.takeIf { it.isMounted(strip) }
            }

            fun dispose() {
                route?.dispose()
            }
        }

        /** A fresh mount owns one projection. Navigation revokes gestures before the next rows arrive. */
        fun publishOptions(source: DeadlineSlot.Surface, optionViews: List<OptionView>) {
            if (held != null || source === pending || source === header || !source.isCurrent(strip)) return
            val current = run
            question = question.rebind(optionViews) { dispatch(current, it) } ?: return
            header = source
        }

        // A synchronous owner callback can replace the rows or run before returning its decision.
        private fun dispatch(current: Any?, decision: Decision): Boolean {
            if (current == null || current !== run || resolving || !strip.running(current)) return false
            if (header?.isCurrent(strip) != true) return false
            resolving = true
            try {
                val accepted = resolve(current, decision)
                if (accepted) question.live = false
                return accepted
            } finally {
                resolving = false
            }
        }

        /** A late mount and a new run can arrive in either order. */
        fun announceProgress() {
            val current = run ?: return
            // Defer a fresh opening. Consume missed reminders silently while hidden.
            if (question.next == 0 && !presented) return
            // Navigation during a delayed announcement may replace the actions between two reminders.
            do {
                val view = question
                view.progress(remaining) { if (presented) announce(it) }
            } while (strip.live && current === run && view !== question)
        }

        /** Supply the current run after entry, pause or resume. Old gestures cannot follow a new run. */
        fun anchor(nowMs: Long, remainingMs: Long, activeRun: Any?) {
            if (!strip.live || !question.live || nowMs < anchorMs || remainingMs !in 0..remaining) return
            anchorMs = nowMs
            remaining = remainingMs
            val current = activeRun.takeIf { remainingMs > 0 }
            if (current !== run) {
                // Keep the lock closed. Only a fresh navigation may release a successor run.
                if (run != null) {
                    if (held != null && held === selection) Hold()
                    selection = null
                }
                question = checkNotNull(question.rebind { dispatch(current, it) })
                run = current
            }
            strip.anchor(nowMs, remainingMs, current)
            announceProgress()
        }

        /** Called on committed progress, never from draw. Speech may synchronously end the wait. */
        fun checkpoint(capturedRun: Any?, remainingMs: Long): String? {
            if (capturedRun == null || capturedRun !== run || remainingMs !in 0..remaining) return null
            if (!strip.live || !question.live) return null
            remaining = remainingMs
            val tick = strip.checkpoint(capturedRun, remainingMs)
            if (remainingMs == 0L) {
                run = null
                question.live = false
            } else {
                announceProgress()
            }
            return tick.takeIf { presented && capturedRun === run && question.live }
        }

        fun retire(onExit: () -> Unit = {}) {
            run = null
            question.live = false
            slot.close(strip, onExit)
        }
    }

    companion object {
        private val groups = Regex("""\p{Nd}+|[xX*•●…#×∗]+""")
        private val digit = Regex("""\p{Nd}""")

        /** Accept only the already masked display form. Never request the underlying number. */
        fun number(masked: String, hidden: String): String =
            groups.findAll(masked).joinToString(", ") { group ->
                digit.findAll(group.value).joinToString(" ") { it.value }.ifEmpty { hidden }
            }

        fun closedPhoto(
            bubble: WaitingPhoto.Bubble?,
            sender: String,
            unopened: (String) -> String,
            open: () -> Boolean,
        ): Action? = when (bubble?.preview) {
            null, WaitingPhoto.Preview.OPEN -> null
            WaitingPhoto.Preview.GLASS, WaitingPhoto.Preview.FLAT_TINT -> Action(unopened(sender), invoke = open)
        }

        fun tick(state: Receipt, sent: String, delivered: String, read: String): String = when (state) {
            Receipt.SENT -> sent
            Receipt.DELIVERED -> delivered
            Receipt.READ -> read
        }
    }
}
