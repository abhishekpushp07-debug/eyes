package studio.render.scene3d.filament

internal enum class QualityCut { NONE, IDLE_TURN, SHADING, MULTISAMPLING, SCALE }

internal data class Quality(
    private val reference: Boolean,
    private val cut: QualityCut,
    val costlyEffectsAllowed: Boolean,
) {
    val scale: Double
        get() =
            when {
                cut == QualityCut.SCALE -> REDUCED
                reference -> NATIVE
                else -> MID
            }
    val fxaa: Boolean get() = !reference || cut >= QualityCut.MULTISAMPLING
    val samples: Int get() = if (fxaa) SINGLE_SAMPLE else MSAA
    val ambientOcclusion: Boolean get() = reference && costlyEffectsAllowed
    val bloomStrength: Double get() = if (reference && costlyEffectsAllowed) FAINT else OFF
    val shadowSize: Int get() = if (reference) LARGE_SHADOW else SMALL_SHADOW
    val idleTurn: Boolean get() = cut == QualityCut.NONE
    val dynamicFloor: Double get() = DYNAMIC_MIN

    private companion object {
        const val REDUCED = 0.7
        const val MID = 0.85
        const val NATIVE = 1.0
        const val DYNAMIC_MIN = 0.6
        const val SINGLE_SAMPLE = 1
        const val MSAA = 4
        const val FAINT = 0.04
        const val OFF = 0.0
        const val SMALL_SHADOW = 1024
        const val LARGE_SHADOW = 2048
    }
}

/** Notify only when effective settings change. Schedule restore once at the current deadline. */
internal class QualityController(
    private val reference: Boolean,
    private val invalidate: () -> Unit,
) {
    private var moving = false
    private var cut = QualityCut.NONE
    var restoreAtMs: Long? = null
        private set
    var current = settings()
        private set

    fun allowance(next: QualityCut) {
        if (cut == next) return
        cut = next
        refresh()
    }

    fun motion(
        active: Boolean,
        nowMs: Long,
    ) {
        if (reference || active == moving) return
        moving = active
        restoreAtMs = if (active) null else nowMs + RECOVERY_MS
        refresh()
    }

    fun restore(nowMs: Long) {
        val due = restoreAtMs ?: return
        if (nowMs < due) return
        restoreAtMs = null
        refresh()
    }

    private fun refresh() {
        val next = settings()
        if (next == current) return
        current = next
        invalidate()
    }

    private fun settings(): Quality {
        val costly = cut < QualityCut.SHADING && !moving && restoreAtMs == null
        val effective =
            when {
                !reference && cut == QualityCut.MULTISAMPLING -> QualityCut.SHADING
                !costly && cut == QualityCut.IDLE_TURN -> QualityCut.SHADING
                else -> cut
            }
        return Quality(reference, effective, costly)
    }

    private companion object {
        const val RECOVERY_MS = 200L
    }
}
