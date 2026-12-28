package studio.platform.a11y

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import studio.platform.settings.*

/** Null means the platform cannot report a value. */
data class ComfortSnapshot(
    val fontScale: Float? = null,
    val boldText: Boolean? = null,
    val animationsOff: Boolean? = null,
    val captions: Boolean? = null,
    val captionScale: Float? = null,
    val contrast: Float? = null,
    val screenReader: Boolean? = null
)

interface SystemComfort {
    val reported: StateFlow<ComfortSnapshot>
    val fontScale: StateFlow<Float>
    val animationsOff: StateFlow<Boolean>
    val captions: StateFlow<Boolean>
    val contrast: StateFlow<Float?>
    val screenReader: StateFlow<Boolean>
    fun recommendedTimeoutMs(original: Int): Int
}

// Treat invalid readings like an unavailable sensor. Keep absence visible to the caller.
private fun ComfortSnapshot.validated() = copy(
    fontScale = fontScale?.takeIf { it.isFinite() && it > 0 },
    captionScale = captionScale?.takeIf { it.isFinite() && it > 0 },
    contrast = contrast?.takeIf { it.isFinite() }
)

/** The lifecycle owns the scope, input snapshots and timeout query. */
class ComfortPort(
    scope: CoroutineScope,
    input: StateFlow<ComfortSnapshot>,
    private val timeout: (Int) -> Int? = { null }
) : SystemComfort {
    override val reported = input.map { it.validated() }
        .stateIn(scope, SharingStarted.Eagerly, input.value.validated())

    private fun <T> project(scope: CoroutineScope, read: (ComfortSnapshot) -> T) =
        reported.map(read).stateIn(scope, SharingStarted.Eagerly, read(reported.value))

    override val fontScale = project(scope) { it.fontScale ?: 1f }
    override val animationsOff = project(scope) { it.animationsOff ?: ReduceMotion.fallback }
    override val captions = project(scope) { it.captions ?: Captions.fallback }
    override val contrast = project(scope) { it.contrast }
    override val screenReader = project(scope) { it.screenReader ?: false }

    override fun recommendedTimeoutMs(original: Int): Int {
        require(original >= 0)
        return maxOf(original, timeout(original) ?: original)
    }
}

fun ComfortSnapshot.resolve(preference: Preference, value: Follow): Boolean = when (value) {
    Follow.On -> true
    Follow.Off -> false
    Follow.System -> when (preference) {
        Captions -> captions
        ReduceMotion -> animationsOff
        BoldText -> boldText
        HighContrast -> contrast?.let { it.isFinite() && it > 0f }
        TwoPress -> screenReader
    } ?: preference.fallback
}

// P41.07 and P41.12 also require these controls when the phone requests them, even on explicit Off.
fun ComfortSnapshot.effective(preference: Preference, value: Follow): Boolean =
    resolve(preference, value) || when (preference) {
        HighContrast, TwoPress -> resolve(preference, Follow.System)
        else -> false
    }

/** Re-evaluate an active control on both phone changes and committed app edits. */
fun SystemComfort.observe(
    settings: SettingsStore, preference: Preference, title: TitleId? = null
): Flow<Boolean> = combine(reported, settings.changes) { phone, _ ->
    phone.effective(preference, settings.get(preference, title))
}.distinctUntilChanged()
