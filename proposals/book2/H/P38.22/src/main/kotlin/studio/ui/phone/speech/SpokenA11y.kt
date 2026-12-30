package studio.ui.phone.speech

import studio.ui.phone.speech.SpokenA11yHost.Signal
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.startCoroutine

/** Apply commands in order on one UI thread. Stop must silence its target before the next command. */
internal class SpokenA11y(
    private var readerOn: Boolean,
    private var soundOn: Boolean,
    private val waitForDisplay: Boolean = false,
) {
    data class Line(
        val occurrence: Long,
        val caption: String,
        val voiced: Boolean,
        val sounds: List<String> = emptyList(),
    )

    enum class Part { SOUND, LINE }

    sealed interface Command
    // Visual updates must not independently trigger live announcements or move accessibility focus.
    data class Display(val occurrence: Long, val part: Part, val text: String) : Command
    sealed interface Playback : Command {
        val occurrence: Long
    }
    class ReadPolitely(override val occurrence: Long, val part: Part, val text: String) : Playback
    class PlayVoice(override val occurrence: Long) : Playback
    data class Stop(val playback: Playback) : Command

    private var line: Line? = null
    private var nextSound = 0
    private var active: Playback? = null
    var pending: Line? = null
        private set

    fun present(next: Line): List<Command> {
        val old = active
        if (!queue(next)) return emptyList()
        return if (old == null) begin() else listOf(Stop(old)) + begin()
    }

    // Occurrences increase on every new presentation, even if the player revisits the same text.
    fun queue(next: Line): Boolean {
        if (line?.let { it.occurrence >= next.occurrence } == true) return false
        val copy = next.copy(sounds = next.sounds.toList())
        require(copy.caption.isNotBlank() && copy.sounds.none { it.isBlank() })
        active = null
        line = copy
        nextSound = 0
        pending = copy
        return true
    }

    // Resolve reader and sound settings at the first display, after any previous output has gone silent.
    fun begin(soundCaptions: Boolean = true): List<Command> {
        val current = pending ?: return emptyList()
        pending = null
        if (!soundCaptions) nextSound = current.sounds.size
        return buildList { advance(current) }
    }

    // A host can lose its surface in display(). Decide speech only when that surface is available.
    fun displayed(item: Display): List<Command> = buildList { advance(checkNotNull(line), item) }

    private fun MutableList<Command>.advance(current: Line, shown: Display? = null) {
        var item = shown
        while (true) {
            if (item == null) {
                item = if (nextSound < current.sounds.size) {
                    Display(current.occurrence, Part.SOUND, current.sounds[nextSound++])
                } else {
                    Display(current.occurrence, Part.LINE, current.caption)
                }
                add(item)
                if (waitForDisplay) return
            }
            when {
                item.part == Part.LINE && soundOn && current.voiced -> start(PlayVoice(current.occurrence))
                readerOn -> start(ReadPolitely(current.occurrence, item.part, item.text))
                item.part == Part.SOUND -> {
                    item = null
                    continue
                }
            }
            return
        }
    }

    private fun MutableList<Command>.start(playback: Playback) {
        active = playback
        add(playback)
    }

    // An unstarted voice can return to the already shown caption for a new settings decision.
    fun defer(voice: PlayVoice): Display {
        check(active === voice)
        active = null
        return Display(voice.occurrence, Part.LINE, checkNotNull(line).caption)
    }

    // Return the exact playback object once speech has ended, not when it is merely queued.
    fun finished(playback: Playback): List<Command> {
        if (active !== playback) return emptyList()
        active = null
        return buildList {
            if (playback is ReadPolitely && playback.part == Part.SOUND) advance(checkNotNull(line))
        }
    }

    fun output(readerOn: Boolean, soundOn: Boolean, started: Playback? = null): List<Command> {
        this.readerOn = readerOn
        this.soundOn = soundOn
        val playing = active ?: return emptyList()
        val enabled = when (playing) {
            is PlayVoice -> soundOn
            is ReadPolitely -> readerOn
        }
        if (enabled) return emptyList()
        // Keep the interrupted token current until its cut completes, then use the latest settings.
        return if (playing === started) listOf(Stop(playing)) else unavailable(playing)
    }

    fun unavailable(playback: Playback): List<Command> = when {
        playback is PlayVoice -> voiceUnavailable(playback)
        active === playback -> listOf(Stop(playback)) + finished(playback)
        else -> emptyList()
    }

    fun voiceUnavailable(voice: PlayVoice): List<Command> {
        if (active !== voice) return emptyList()
        active = null
        return buildList {
            add(Stop(voice))
            if (readerOn) start(ReadPolitely(voice.occurrence, Part.LINE, checkNotNull(line).caption))
        }
    }

    fun skip(occurrence: Long): List<Command> {
        if (pending?.occurrence == occurrence) pending = null
        val playing = active?.takeIf { it.occurrence == occurrence } ?: return emptyList()
        active = null
        return listOf(Stop(playing))
    }
}

