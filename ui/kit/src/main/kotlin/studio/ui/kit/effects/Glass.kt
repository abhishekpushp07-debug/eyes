package studio.ui.kit.effects

internal enum class GlassLevel(
    val radiusDp: Int,
) {
    LIGHT(SMALL),
    MEDIUM(NORMAL),
    STRONG(LARGE),
}

/** Create once for a settled sheet. Own only a static snapshot for the life of that sheet. */
internal class GlassBackdrop<Snapshot : Any>(
    api: Int,
    aboveFloor: Boolean,
    allowed: Boolean,
    val level: GlassLevel,
) {
    private val eligible = api >= BLUR_API && aboveFloor && allowed
    private var captured = false
    private var capturing = false
    private var deferredRelease: ((Snapshot) -> Unit)? = null
    private var wallpaper: Snapshot? = null

    fun settled(captureStatic: () -> Snapshot?): Snapshot? {
        if (eligible && !captured) {
            captured = true
            capturing = true
            try {
                val image = captureStatic()
                val release = deferredRelease
                if (release == null) wallpaper = image else image?.let(release)
            } finally {
                capturing = false
                deferredRelease = null
            }
        }
        return wallpaper
    }

    fun close(release: (Snapshot) -> Unit) {
        captured = true
        if (capturing) {
            if (deferredRelease == null) deferredRelease = release
            return
        }
        val detached = wallpaper
        wallpaper = null
        detached?.let(release)
    }
}

private const val BLUR_API = 31
private const val SMALL = 8
private const val NORMAL = 16
private const val LARGE = 24
