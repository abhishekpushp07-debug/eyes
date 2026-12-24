package studio.app.cues

import android.media.AudioManager
import studio.ui.phone.notify.DirectedOverride

internal enum class Delivery { BOTH, VIBRATE, SILENT }

internal fun deliveryFor(
    id: String,
    ringer: () -> Int?,
): Delivery {
    if (id !in arrivals) return Delivery.BOTH
    return when (ringer()) {
        AudioManager.RINGER_MODE_NORMAL -> Delivery.BOTH
        AudioManager.RINGER_MODE_VIBRATE -> Delivery.VIBRATE
        else -> Delivery.SILENT
    }
}

private val arrivals = setOf("message.incoming", "message.elsewhere", "reminder", "call", "member.removed")

internal data class CuePair(
    val sound: String?,
    val haptic: String?,
)

internal interface CueTarget {
    fun sound(id: String)

    fun haptic(id: String)

    fun bed(
        id: String?,
        fadeMs: Int,
    )

    fun tension(level: Float)
}

/** Session-local reveal identity is shared by the row and notification paths. */
internal class CueRouter<Item : Any>(
    private val resolve: (String, Boolean) -> CuePair?,
    private val output: CueTarget,
    private val debugUnknown: ((String) -> Unit)? = null,
) {
    private val seen = mutableSetOf<Item>()
    private val unresolved = mutableSetOf<String>()
    var paused = false
    var restoring = false
    private val muted get() = paused || restoring

    /** Shell and plug-ins already send their two channels separately. */
    fun signal(token: String) {
        if (muted) return
        when (token) {
            "tick", "soft", "confirm", "reject", "thud" -> {
                output.haptic(token)
            }

            else -> {
                val pair = resolve(token, false)
                if (pair == null) {
                    reportUnknown(token)
                } else if (!muted) {
                    pair.sound?.let(output::sound)
                }
            }
        }
    }

    /**
     * SessionPublication drains distinct signals after publishing one frame. Only this non-replaying
     * stream owns live reveals. Its latest frame counter cannot identify individual queued items.
     */
    fun live(
        id: String,
        focused: Boolean,
        delivery: Delivery,
        changes: DirectedOverride? = null,
    ) = cue(id, null, focused, delivery, changes)

    fun cue(
        id: String,
        item: Item?,
        focused: Boolean,
        delivery: Delivery = Delivery.BOTH,
        changes: DirectedOverride? = null,
    ) {
        // Consume replayed identities even when muted. Late duplicate paths must remain silent.
        if (item != null && !seen.add(item)) return
        if (muted) return
        val pair = resolve(id, focused)
        // Both the resolver and the output can synchronously interrupt this playback.
        if (muted) return
        if (pair == null) {
            reportUnknown(id)
            return
        }
        deliver(pair, delivery, changes)
    }

    private fun deliver(
        pair: CuePair,
        delivery: Delivery,
        changes: DirectedOverride?,
    ) {
        // Absent channels inherit the contact cue. A deliberately empty channel stays silent.
        val sound = changes?.sound ?: pair.sound
        val touch = changes?.touch ?: pair.haptic
        if (delivery == Delivery.BOTH && !sound.isNullOrEmpty()) output.sound(sound)
        if (delivery != Delivery.SILENT && !muted && !touch.isNullOrEmpty()) output.haptic(touch)
    }

    private fun reportUnknown(id: String) {
        if (debugUnknown != null && unresolved.add(id)) debugUnknown.invoke(id)
    }

    fun bed(
        id: String?,
        fadeMs: Int,
    ) {
        if (!muted) output.bed(id, fadeMs)
    }

    fun tension(level: Float) {
        if (!muted) output.tension(level)
    }
}

/** Resolve every default once, including the explicit quiet entries. */
internal fun resolveCue(
    id: String,
    focused: Boolean,
): CuePair? {
    val tokens = studio.ui.kit.tokens.Sounds
    val sound =
        when (id) {
            "none", "fx.glitch" -> return CuePair(null, null)
            "fx.shake", "sting.removed" -> tokens.removed
            "message.elsewhere", "message.incoming" -> if (focused) tokens.receive else tokens.notify
            else -> tokens.forCue(id) ?: return null
        }
    return resolvedDefaults[sound]
}

private val resolvedDefaults =
    with(studio.ui.kit.tokens.Sounds) {
        mapOf(
            receive to CuePair(receive, null),
            right to CuePair(right, "confirm"),
            pin to CuePair(pin, "confirm"),
            send to CuePair(send, "confirm"),
            card to CuePair(card, "confirm"),
            unlock to CuePair(unlock, "confirm"),
            notify to CuePair(notify, "soft"),
            receiveOther to CuePair(receiveOther, "soft"),
            lock to CuePair(lock, "soft"),
            removed to CuePair(removed, "thud"),
            wrong to CuePair(wrong, "reject"),
            reminder to CuePair(reminder, "heartbeat"),
            call to CuePair(call, "ring"),
        )
    }