/**
 * UI-thread bridge. Call ended with the exact token only after speech ends or a cut has fallen silent.
 * A synchronous callback from emit may change what is wanted before the next command is sent.
 */
internal class SpokenA11yHost(
    readerOn: Boolean,
    soundOn: Boolean,
    output: Output,
    private val sample: (() -> Settings)? = null,
) {
    data class Settings(val readerOn: Boolean, val soundOn: Boolean, val soundCaptions: Boolean)

    enum class Signal(val silent: Boolean) {
        FINISHED(true), CANCELLED(true), NOT_STARTED(true), FAILED(false), AUDIO_FOCUS_LOST(false)
    }

    interface Output {
        fun display(command: SpokenA11y.Display)
        fun start(token: SpokenA11y.Playback, report: (Signal) -> Unit)
        fun cut(token: SpokenA11y.Playback, silent: () -> Unit)

        // True only if the dispatcher can still prevent this exact start from reaching the player.
        fun withdrawQueued(voice: SpokenA11y.PlayVoice): Boolean = false

        // Nonblocking. Return null unless the exact token has a known outcome, including any queued audio.
        fun status(token: SpokenA11y.Playback): Signal? = null
    }

    constructor(readerOn: Boolean, soundOn: Boolean, emit: (SpokenA11y.Command) -> Unit) :
        this(readerOn, soundOn, object : Output {
            override fun display(command: SpokenA11y.Display) = emit(command)
            override fun start(token: SpokenA11y.Playback, report: (Signal) -> Unit) = emit(token)
            override fun cut(token: SpokenA11y.Playback, silent: () -> Unit) = emit(SpokenA11y.Stop(token))
        })

    private class Active(val token: SpokenA11y.Playback, val output: Output, var version: Long)
    private val defaultOutput = output
    private var surface = output
    private var current: Long? = null
    private var attached = true
    private var attachmentVersion = 0L

    // Visual timing can outlive the reader token, even with the reader disabled.
    fun isCurrent(occurrence: Long): Boolean = current == occurrence

    // Keep the old request reachable for cuts and probes while its surface cannot take new output.
    fun setAttached(occurrence: Long, attached: Boolean) {
        if (!isCurrent(occurrence) || this.attached == attached) return
        this.attached = attached
        attachmentVersion++
        if (attached) reconcile() else drain()
    }

    private val policy = SpokenA11y(readerOn, soundOn, waitForDisplay = true)
    private var display: SpokenA11y.Display? = null
    private var shown = false
    private var wanted: SpokenA11y.Playback? = null
    private var playing: Active? = null
    private var completed: Signal? = null
    private var probeRequested: Active? = null
    private var stopping = false
    private var draining = false
    private var settings = Settings(readerOn, soundOn, soundCaptions = true)
    private var settingsVersion = attachmentVersion
    private var sampleFailed = false

    // Share the host across surfaces. A replacement can arrive while the old surface is still fading.
    fun present(line: SpokenA11y.Line, output: Output = defaultOutput) {
        if (!policy.queue(line)) return
        current = line.occurrence
        sampleFailed = false
        attached = true
        display = null
        wanted = null
        surface = output
        drain()
    }

    fun skip(occurrence: Long) {
        if (current == occurrence) {
            current = null
            attached = true
        }
        if (display?.occurrence == occurrence) display = null
        apply(policy.skip(occurrence))
    }

    fun output(readerOn: Boolean, soundOn: Boolean, soundCaptions: Boolean = settings.soundCaptions) =
        output(Settings(readerOn, soundOn, soundCaptions))

    private fun output(next: Settings) {
        settings = next
        settingsVersion = attachmentVersion
        // After a failed sample, only the next occurrence can authorize playback again.
        apply(policy.output(next.readerOn, next.soundOn && !sampleFailed, playing?.token))
    }

    fun voiceUnavailable(voice: SpokenA11y.PlayVoice) = receive(voice, Signal.FAILED)

    // A bare silence acknowledgement after a cut says nothing about how much was heard.
    fun ended(token: SpokenA11y.Playback) =
        receive(token, if (wanted === token) Signal.FINISHED else Signal.CANCELLED)

    // One independent observation after a possible missed callback. Elapsed time cannot prove silence.
    fun reconcile() {
        probeRequested = playing
        drain()
    }

    private fun receive(token: SpokenA11y.Playback, signal: Signal) {
        if (playing?.token !== token) return
        when (signal) {
            Signal.AUDIO_FOCUS_LOST, Signal.FAILED -> {
                // A retry can lose permission even after an inline withdrawal acknowledgement.
                if (signal == Signal.FAILED || token is SpokenA11y.PlayVoice) apply(listOf(SpokenA11y.Stop(token)))
                return
            }
            Signal.FINISHED, Signal.CANCELLED, Signal.NOT_STARTED -> if (completed != null) return
        }
        completed = signal
        drain()
    }

    // An inline surface change invalidates the snapshot even if the surface is already back.
    private fun refresh(occurrence: Long): Boolean {
        val read = sample ?: return true
        if (sampleFailed) return true
        val version = attachmentVersion
        val beforeRead = settings
        val fresh = speechReply(read)
        if (!isCurrent(occurrence)) return false
        // Losing the surface invalidates a snapshot, but cannot undo a failure for this occurrence.
        if (fresh == null) {
            sampleFailed = true
            // Fail silent for this line without overwriting the player's sound-caption preference.
            output(settings)
            return attached
        }
        if (!attached) return false
        // An inline notification wins only if it came from the latest attachment.
        if (settings !== beforeRead) return settingsVersion == attachmentVersion
        if (version != attachmentVersion) return false
        output(fresh)
        return true
    }

    private fun complete(token: SpokenA11y.Playback, signal: Signal) {
        val mayContinue = when (token) {
            is SpokenA11y.ReadPolitely -> token.part == SpokenA11y.Part.SOUND
            is SpokenA11y.PlayVoice -> signal != Signal.FINISHED
        }
        // Settings notifications can lag a description or fade. Keep the old token until the read returns.
        if (mayContinue && isCurrent(token.occurrence) && !refresh(token.occurrence)) return
        playing = null
        completed = null
        stopping = false
        if (wanted === token) wanted = null
        apply(if (signal == Signal.FINISHED) policy.finished(token) else policy.unavailable(token))
    }

    private fun apply(commands: List<SpokenA11y.Command>) {
        for (command in commands) {
            when (command) {
                is SpokenA11y.Display -> {
                    display = command
                    shown = false
                }
                is SpokenA11y.Playback -> wanted = command
                is SpokenA11y.Stop -> if (wanted === command.playback) wanted = null
            }
        }
        drain()
    }

    private fun drain() {
        if (draining) return
        draining = true
        try {
            while (true) {
                // A start or cut can request recovery inline. Coalesce until its exact request has been checked.
                val probe = probeRequested
                if (probe != null && probe === playing) {
                    probe.output.status(probe.token)?.let { receive(probe.token, it) }
                }
                probeRequested = null
                val result = completed
                if (result != null) {
                    val token = checkNotNull(playing).token
                    if (!attached && isCurrent(token.occurrence)) return
                    complete(token, result)
                    continue
                }
                if (stopping) return
                val current = playing
                val next = wanted
                val pending = policy.pending
                val item = display
                when {
                    current != null -> {
                        if (current.token === next) {
                            if (current.version == attachmentVersion || next !is SpokenA11y.PlayVoice) return
                            // Withdrawal can replace the surface or finish the old request inline.
                            val withdrawn = current.output.withdrawQueued(next)
                            if (!withdrawn) {
                                // Process an inline reconnect's probe without repeating this withdrawal.
                                current.version = attachmentVersion
                                continue
                            }
                            if (wanted !== next) {
                                // The queued start is silent, but focus loss or a cut revoked the retry.
                                receive(next, Signal.NOT_STARTED)
                                continue
                            }
                            // An inline NOT_STARTED confirms the withdrawal just like a late dispatcher reply.
                            if (completed != null && completed != Signal.NOT_STARTED) continue
                            completed = null
                            playing = null
                            display = policy.defer(next)
                            wanted = null
                            continue
                        }
                        stopping = true
                        current.output.cut(current.token) { ended(current.token) }
                    }
                    !attached -> return
                    pending != null -> {
                        if (!refresh(pending.occurrence)) continue
                        apply(policy.begin(sampleFailed || settings.soundCaptions))
                    }
                    item != null -> {
                        if (!shown) {
                            // A surface can detach and return before display itself returns.
                            val version = attachmentVersion
                            shown = true
                            surface.display(item)
                            if (version != attachmentVersion) continue
                        } else if (!refresh(item.occurrence)) continue
                        if (display !== item || !attached) continue
                        display = null
                        apply(policy.displayed(item))
                    }
                    next != null -> {
                        playing = Active(next, surface, attachmentVersion)
                        surface.start(next) { receive(next, it) }
                    }
                    else -> {
                        surface = defaultOutput
                        return
                    }
                }
            }
        } finally {
            draining = false
        }
    }
}

