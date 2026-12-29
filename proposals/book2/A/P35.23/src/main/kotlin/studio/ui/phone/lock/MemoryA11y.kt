package studio.ui.phone.lock

/** Bind the displayed buttons by identity on the UI thread. Keep the presenter across recomposition. */
internal object MemoryA11y {
    enum class Action { OpenPage, Back, OpenNotice, Continue }
    class Button(val action: Action, val label: String) {
        init {
            require(label.isNotBlank())
        }
    }

    // The notice adapter supplies NotifyA11y's banner and lock labels only when the notice is due.
    data class Arrival(val banner: String, val open: String) {
        init {
            require(banner.isNotBlank() && open.isNotBlank())
        }
    }

    data class Announcements(val opening: List<String>, val arrival: String?)

    class Opening(
        private val opening: EpisodeOpening,
        private val backLabel: String,
        private val describe: (EpisodeOpening.Notice) -> Arrival,
    ) {
        private val first = opening.screen as EpisodeOpening.Lock
        private var bound: EpisodeOpening.Screen = first
        private var intro = true
        private var due = first.notice
        private var arrival: Arrival? = null
        private var announced = false
        private var closed = false
        private var resolving = false

        var buttons: List<Button> = emptyList()
            private set

        init {
            require(backLabel.isNotBlank())
            arrival = due?.let(describe)
            refresh()
        }

        private fun refresh() {
            bound = opening.screen
            buttons = buildList {
                when (val screen = bound) {
                    is EpisodeOpening.Lock -> {
                        screen.chip?.let { add(Button(Action.OpenPage, it.label)) }
                        arrival?.let { add(Button(Action.OpenNotice, it.open)) }
                    }
                    is EpisodeOpening.ReadOnlyPage -> add(Button(Action.Back, backLabel))
                    EpisodeOpening.Opened -> Unit
                }
            }
        }

        fun advanceTo(storyMs: Long) {
            if (closed || resolving) return
            if (due == null) {
                if (bound !== opening.screen) return
                due = opening.advanceTo(storyMs)
            }
            val notice = due ?: return
            if (arrival != null) return
            resolving = true
            val labels = try {
                describe(notice)
            } finally {
                resolving = false
            }
            if (closed) return
            arrival = labels
            if (opening.screen is EpisodeOpening.Lock) refresh()
        }

        /** Queue these parts politely in order, including arrivals during a read-only visit. */
        fun announcements(): Announcements {
            val parts = buildList {
                if (!intro || closed) return@buildList
                add(first.storyDate)
                first.earlier?.let {
                    add(it.label)
                    add(it.line)
                }
                first.chip?.let { add(it.label) }
            }
            intro = false
            val banner = if (closed || announced) null else arrival?.banner
            if (banner != null) announced = true
            return Announcements(parts, banner)
        }

        fun perform(button: Button): Boolean {
            if (closed || resolving || bound !== opening.screen || buttons.none { it === button }) return false
            when (val shown = opening.screen) {
                is EpisodeOpening.Lock -> when (button.action) {
                    Action.OpenPage -> opening.openPage(shown) ?: return false
                    Action.OpenNotice -> opening.openNotice(shown) ?: return false
                    else -> return false
                }
                is EpisodeOpening.ReadOnlyPage -> if (!opening.back(shown)) return false
                EpisodeOpening.Opened -> return false
            }
            refresh()
            return true
        }

        fun close() {
            closed = true
            buttons = emptyList()
        }
    }

    data class Labels(
        val phone: String,
        val question: String,
        val page: String,
        val call: String,
        val resume: String,
        val proceed: String,
    )

    class Speech(val parts: List<String>)

    /** Capture ResumeAccess.current once. A new foreground visit needs a new return, even for the same route. */
    class Return(
        saved: MidEpisodeReturn.Saved,
        private val labels: Labels,
        heading: (Int) -> String,
        private val resumed: () -> Boolean,
        nowMs: () -> Long,
    ) {
        private val presenter = MidEpisodeReturn(saved, labels.resume, nowMs)
        private val scene = saved.scene?.let { heading(it.headingId) }
        private val recap = buildList {
            if (saved.question != null) add(labels.question)
            if (saved.page != null) add(labels.page)
            if (scene != null) add(scene)
            if (saved.windows.ring != null) add(labels.call)
            if (isEmpty()) add(labels.phone)
            // A ringing call alone has an answer window but no separate P35.15 resume screen.
            if (saved.windows.ring != null && !saved.windows.timed) {
                add(MidEpisodeReturn.ResumeNotice(labels.resume).line)
            }
        }

        init {
            require(recap.none { it.isBlank() } && labels.proceed.isNotBlank())
        }

        val screen get() = if (resumed()) presenter.screen else MidEpisodeReturn.Closed
        val playing get() = presenter.takeIf { screen is MidEpisodeReturn.Playing }
        private var speaking: Speech? = null
        private var offered: Button? = null
        val button get() = offered?.takeIf { resumed() }

        fun takeSpeech(): Speech? {
            if (speaking != null || button != null) return null
            val parts = when (val step = screen) {
                is MidEpisodeReturn.Recap -> recap
                is MidEpisodeReturn.ResumeNotice -> listOf(step.line)
                is MidEpisodeReturn.Heading -> listOf(checkNotNull(scene))
                is MidEpisodeReturn.Playing, MidEpisodeReturn.Closed -> return null
            }
            return Speech(parts).also { speaking = it }
        }

        // A cancelled reading can be retried. Only completed speech enables a fresh player action.
        fun finish(speech: Speech, completed: Boolean): Boolean {
            if (speaking !== speech) return false
            speaking = null
            if (!resumed()) return false
            if (completed) offered = Button(Action.Continue, labels.proceed)
            return true
        }

        fun perform(shown: Button): Boolean {
            if (button !== shown) return false
            offered = null
            return presenter.dismiss(screen)
        }

        fun suspendPlay(): MidEpisodeReturn.Saved? {
            val snapshot = presenter.suspendPlay()
            speaking = null
            offered = null
            return snapshot
        }
    }

    // Hub-only inputs from the selected finished row and its already filtered sheet.
    fun finished(number: Int, name: String, date: String?, ending: String?): List<String> =
        listOfNotNull(number.toString(), name, date, ending).filter { it.isNotBlank() }

    data class Decision(val time: String, val prompt: String, val choice: String)
    fun decisions(rows: List<Decision>): List<List<String>> =
        rows.map { listOf(it.time, it.prompt, it.choice) }
}
