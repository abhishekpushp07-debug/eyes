package studio.ui.hub.comfort

import java.util.IdentityHashMap
import studio.ui.hub.settings.SettingAction
import studio.ui.hub.settings.SettingRow

/** The selected writer owns the preference and validates the settings opening before every edit. */
internal class GuidanceSettings(
    private val presentation: () -> Any?,
    private val choose: (Any, GuideChoice) -> Boolean,
    private val replay: (Any) -> Boolean,
    private val player: () -> Any?
) {
    /** Single-player writers may omit the selector. */
    constructor(presentation: () -> Any?, choose: (Any, GuideChoice) -> Boolean, replay: (Any) -> Boolean) :
        this(presentation, choose, replay, { Unit })

    private enum class Edit { Level, Replay }

    private var binding: Any? = null
    private var writing = false
    private val pendingReplays = IdentityHashMap<Any, Any>()

    /** Verify the original writer's outcome under a fresh opening. No readback ever resends a reset. */
    fun reconcileReplay(original: Any, current: Any, readBack: () -> Boolean): Boolean {
        if (writing || original === current) return false
        val owner = player() ?: return false
        if (pendingReplays[owner] !== original || presentation() !== current) return false
        writing = true
        try {
            if (!readBack() || player() !== owner || presentation() !== current) return false
            pendingReplays.remove(owner)
            binding = null
            return true
        } finally {
            writing = false
        }
    }

    /** Bind a single publication of Section.Guidance, even if the words have not changed. */
    fun rows(choice: GuideChoice): List<SettingRow> {
        val issued = Any()
        binding = issued
        val owner = player() ?: return emptyList()
        val opening = presentation() ?: return emptyList()
        if (binding !== issued) return emptyList()

        fun action(edit: Edit, write: (Any) -> Boolean) = SettingAction {
            if (writing || binding !== issued || owner in pendingReplays) return@SettingAction false
            writing = true
            binding = null
            try {
                if (player() !== owner || presentation() !== opening || binding != null) return@SettingAction false
                val saved = try {
                    write(opening)
                } catch (failure: Throwable) {
                    // A synchronous redraw can precede a lost acknowledgement.
                    if (edit == Edit.Replay) pendingReplays[owner] = opening
                    binding = null
                    throw failure
                }
                // Only a definite refusal can retry this edit. A synchronous rebind already owns its own pair.
                if (!saved && binding == null) binding = issued
                saved
            } finally {
                writing = false
            }
        }

        val explanation = when (choice) {
            GuideChoice.Full -> "Show tips after a pause and gentle nudges. Keep urgent moments quiet."
            GuideChoice.Light -> "Wait until I’m stuck before showing tips. Skip early demonstrations."
            GuideChoice.Off -> "Hide tips and nudges. Keep available options within reach."
        }
        val next = GuideChoice.entries[(choice.ordinal + 1) % GuideChoice.entries.size]
        return listOf(
            SettingRow("Guidance", explanation, choice.name, editKey = Edit.Level,
                activate = action(Edit.Level) { choose(it, next) }),
            SettingRow("Show the first-time tips again", "Keep my progress and let tips appear again.", "Show again",
                editKey = Edit.Replay, activate = action(Edit.Replay, replay))
        )
    }
}
