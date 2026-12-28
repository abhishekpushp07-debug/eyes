package studio.ui.phone.notify

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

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

    /** Already gated by NotifyCues. A null channel must stay quiet. */
    data class Cue(val sound: String?, val haptic: String?)

    private val attempts = ArrayDeque<Long>()
    private var lastOrder = -1L

    /** Only live background arrivals. Use a session-wide order and monotonic elapsed milliseconds. */
    fun claim(arrival: Arrival, nowMs: Long, base: Cue): Cue? {
        if (arrival.order <= lastOrder) return null
        lastOrder = arrival.order
        val messages = arrival.source == Source.MESSAGES
        val haptic = if (messages && base.haptic != null) "pair" else base.haptic
        val sound = when {
            base.sound == null -> null
            arrival.source == Source.EXTERNAL -> base.sound
            arrival.fresh && stranger != null -> stranger
            else -> contacts[arrival.sender] ?: apps[arrival.app] ?: if (messages) MESSAGES else base.sound
        }
        // Reserve before handing off. An interrupted callback may already have played the sound.
        val allowed = sound?.takeUnless { it == "none" }?.takeIf { reserve(nowMs) }
        return if (allowed == null && haptic == null) null else Cue(allowed, haptic)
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
        private const val MESSAGES = "ui.receive.other"

        /** Supply the merged studio and title cue IDs. Never install a partially resolved mapping. */
        fun create(
            limit: Int,
            known: Set<String>,
            contacts: Map<ContactId, String> = emptyMap(),
            apps: Map<AppId, String> = emptyMap(),
            stranger: String? = null,
        ): Outcome<AppTones> {
            val byContact = contacts.toMap()
            val byApp = apps.toMap()
            val used = byContact.values + byApp.values + listOfNotNull(stranger, MESSAGES)
            val errors = used.distinct().filter { it != "none" && it !in known }.map {
                Problem(ProblemCode.BIND_CUE_UNKNOWN, Severity.ERROR, "Unknown cue $it")
            }
            if (errors.isNotEmpty()) return Outcome.Err(errors)
            return Outcome.Ok(AppTones(limit, byContact, byApp, stranger))
        }
    }
}