/** Bind one visual surface, its polite region and the shared spoken-line player. */
internal class SpokenOutput(
    private val show: (SpokenA11y.Display) -> Unit,
    private val readPolitely: (SpokenA11y.ReadPolitely, (Signal) -> Unit) -> Request?,
    private val speak: (Long, (Signal) -> Unit) -> Request?,
) : SpokenA11yHost.Output {
    // Bind these operations to this exact request, never to the player's latest line.
    class Request(
        val status: () -> Signal? = { null },
        val queued: () -> Boolean = { false },
        val stop: (fadeMs: Int, silent: () -> Unit) -> Unit,
    ) {
        // A UI dispatcher can queue this start. A skip in that gap must prevent the player from opening at all.
        fun start(ui: CoroutineContext, report: (Signal) -> Unit, play: suspend () -> Signal): Request {
            var pending = true
            var cancelled = false
            val begin: suspend () -> Signal = {
                pending = false
                if (cancelled) Signal.NOT_STARTED else play()
            }
            val dispatched = speechReply {
                begin.startCoroutine(Continuation(ui) { result ->
                    report(result.getOrElse { if (it is Exception) Signal.FAILED else throw it })
                })
            }
            if (dispatched == null) {
                // Disarm a queued start. If the dispatcher ran it inline, the host still needs the player's cut.
                cancelled = true
                report(Signal.FAILED)
            }
            return Request(status = { if (pending) null else status() }, queued = { pending }) { fade, silent ->
                if (pending) {
                    cancelled = true
                    silent()
                } else {
                    stop(fade, silent)
                }
            }
        }
    }

    private var active: SpokenA11y.Playback? = null
    private var request: Request? = null
    private var withdrawing: SpokenA11y.PlayVoice? = null

    override fun display(command: SpokenA11y.Display) = show(command)

    override fun start(token: SpokenA11y.Playback, report: (Signal) -> Unit) {
        check(active == null)
        active = token
        fun receive(signal: Signal) {
            // A withdrawal can lose permission to retry after acknowledging silence but before returning.
            if (active !== token && (withdrawing !== token || signal.silent)) return
            if (signal.silent) release()
            report(signal)
        }
        val started = when (token) {
            is SpokenA11y.ReadPolitely -> readPolitely(token, ::receive)
            is SpokenA11y.PlayVoice -> speak(token.occurrence, ::receive)
        }
        if (active !== token) return // Synchronous completion.
        if (started == null) receive(Signal.NOT_STARTED) else request = started
    }

    override fun withdrawQueued(voice: SpokenA11y.PlayVoice): Boolean {
        if (active !== voice || request?.queued?.invoke() != true) return false
        withdrawing = voice
        try {
            cut(voice) {}
        } finally {
            withdrawing = null
        }
        return true
    }

    override fun cut(token: SpokenA11y.Playback, silent: () -> Unit) {
        if (active !== token) return
        val fadeMs = if (token is SpokenA11y.PlayVoice) 30 else 0
        checkNotNull(request).stop(fadeMs) {
            if (active === token) {
                release()
                silent()
            }
        }
    }

    override fun status(token: SpokenA11y.Playback): Signal? {
        if (active !== token) return null
        val result = request?.status?.invoke() ?: return null
        if (active !== token) return null // The probe may have delivered the terminal callback.
        if (result.silent) release()
        return result
    }

    private fun release() {
        active = null
        request = null
    }
}

