package studio.ui.hub.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import studio.platform.a11y.*
import studio.platform.settings.*
import studio.ui.kit.type.fontScale
import kotlin.math.roundToInt

enum class Opener { Hub, Shade }
enum class Section(val label: String) {
    Reading("Reading"), Sound("Sound and captions"), Motion("Motion and light"), Time("Time"),
    Touch("Touch"), Guidance("Guidance"), Days("How the days arrive"), Language("Language"), About("About"),
    Account("Account"), Purchases("Purchases"), Privacy("Privacy")
}

data class SettingsView(val section: Section?, val rows: List<SettingRow>, val session: SettingsSample)

class SettingsHome(
    scope: CoroutineScope,
    private val store: SettingsStore,
    phone: SystemComfort,
    private val title: TitleId?,
    private val opener: Opener,
    linked: StateFlow<Map<Section, List<SettingRow>>>,
    applySession: (SettingsSample) -> Unit,
    private val leave: (Opener) -> Unit
) {
    private val current = MutableStateFlow<Section?>(null)
    private val sections = Section.entries - setOf(Section.Account, Section.Purchases, Section.Privacy)

    fun back() {
        if (current.value == null) leave(opener) else current.value = null
    }

    private fun render(
        section: Section?, comfort: ComfortSnapshot, extras: Map<Section, List<SettingRow>>
    ): SettingsView {
        val size = store.get(TextScale)
        fun local(pref: Preference) = title.takeIf { pref.scope == Scope.PerTitle }
        fun choice(pref: Preference) = store.get(pref, local(pref))
        fun active(pref: Preference) = comfort.effective(pref, choice(pref))
        val sample = SettingsSample(
            fontScale(comfort.fontScale ?: 1f, size), active(BoldText), active(HighContrast),
            active(Captions), active(ReduceMotion), active(TwoPress)
        )

        fun toggle(pref: Preference, label: String, effect: String): SettingRow {
            val selected = choice(pref)
            val on = active(pref)
            val source = when {
                selected == Follow.Off && on -> "Off selected. Your phone requires this"
                selected == Follow.System -> "Follows your phone"
                else -> null
            }
            return SettingRow(label, effect, if (on) "On" else "Off", source, sample.takeUnless { pref == TwoPress }) {
                val next = Follow.entries[(choice(pref).ordinal + 1) % Follow.entries.size]
                store.set(pref, next, local(pref))
            }
        }

        val rows = when (section) {
            null -> sections.map { item ->
                SettingRow(item.label, "Open this section", "Open") { current.value = item }
            }
            Section.Reading -> listOf(
                SettingRow("Text size", "Text grows up to twice its usual size.",
                    "${(size * 100).roundToInt()}%", sample = sample) {
                    val old = store.get(TextScale)
                    store.set(TextScale, listOf(1f, 1.25f, 1.5f, 1.75f, 2f).firstOrNull { it > old } ?: 1f)
                },
                toggle(BoldText, "Bold text", "Letters have thicker strokes.")
            )
            Section.Sound -> listOf(toggle(Captions, "Captions", "Sounds appear as text."))
            Section.Motion -> listOf(
                toggle(ReduceMotion, "Reduce motion", "Transitions use less movement."),
                toggle(HighContrast, "High contrast", "Text stands out against a solid background.")
            )
            Section.Touch -> listOf(toggle(TwoPress, "Two presses", "Tap twice instead of holding to confirm."))
            else -> emptyList()
        }
        return SettingsView(section, rows + extras[section].orEmpty(), sample)
    }

    val view = combine(current, phone.reported, store.changes, linked) { page, comfort, _, extras ->
        render(page, comfort, extras)
    }.stateIn(scope, SharingStarted.Eagerly, render(null, phone.reported.value, linked.value))

    init {
        view.map { it.session }.distinctUntilChanged().onEach(applySession).launchIn(scope)
    }
}
