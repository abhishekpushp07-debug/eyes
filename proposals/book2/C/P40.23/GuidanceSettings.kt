package studio.ui.hub.comfort

import studio.ui.hub.settings.SettingAction
import studio.ui.hub.settings.SettingRow

/** The selected writer owns the preference and validates the settings opening before every edit. */
internal class GuidanceSettings(
    private val presentation: () -> Any?,
    private val choose: (Any, GuideChoice) -> Boolean,
    private val replay: (Any) -> Boolean
) {
    private enum class Edit { Level, Replay }

    private var binding: Any? = null
    private var writing = false

    /** Bind a single publication of Section.Guidance, even if the words have not changed. */
    fun rows(choice: GuideChoice): List<SettingRow> {
        val issued = Any()
        binding = issued
        val opening = presentation() ?: return emptyList()
        if (binding !== issued) return emptyList()

        fun action(write: (Any) -> Boolean) = SettingAction {
            if (writing || binding !== issued) return@SettingAction false
            writing = true
            binding = null
            try {
                if (presentation() !== opening || binding != null) return@SettingAction false
                val saved = write(opening)
                // Only a definite refusal can retry this edit. A synchronous rebind already owns its own pair.
                if (!saved && binding == null) binding = issued
                saved
            } catch (failure: Throwable) {
                // A synchronous redraw can precede a lost acknowledgement. Rebind after writer readback.
                binding = null
                throw failure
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
                activate = action { choose(it, next) }),
            SettingRow("Show the first-time tips again", "Keep my progress and let tips appear again.", "Show again",
                editKey = Edit.Replay, activate = action(replay))
        )
    }
}