internal enum class SpeechEvent { POSTED, STARTED, FINISHED, CANCELLED, FAILED, DRAINED, AUDIO_FOCUS_LOST }

internal class PoliteReader(
    private val post: (SpokenA11y.ReadPolitely, (Event) -> Unit) -> Boolean,
    private val cancel: (SpokenA11y.ReadPolitely) -> Unit,
    private val probe: (SpokenA11y.ReadPolitely) -> Set<Event> = { emptySet() },
) {
    typealias Event = SpeechEvent

    fun read(token: SpokenA11y.ReadPolitely, report: (Signal) -> Unit) =
        listen(token, report, post, probe) { request, _ -> cancel(request) }
}

/** The player owns the occurrence until its terminal callback and the end of the fade. */
internal class SpokenVoice(
    private val play: (Long, (SpeechEvent) -> Unit) -> Boolean,
    private val cut: (occurrence: Long, fadeMs: Int) -> Unit,
    private val probe: (Long) -> Set<SpeechEvent> = { emptySet() },
) {
    fun speak(occurrence: Long, report: (Signal) -> Unit) = listen(occurrence, report, play, probe, cut)
}

// The backend may have queued speech or a cut before losing its reply.
private inline fun <R : Any> speechReply(call: () -> R): R? = try {
    call()
} catch (_: Exception) {
    null
}

