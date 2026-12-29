package studio.ui.hub.comfort

import kotlin.math.roundToInt
import studio.ui.kit.type.fontScale

internal enum class InstallWrite { Saved, AlreadyAccepted, Retry }
internal enum class GuideChoice { Full, Light, Off }

/** Null switches follow the phone. The multiplier is relative to the phone's current text size. */
internal data class ComfortEdits(
    val guidance: GuideChoice,
    val size: Float = 1f,
    val captions: Boolean? = null,
    val lessMotion: Boolean? = null,
) {
    /** Resolve both the first preview and a reloaded receipt against the current phone. */
    fun resolve(scale: Float?, captions: Boolean?, animationsOff: Boolean?) = ComfortSettings(
        if (size in ComfortSheet.sizes) this else copy(size = 1f),
        scale?.takeIf { it.isFinite() && it > 0f } ?: 1f,
        this.captions ?: (captions == true),
        lessMotion ?: (animationsOff == true),
    )
}

internal data class ComfortSettings(
    val edits: ComfortEdits,
    val systemScale: Float,
    val captions: Boolean,
    val lessMotion: Boolean,
) {
    // Distinct phone readings can yield the same preview at the 2x ceiling.
    val sampleScale = fontScale(systemScale, edits.size)
}

internal data class ComfortView(val settings: ComfortSettings, val contentNote: String?) {
    val edits get() = settings.edits
    val sampleScale get() = settings.sampleScale
    val captions get() = settings.captions
    val lessMotion get() = settings.lessMotion

    fun lines(sample: String): List<String> = listOfNotNull(
        "Text size ${(sampleScale * 100).roundToInt()}%",
        sample,
        "Captions for sounds " + if (captions) "on" else "off",
        "Less motion " + if (lessMotion) "on" else "off",
        "Guidance ${edits.guidance.name.lowercase()}",
        "You can change these in Settings.",
        contentNote,
        "Begin",
    )
}

/** Read the shared install owner's in-memory receipt. Retire the presenter when replacing a title. */
internal class ComfortSheet(
    private val accepted: () -> Boolean,
    defaultGuidance: GuideChoice,
    note: String?,
    private val isCurrent: () -> Boolean = { true },
    private val presentation: () -> Any? = { Unit },
    private val commitIfFirst: (ComfortEdits) -> InstallWrite,
) {
    private val contentNote = note?.takeUnless { it.isBlank() }
    private var edits = ComfortEdits(defaultGuidance)
    private var closed = false
    private var busy = false
    private var shownOn: Any? = null
    private var visible: ComfortView? = null

    fun close() {
        closed = true
        visible = null
    }

    private fun available(): Boolean {
        if (closed || busy) return false
        busy = true
        try {
            if (!isCurrent() || accepted() || !isCurrent()) close()
            if (closed) return false
            // Reader and policy replacements may leave every displayed value equal.
            val current = presentation()
            if (current !== shownOn) visible = null
            shownOn = current
            return !closed && current != null
        } finally {
            busy = false
        }
    }

    /** Move the uncommitted draft to one presenter under the same install and player owner. */
    fun restore(): ComfortSheet? {
        if (!available()) return null
        close()
        return ComfortSheet(accepted, edits.guidance, contentNote, isCurrent, presentation, commitIfFirst).also {
            it.edits = edits
        }
    }

    fun view(scale: Float?, captions: Boolean?, animationsOff: Boolean?): ComfortView? {
        if (!available()) return null
        val next = ComfortView(edits.resolve(scale, captions, animationsOff), contentNote)
        if (visible != next) visible = next
        return visible
    }

    fun edit(from: ComfortView, change: ComfortEdits) {
        if (!available() || visible !== from || change.size !in sizes) return
        edits = change
        visible = null
    }

    /** The button and system skip both use this same action. Only a successful caller may start play. */
    fun begin(from: ComfortView): Boolean {
        if (!available() || visible !== from) return false
        busy = true
        try {
            val result = commitIfFirst(edits)
            if (!closed && !isCurrent()) close()
            if (closed || result == InstallWrite.Retry) return false
            close()
            return result == InstallWrite.Saved && presentation() === shownOn
        } finally {
            busy = false
        }
    }

    companion object {
        val sizes = listOf(1f, 1.25f, 1.5f, 1.75f, 2f)
    }
}
