package studio.ui.phone.notify

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.ui.kit.tokens.Sounds

/** Retain one instance on the UI thread across interruption and resume, shared by all apps. */
internal class AppTones private constructor(
    private val limit: Int,
    private val contacts: Map<ContactId, String>,
    private val apps: Map<AppId, String>,
    private val stranger: String?,
) {
    enum class Source { CHAT, MESSAGES, EXTERNAL }

    data class Arrival(
        val order: Long,
        val source: Source,
        val app: AppId,
        val sender: ContactId? = null,
        val fresh: Boolean = false,
    )

    private val attempts = ArrayDeque<Long>()
    private var playback: Long? = null
    private var lastOrder = -1L
    private var active: Live? = null

    /** Capture one session snapshot on return. A delayed resume must not replace a newer playback. */
    fun resumePlayback(
        playback: Long,
        revealed: Int,
        restoredThrough: Int,
        sound: (String) -> Unit,
        haptic: (NoticeHaptic) -> Unit,
    ): Live? {
        val previous = this.playback
        if (previous != null && playback < previous) return null
        if (previous != playback) {
            this.playback = playback
            lastOrder = -1L
        }
        // The phone packs each notice as a source sequence and a zero-based part.
        val through = (maxOf(revealed, restoredThrough).toLong() shl Int.SIZE_BITS) + Int.MAX_VALUE
        return resume(through, sound, haptic)
    }

    /** For a single stream with an already packed inclusive boundary. */
    fun resume(
        through: Long,
        sound: (String) -> Unit,
        haptic: (NoticeHaptic) -> Unit,
    ): Live {
        lastOrder = maxOf(lastOrder, through)
        return Live(sound, haptic).also { active = it }
    }

    inner class Live internal constructor(
        private val sound: (String) -> Unit,
        private val haptic: (NoticeHaptic) -> Unit,
    ) {
        fun interrupt() {
            if (active === this) active = null
        }

        // A newer arrival can take over during either callback without replacing this listener.
        private fun current(arrival: Arrival) = active === this && lastOrder == arrival.order

        /** Only live background arrivals. Resolve the existing notice cell with current ringer policy. */
        fun arrive(arrival: Arrival, nowMs: Long, resolve: () -> NotifyCue) =
            arrive(null, arrival, nowMs, resolve)

        /** Use the originating frame's playback, even if the callback reaches a newer subscription. */
        fun arrive(playback: Long?, arrival: Arrival, nowMs: Long, resolve: () -> NotifyCue) {
            if (active !== this || playback != this@AppTones.playback || arrival.order <= lastOrder) return
            // A resolver or output may interrupt, re-enter or lose its acknowledgement.
            lastOrder = arrival.order
            val base = resolve()
            if (!current(arrival)) return
            val messages = arrival.source == Source.MESSAGES
            val tone = when {
                base.sound == null -> null
                arrival.source == Source.EXTERNAL -> base.sound.token
                arrival.fresh && stranger != null -> stranger
                else -> contacts[arrival.sender] ?: apps[arrival.app]
                    ?: if (messages) Sounds.receive else base.sound.token
            }
            if (tone != null && tone != "none" && reserve(nowMs)) sound(tone)
            if (current(arrival) && base.haptic != null) {
                haptic(if (messages) NoticeHaptic.PAIR else base.haptic)
            }
        }
    }

    private fun reserve(nowMs: Long): Boolean {
        if (nowMs < 0 || nowMs < (attempts.lastOrNull() ?: 0L)) return false
        while (attempts.isNotEmpty() && nowMs - attempts.first() >= SECOND_MS) attempts.removeFirst()
        if (attempts.size >= limit) return false
        attempts.addLast(nowMs)
        return true
    }

    companion object {
        private const val SECOND_MS = 1_000L

        /** Only checked cue asset keys may extend the studio catalog. A bed or event alias is not a tone. */
        fun create(
            limit: Int,
            titleCues: Set<String> = emptySet(),
            contacts: Map<ContactId, String> = emptyMap(),
            apps: Map<AppId, String> = emptyMap(),
            stranger: String? = null,
        ): Outcome<AppTones> {
            val byContact = contacts.toMap()
            val byApp = apps.toMap()
            val used = byContact.values + byApp.values + listOfNotNull(stranger)
            val errors = used.distinct()
                .filter { it.isBlank() || (it != "none" && it !in Sounds.all && it !in titleCues) }
                .map { Problem(ProblemCode.BIND_CUE_UNKNOWN, Severity.ERROR, "Unknown cue $it") }
            if (errors.isNotEmpty()) return Outcome.Err(errors)
            return Outcome.Ok(AppTones(limit, byContact, byApp, stranger))
        }
    }
}