// Even identical descriptions on the same line are separate requests.
private fun <T> listen(
    token: T,
    report: (Signal) -> Unit,
    start: (T, (SpeechEvent) -> Unit) -> Boolean,
    probe: (T) -> Set<SpeechEvent>,
    stop: (T, Int) -> Unit,
): SpokenOutput.Request? {
    val seen = mutableSetOf<SpeechEvent>()
    var outcome: Signal? = null
    fun status(): Signal? {
        // A late cut can report cancellation even after a natural end. Keep the first known result.
        if (outcome == null) {
            outcome = when {
                SpeechEvent.CANCELLED in seen || SpeechEvent.FAILED in seen -> Signal.CANCELLED
                SpeechEvent.FINISHED in seen -> Signal.FINISHED
                else -> null
            }
        }
        return when {
            SpeechEvent.DRAINED in seen && outcome != null -> outcome
            SpeechEvent.FAILED in seen -> Signal.FAILED
            SpeechEvent.AUDIO_FOCUS_LOST in seen -> Signal.AUDIO_FOCUS_LOST
            else -> null
        }
    }

    val accepted = speechReply {
        start(token) { event ->
            if (seen.add(event)) status()?.let(report)
        }
    }
    if (accepted == false) return null
    // Request a cut on uncertainty. Only the listener or probe can supply the actual terminal event.
    if (accepted == null) report(Signal.FAILED)
    return SpokenOutput.Request(status = {
        speechReply { probe(token) }?.let(seen::addAll)
        status()
    }) { fade, _ ->
        // Returning from stop proves neither a terminal result nor drain.
        speechReply { stop(token, fade) }
    }
}

