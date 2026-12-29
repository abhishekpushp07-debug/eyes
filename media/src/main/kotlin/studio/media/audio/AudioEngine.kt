package studio.media.audio

import studio.platform.Settings

internal interface AudioEngine {
    fun cue(
        id: String,
        gain: Float = UNITY,
    )

    fun bed(
        id: String?,
        fadeMs: Int = BED_FADE_MS,
    )

    fun tension(level: Float)

    fun setBusGain(
        bus: Bus,
        gain: Float,
    )

    fun pauseAll()

    fun resumeAll()

    fun release()
}

internal fun Settings.sameLevels(settings: Settings): Boolean =
    soundEnabled == settings.soundEnabled &&
        ambienceVolume == settings.ambienceVolume &&
        voiceVolume == settings.voiceVolume &&
        interfaceVolume == settings.interfaceVolume

/** One title-scoped owner for all native outputs. The owner supplies monotonic mixer ticks. */
internal class AudioMixer(
    private val clockMs: () -> Long,
    private val create: () -> AudioEngine,
) : AudioEngine {
    private val master = GainRamp()
    private val gains = Bus.entries.associateWith { GainRamp() }
    private val previous = mutableMapOf<Bus, Float>()
    private var output: AudioEngine? = null
    private var lastSettings: Settings? = null
    private var paused = false
    private var released = false

    /** A settings change retargets only the affected ramps, including both atmosphere layers. */
    fun applyVolumes(settings: Settings) {
        val before = lastSettings
        if (settings.soundEnabled != before?.soundEnabled) setMasterGain(if (settings.soundEnabled) UNITY else SILENT)
        if (settings.interfaceVolume != before?.interfaceVolume) setBusGain(Bus.UI, settings.interfaceVolume)
        if (settings.voiceVolume != before?.voiceVolume) setBusGain(Bus.CLIP, settings.voiceVolume)
        if (settings.ambienceVolume != before?.ambienceVolume) {
            setBusGain(Bus.AMBIENT, settings.ambienceVolume)
            setBusGain(Bus.TENSION, settings.ambienceVolume)
        }
        lastSettings = settings
    }

    fun setMasterGain(gain: Float) = adjust(master, gain)

    private fun adjust(
        ramp: GainRamp,
        gain: Float,
    ) {
        if (output == null) ramp.initialize(gain) else ramp.target(gain, clockMs())
    }

    override fun setBusGain(
        bus: Bus,
        gain: Float,
    ) = adjust(gains.getValue(bus), gain)

    fun tick() {
        val sink = output ?: return
        val now = clockMs()
        val overall = master.at(now)
        for (bus in Bus.entries) {
            val next = gains.getValue(bus).at(now) * overall
            if (previous[bus] != next) {
                sink.setBusGain(bus, next)
                previous[bus] = next
            }
        }
    }

    fun prepareClip(): Boolean = active() != null

    private fun active(): AudioEngine? {
        if (paused || released) return null
        if (output == null) output = create()
        tick()
        return output
    }

    override fun cue(
        id: String,
        gain: Float,
    ) {
        val level = gain.normalizedGain()
        val now = clockMs()
        if (level == SILENT || master.at(now) == SILENT || gains.getValue(Bus.UI).at(now) == SILENT) return
        active()?.cue(id, level)
    }

    override fun bed(
        id: String?,
        fadeMs: Int,
    ) {
        val sink = if (id == null) output else active()
        sink?.bed(id, fadeMs.coerceAtLeast(NO_FADE))
    }

    override fun tension(level: Float) {
        val normalized = level.normalizedGain()
        val sink = if (normalized == SILENT) output else active()
        sink?.tension(normalized)
    }

    override fun pauseAll() {
        if (!paused) output?.pauseAll()
        paused = true
    }

    override fun resumeAll() {
        if (paused) {
            tick()
            output?.resumeAll()
        }
        paused = false
    }

    override fun release() {
        released = true
        val sink = output
        output = null
        sink?.release()
    }

    private companion object {
        const val NO_FADE = 0
    }
}
