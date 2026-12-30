package studio.media.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import studio.platform.Settings

/** One owner while the title is visible. Preload runs on the pack worker, playback runs on main. */
public class TitleSound(
    context: Context,
    private val sounds: SoundSet = SoundSet(),
    private val wake: () -> Unit = {},
) : AutoCloseable {
    internal val app: Context = context.applicationContext
    private val system = app.getSystemService(AudioManager::class.java)
    private val policy = FocusPolicy()
    private val cues = AndroidCues(app.assets) { issue, _ -> android.util.Log.d("Studio", issue.name) }
    private val layers = sounds.layers()
    private val beds = MediaBeds(app, layers)
    private val atmosphere = MediaBeds(app, layers)
    private val busy get() = beds.live || atmosphere.live
    internal val voice = VoiceBus(policy, SystemClock::elapsedRealtime, ::requestFocus)
    private var wind = false
    private val outputs = Outputs()
    private val mixer = AudioMixer(SystemClock::elapsedRealtime) { outputs }
    private val duck = GainRamp()
    private var foreground = false
    internal var focusHeld: Boolean? = null // False: refused, and nobody ever tells us that it is free.
        private set
    private var awaitingGain = false
    private var released = false
    private var mix: Settings? = null
    private val layersOn get() = mix?.let { it.soundEnabled && it.ambienceVolume > SILENT } == true
    internal val voiceOn get() = mix?.let { it.soundEnabled && it.voiceVolume > SILENT } == true
    internal val playable get() = !released && foreground && policy.plan(Bus.AMBIENT).transport == Transport.PLAY
    private var targetBed: String? = null
    private var activeBed: String? = null
    private var targetTension = SILENT
    private var rampUntil = Long.MIN_VALUE
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setOnAudioFocusChangeListener { change ->
                if (!released && foreground) {
                    val event =
                        when (change) {
                            AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAIN
                            AudioManager.AUDIOFOCUS_LOSS -> FocusChange.PERMANENT_LOSS
                            else -> FocusChange.TRANSIENT_LOSS
                        }
                    if (event == FocusChange.PERMANENT_LOSS) focusHeld = null
                    awaitingGain = event == FocusChange.TRANSIENT_LOSS
                    policy.focus(event)
                    applyPolicy(awaitingGain)
                    if (event == FocusChange.GAIN) voice.regain()
                }
            }.build()

    public fun preload(): Unit = cues.preload(sounds.cues)

    public fun update(settings: Settings) {
        val previous = mix
        if (released || previous?.sameLevels(settings) == true) return
        val wasOn = layersOn
        mix = settings
        cues.applyMute(settings.soundEnabled, settings.interfaceVolume, previous?.interfaceVolume)
        if (!voiceOn) voice.pause(false)
        mixer.applyVolumes(settings)
        rampUntil = SystemClock.elapsedRealtime() + MIX_RAMP_MS
        if (!layersOn && !playable) releaseBeds()
        if (layersOn && !wasOn) restoreLayers(MIX_RAMP_MS)
    }

    public fun foreground(visible: Boolean) {
        if (foreground == visible || released) return
        foreground = visible
        policy.foreground(visible)
        if (!visible) abandon()
        applyPolicy()
    }

    public fun unplug() {
        policy.unplug(false)
        applyPolicy()
    }

    public fun headphones() {
        policy.headphonesConnected()
        applyPolicy()
    }

    internal fun prepareVoice(owner: AudioSlot): Boolean =
        // An explicit selection cancels the interrupted note even while the mixer is paused.
        foreground && voiceOn && !released && voice.prepare(owner) && mixer.prepareClip()

    /**
     * The one speech slot for what is no voice note, such as a film. Taking it silences a note or an older lease. A note
     * that starts, a newer lease, a call and the background take it back: [silence] comes once and the lease is over.
     * Null while nothing may speak, but an interrupted note is given up even then: he wants to hear this. Closing gives
     * the slot back, closing twice is harmless. Music goes low beside it, or silent when it is to be heard [alone], for
     * small things. No note and no film silences a [call] in the story: they get null, nothing bursts out after it.
     */
    public fun lease(
        silence: () -> Unit,
        volume: (Float) -> Unit,
        alone: Boolean = false,
        call: Boolean = false,
    ): AutoCloseable? {
        if (!foreground || !voiceOn || released) return null
        if (!mixer.prepareClip()) return null.also { voice.cancel() }
        return voice.lease(silence, volume, alone, call) { speaking(false) }?.also { speaking(true) }
    }

    internal fun detach(owner: AudioSlot) {
        if (!voice.owns(owner)) return
        voice.release()
        if (!released) applyPolicy()
    }

    public fun speaking(active: Boolean) {
        policy.speaking(active)
        if (policy.plan(Bus.AMBIENT).transport == Transport.PLAY) applyPolicy()
    }

    private fun applyPolicy(transient: Boolean = false) {
        if (released) return
        wake()
        val plan = policy.plan(Bus.AMBIENT)
        val now = SystemClock.elapsedRealtime()
        when (plan.transport) {
            Transport.PLAY -> {
                duck.target(plan.gain, now, plan.rampMs)
                rampUntil = now + plan.rampMs
                if (!busy || requestFocus()) {
                    mixer.resumeAll()
                    cues.resume(now, plan.rampMs)
                    restoreLayers(BED_FADE_MS)
                }
            }

            Transport.PAUSE, Transport.STOP -> {
                duck.initialize(SILENT)
                beds.setVolume(SILENT)
                atmosphere.setVolume(SILENT)
                cues.pause(transient)
                mixer.pauseAll()
                voice.pause(transient)
                if (!layersOn || plan.transport == Transport.STOP) releaseBeds()
            }
        }
    }

    private fun requestFocus(): Boolean {
        if (focusHeld == true) return true
        return (system?.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED).also { focusHeld = it }
    }

    public fun cue(
        id: String,
        sampleGain: Float? = null,
    ) {
        if (!foreground || mix?.soundEnabled != true || released ||
            policy.plan(Bus.UI).transport != Transport.PLAY
        ) {
            return
        }
        if (sampleGain != null) {
            cues.cue(id, sampleGain.normalizedGain(), preview = true)
        } else if (mix?.interfaceVolume != SILENT) {
            mixer.cue(id)
        }
    }

    public fun bed(
        id: String?,
        fadeMs: Int,
    ) {
        targetBed = id
        if (id == null || (layersOn && playable && requestFocus())) {
            mixer.bed(id, fadeMs)
            activeBed = id
        }
    }

    public fun tension(gain: Float) {
        targetTension = gain
        if (!layersOn || !playable) return
        val audible = gain > SILENT
        if (audible && !wind && !requestFocus()) return
        if (audible != wind) {
            wind = audible
            atmosphere.setVolume(SILENT)
            atmosphere.change(if (wind) PRESSURE else null, MIX_RAMP_MS, SystemClock.elapsedRealtime())
        }
        mixer.tension(gain)
    }

    private fun restoreLayers(fadeMs: Int) {
        if (!layersOn || !playable) return
        if (targetBed != activeBed) bed(targetBed, fadeMs)
        tension(targetTension)
    }

    private fun releaseBeds() {
        activeBed = null
        beds.release()
        atmosphere.release()
        wind = false
    }

    // Ducking and voice ramps can outlast the atmosphere fade.
    private fun releaseSilentLayers() {
        if (!layersOn && busy && outputs.ambient == SILENT && outputs.layer == SILENT) releaseBeds()
    }

    /** The owner sleeps when every ramp has settled and no long audio is playing. */
    public fun tick(): Boolean {
        if (released || !foreground) return false
        val now = SystemClock.elapsedRealtime()
        mixer.tick()
        releaseSilentLayers()
        beds.setVolume(outputs.ambient * duck.at(now))
        atmosphere.setVolume(outputs.layer * outputs.tension * duck.at(now))
        beds.tick(now)
        atmosphere.tick(now)
        val recoveringVoice = voice.tick()
        val recoveringCues = cues.tick(now)
        // During transient loss we need the gain callback even if every muted track has gone.
        if (!busy && !voice.inUse && !awaitingGain && !recoveringCues) abandon()
        return busy || recoveringVoice || recoveringCues || now < rampUntil
    }

    private fun abandon() {
        if (focusHeld == true) system?.abandonAudioFocusRequest(focus)
        focusHeld = focusHeld?.takeIf { !it } // A refusal stands until somebody asks again.
        awaitingGain = false
    }

    override fun close() {
        if (released) return
        released = true
        abandon()
        mixer.release()
        releaseBeds()
        voice.disconnect()
        cues.close()
    }

    private inner class Outputs : AudioEngine {
        private var ui = UNITY
        var ambient = UNITY
        var layer = UNITY
        var tension = SILENT

        override fun cue(
            id: String,
            gain: Float,
        ) = cues.cue(id, gain * ui)

        override fun bed(
            id: String?,
            fadeMs: Int,
        ) {
            val now = SystemClock.elapsedRealtime()
            beds.setVolume(ambient * duck.at(now))
            beds.change(id, fadeMs, now)
        }

        override fun tension(level: Float) {
            tension = level
        }

        override fun setBusGain(
            bus: Bus,
            gain: Float,
        ) {
            when (bus) {
                Bus.UI -> ui = gain
                Bus.AMBIENT -> ambient = gain
                Bus.TENSION -> layer = gain
                Bus.CLIP -> voice.volume(gain)
            }
        }

        override fun pauseAll() {
            beds.pause(true, SystemClock.elapsedRealtime())
            atmosphere.pause(true, SystemClock.elapsedRealtime())
        }

        override fun resumeAll() {
            beds.pause(false, SystemClock.elapsedRealtime())
            atmosphere.pause(false, SystemClock.elapsedRealtime())
        }

        override fun release() = releaseBeds()
    }
}