/** One occurrence on the UI thread. Retire a buffer only after its final sample plays or is discarded. */
internal class VoiceSink(private val occurrence: Long) {
    private var pending = 0
    private var closed = false
    private var waiting: (() -> Unit)? = null

    fun submit(write: (retire: () -> Unit) -> Boolean): Boolean {
        if (closed) return false
        // A write can complete inline or lose its reply after queueing.
        pending++
        var retired = false
        fun retire() {
            if (retired) return
            retired = true
            if (--pending == 0) {
                val silent = waiting
                waiting = null
                silent?.invoke()
            }
        }
        val accepted = write(::retire)
        if (!accepted) retire()
        return accepted
    }

    fun awaitDrain(id: Long, silent: () -> Unit) {
        require(id == occurrence)
        if (closed) return
        closed = true
        if (pending == 0) silent() else waiting = silent
    }

    fun isDrained(id: Long): Boolean = id == occurrence && closed && pending == 0
}

/** The producer closes after its last possible write. Only then can the sink attest to final silence. */
internal class VoiceTransport(
    private val play: (Long, (Event) -> Unit) -> Boolean,
    private val cut: (occurrence: Long, fadeMs: Int) -> Unit,
    private val awaitDrain: (occurrence: Long, silent: () -> Unit) -> Unit,
    private val isDrained: (occurrence: Long) -> Boolean = { false },
) {
    enum class Event { FINISHED, CANCELLED, FAILED, AUDIO_FOCUS_LOST, CLOSED }

    fun speak(occurrence: Long, report: (Signal) -> Unit): SpokenOutput.Request? {
        var closed = false
        var retry: (() -> Unit)? = null
        fun arm(emit: (SpeechEvent) -> Unit) {
            retry = null
            // A lost registration reply can leave two listeners. The request deduplicates their acknowledgements.
            if (speechReply { awaitDrain(occurrence) { emit(SpeechEvent.DRAINED) } } == null) {
                retry = { arm(emit) }
            }
        }
        return listen(occurrence, report, start = { id, emit ->
            play(id) { event ->
                when (event) {
                    Event.FINISHED -> emit(SpeechEvent.FINISHED)
                    Event.CANCELLED -> emit(SpeechEvent.CANCELLED)
                    Event.FAILED -> emit(SpeechEvent.FAILED)
                    Event.AUDIO_FOCUS_LOST -> emit(SpeechEvent.AUDIO_FOCUS_LOST)
                    Event.CLOSED -> if (!closed) {
                        closed = true
                        arm(emit)
                    }
                }
            }.also { if (!it) closed = true }
        }, probe = { id ->
            retry?.invoke()
            // The outgoing surface may have cancelled delivery after successful registration.
            if (closed && isDrained(id)) setOf(SpeechEvent.DRAINED) else emptySet()
        }, stop = cut)
    }
}
