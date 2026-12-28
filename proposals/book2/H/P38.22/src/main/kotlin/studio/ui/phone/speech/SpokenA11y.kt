package studio.ui.phone.speech

/** Apply commands in order on one UI thread. Stop must silence its target before the next command. */
internal class SpokenA11y(private var readerOn: Boolean, private var soundOn: Boolean) {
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

    // Occurrences increase on every new presentation, even if the player revisits the same text.
    fun present(next: Line): List<Command> {
        if (line?.let { it.occurrence >= next.occurrence } == true) return emptyList()
        val copy = next.copy(sounds = next.sounds.toList())
        require(copy.caption.isNotBlank() && copy.sounds.none { it.isBlank() })
        return buildList {
            active?.let { add(Stop(it)) }
            active = null
            line = copy
            nextSound = 0
            advance(copy)
        }
    }

    private fun MutableList<Command>.advance(current: Line) {
        while (nextSound < current.sounds.size) {
            val sound = current.sounds[nextSound++]
            add(Display(current.occurrence, Part.SOUND, sound))
            if (readerOn) {
                start(ReadPolitely(current.occurrence, Part.SOUND, sound))
                return
            }
        }
        add(Display(current.occurrence, Part.LINE, current.caption))
        when {
            soundOn && current.voiced -> start(PlayVoice(current.occurrence))
            readerOn -> start(ReadPolitely(current.occurrence, Part.LINE, current.caption))
        }
    }

    private fun MutableList<Command>.start(playback: Playback) {
        active = playback
        add(playback)
    }

    // Return the exact playback object once speech has ended, not when it is merely queued.
    fun finished(playback: Playback): List<Command> {
        if (active !== playback) return emptyList()
        active = null
        return buildList {
            if (playback is ReadPolitely && playback.part == Part.SOUND) advance(checkNotNull(line))
        }
    }

    fun output(readerOn: Boolean, soundOn: Boolean): List<Command> {
        this.readerOn = readerOn
        this.soundOn = soundOn
        val playing = active ?: return emptyList()
        return when {
            playing is PlayVoice && !soundOn -> voiceUnavailable(playing)
            playing is ReadPolitely && !readerOn -> listOf(Stop(playing)) + finished(playing)
            else -> emptyList()
        }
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
    private val emit: (SpokenA11y.Command) -> Unit,
) {
    private val policy = SpokenA11y(readerOn, soundOn)
    private val displays = ArrayDeque<SpokenA11y.Display>()
    private var wanted: SpokenA11y.Playback? = null
    private var playing: SpokenA11y.Playback? = null
    private var stopping = false
    private var draining = false

    fun present(line: SpokenA11y.Line) {
        val commands = policy.present(line)
        if (commands.isNotEmpty()) displays.clear()
        apply(commands)
    }

    fun skip(occurrence: Long) {
        displays.removeAll { it.occurrence == occurrence }
        apply(policy.skip(occurrence))
    }

    fun output(readerOn: Boolean, soundOn: Boolean) = apply(policy.output(readerOn, soundOn))

    fun voiceUnavailable(voice: SpokenA11y.PlayVoice) {
        if (playing === voice) apply(policy.voiceUnavailable(voice))
    }

    fun ended(token: SpokenA11y.Playback) {
        if (playing !== token) return
        playing = null
        stopping = false
        if (wanted === token) wanted = null
        apply(policy.finished(token))
    }

    private fun apply(commands: List<SpokenA11y.Command>) {
        for (command in commands) {
            when (command) {
                is SpokenA11y.Display -> displays.addLast(command)
                is SpokenA11y.Playback -> wanted = command
                is SpokenA11y.Stop -> if (wanted === command.playback) wanted = null
            }
        }
        if (draining) return
        draining = true
        try {
            while (!stopping) {
                val current = playing
                val next = wanted
                when {
                    current != null -> {
                        if (current === next) return
                        stopping = true
                        emit(SpokenA11y.Stop(current))
                    }
                    displays.isNotEmpty() -> emit(displays.removeFirst())
                    next != null -> {
                        playing = next
                        emit(next)
                    }
                    else -> return
                }
            }
        } finally {
            draining = false
        }
    }
}
