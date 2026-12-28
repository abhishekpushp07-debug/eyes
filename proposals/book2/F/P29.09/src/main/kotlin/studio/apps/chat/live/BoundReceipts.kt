package studio.apps.chat.live

import studio.apps.chat.list.Receipt
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

/** One serial owner per revealed outgoing occurrence. Keep the same checkpoint for history. */
internal class BoundReceipts private constructor(
    initial: Saved,
    private var lastMs: Long,
) {
    data class Binding(val occurrence: String, val sent: StoryInstant, val target: Receipt, val delayMs: Long)
    data class Saved(val binding: Binding, val remainingMs: Long, val reached: StoryInstant?)
    data class Change(val state: Receipt, val animate: Boolean, val haptic: String?)

    var saved = initial
        private set
    private var committing = false

    /** A read binding starts delivered. An outstanding delivery still has just the sent mark. */
    val status: Receipt
        get() = when {
            saved.reached != null -> saved.binding.target
            saved.binding.target == Receipt.READ -> Receipt.DELIVERED
            else -> Receipt.SENT
        }

    /** Sample active milliseconds, even off screen. Commit the boundary before exposing a transient effect. */
    fun advance(
        activeMs: Long,
        story: StoryInstant,
        visibleLive: Boolean,
        ticks: Boolean,
        reduceMotion: Boolean,
        commit: (Saved) -> Boolean,
    ): Change? {
        if (committing || activeMs < lastMs || saved.reached != null) return null
        if (story < saved.binding.sent || story !in dates) return null
        val delta = activeMs - lastMs
        if (delta < saved.remainingMs) {
            saved = saved.copy(remainingMs = saved.remainingMs - delta)
            lastMs = activeMs
            return null
        }
        val next = saved.copy(remainingMs = 0L, reached = story)
        committing = true
        try {
            if (!commit(next)) return null
            saved = next
        } finally {
            committing = false
        }
        if (!visibleLive || !ticks) return null
        return Change(status, !reduceMotion, if (status == Receipt.READ) "receipt" else null)
    }

    fun info(): List<String> {
        val sent = saved.binding.sent
        val delivery = when (status) {
            Receipt.SENT -> if (saved.binding.target == Receipt.SENT) "Never delivered" else "Not delivered"
            Receipt.DELIVERED, Receipt.READ -> {
                val at = if (saved.binding.target == Receipt.READ) sent else saved.reached
                "Delivered ${at.stamp()}"
            }
        }
        val read = if (status == Receipt.READ) "Read ${saved.reached.stamp()}" else "Not read"
        return listOf("Sent ${sent.stamp()}", delivery, read)
    }

    private fun StoryInstant?.stamp(): String = if (this == null) "" else "$date · $clock"

    /** Paint the existing check at each offset in dp. The read dot sits above the first short stroke. */
    fun draw(ticks: Boolean, check: (offset: Int, accent: Boolean) -> Unit, dot: (x: Int, y: Int) -> Unit) {
        if (!ticks) return
        val state = status
        val read = state == Receipt.READ
        check(0, read)
        if (state != Receipt.SENT) check(4, read)
        if (read) dot(3, 2)
    }

    companion object {
        private val dates = StoryInstant(StoryDate(1, 1, 1), StoryClock(0))..
            StoryInstant(StoryDate(9999, 12, 31), StoryClock(1439))

        /** A fresh clock origin after resume never consumes the time spent away. */
        fun open(binding: Binding, activeMs: Long, saved: Saved? = null): BoundReceipts? {
            if (binding.occurrence.isBlank() || binding.delayMs < 0L || activeMs < 0L) return null
            if (binding.sent !in dates) return null
            val reached = saved?.reached
            if (reached != null && (reached < binding.sent || reached !in dates)) return null
            val sentOnly = binding.target == Receipt.SENT
            val first = if (sentOnly) Saved(binding, 0L, binding.sent) else Saved(binding, binding.delayMs, null)
            val start = saved ?: first
            if (start.binding != binding || start.remainingMs !in 0..binding.delayMs) return null
            if (sentOnly && start != first) return null
            if (start.reached != null && start.remainingMs != 0L) return null
            if (start.reached == null && start.remainingMs == 0L && binding.delayMs != 0L) return null
            return BoundReceipts(start, activeMs)
        }
    }
}
