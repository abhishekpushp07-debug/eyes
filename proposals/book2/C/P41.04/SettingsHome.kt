package studio.ui.hub.settings

import java.lang.ref.WeakReference
import kotlinx.coroutines.*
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

data class SettingsView(
    val section: Section?,
    val rows: List<SettingRow>,
    val session: SettingsSample,
    internal val live: () -> Boolean = { false }
)

fun SettingsStore.settingsSample(phone: ComfortSnapshot, title: TitleId?): SettingsSample {
    fun on(pref: Preference) = phone.effective(pref, get(pref, title.takeIf { pref.scope == Scope.PerTitle }))
    return SettingsSample(fontScale(phone.fontScale ?: 1f, get(TextScale)), on(BoldText),
        on(HighContrast), on(Captions), on(ReduceMotion), on(TwoPress))
}

class SettingsHome(
    scope: CoroutineScope,
    private val store: SettingsStore,
    private val phone: SystemComfort,
    private val title: TitleId?,
    private val opener: Opener,
    private val linked: StateFlow<Map<Section, List<SettingRow>>>,
    applySession: (SettingsSample) -> Unit,
    private val leave: (Opener) -> Unit,
    private val readingRows: SettingsStore.(SettingsSample) -> List<SettingRow> = { emptyList() }
) {
    private val owner = CoroutineScope(scope.coroutineContext + Job(scope.coroutineContext[Job]))
    private class Page(val section: Section?)
    private val current = MutableStateFlow(Page(null))
    private val sections = Section.entries - setOf(Section.Account, Section.Purchases, Section.Privacy)
    private var dispatching = false
    private var reading: Any? = null
    private var editing: Section? = null
    private val observed = mutableListOf<SettingRow>()
    // A delayed result can restore removed callbacks. Do not keep their writers alive.
    private val pending = mutableListOf<WeakReference<() -> Unit>>()

    private fun SettingRow.perform(): Boolean {
        val action = activate
        if (action is SettingAction) return action.perform()
        action()
        return true
    }

    /** On the display owner, pass the exact publication and row bound to the focused node. */
    fun activate(screen: SettingsView, focused: SettingRow): Boolean {
        if (screen !== view.value || !screen.live() || screen.rows.none { it === focused }) return false
        return focused.perform()
    }

    class Readback internal constructor(
        internal val screen: SettingsView,
        internal val opening: Any,
        internal val report: ComfortSnapshot?
    ) {
        internal val id = Any()
    }

    // ComfortPort retains a fresh validated copy per change. A value-only adapter need not.
    private fun phoneReport() = (phone as? ComfortPort)?.reported?.value

    private fun canRead(screen: SettingsView, opening: Any, active: Any?) =
        !dispatching && opening === active && screen.section != null && screen === view.value && screen.live()

    /** Capture the right to publish before starting a delayed read on the original writer. */
    fun beginReadback(screen: SettingsView, opening: Any, active: Any?): Readback? {
        if (!canRead(screen, opening, active)) return null
        return Readback(screen, opening, phoneReport()).also { reading = it.id }
    }

    /** On the display owner, retire just this request without disturbing a newer one. */
    fun cancelReadback(read: Readback): Boolean {
        if (reading !== read.id) return false
        reading = null
        return true
    }

    /** On the display owner, consume only this read, even if publication fails or changes nothing. */
    fun publishReadback(read: Readback, active: Any?, publish: () -> Unit): Boolean {
        if (!cancelReadback(read) || !canRead(read.screen, read.opening, active)) return false
        if (read.report !== phoneReport()) return false
        dispatching = true
        try {
            publish()
            return true
        } finally {
            dispatching = false
        }
    }

    fun back(screen: SettingsView): Boolean {
        if (screen !== view.value || !screen.live()) return false
        back()
        return true
    }

    fun back() {
        if (!owner.isActive) return
        reading = null
        if (current.value.section != null) current.value = Page(null)
        else {
            owner.cancel()
            leave(opener)
        }
    }

    private fun live(
        page: Page, comfort: ComfortSnapshot, revision: Long, extras: Map<Section, List<SettingRow>>
    ) = owner.isActive && page === current.value && comfort == phone.reported.value &&
        revision == store.changes.value && extras === linked.value

    private fun render(
        page: Page, comfort: ComfortSnapshot, extras: Map<Section, List<SettingRow>>,
        revision: Long = store.changes.value
    ): SettingsView {
        // A replacement may render and disappear before its writer reports failure.
        editing?.let { observed.addAll(extras[it].orEmpty()) }
        val section = page.section
        val sample = store.settingsSample(comfort, title)
        val size = store.get(TextScale)
        fun local(pref: Preference) = title.takeIf { pref.scope == Scope.PerTitle }
        fun choice(pref: Preference) = store.get(pref, local(pref))

        fun toggle(pref: Preference, label: String, effect: String): SettingRow {
            val selected = choice(pref)
            val on = comfort.effective(pref, selected)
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
                SettingRow(item.label, "Open this section", "Open") { current.value = Page(item) }
            }
            Section.Reading -> listOf(
                SettingRow("Text size", "Text grows up to twice its usual size.",
                    "${(size * 100).roundToInt()}%", sample = sample) {
                    val old = store.get(TextScale)
                    store.set(TextScale, listOf(1f, 1.25f, 1.5f, 1.75f, 2f).firstOrNull { it > old } ?: 1f)
                },
                toggle(BoldText, "Bold text", "Letters have thicker strokes.")
            ) + store.readingRows(sample)
            Section.Sound -> listOf(toggle(Captions, "Captions", "Sounds appear as text."))
            Section.Motion -> listOf(
                toggle(ReduceMotion, "Reduce motion", "Transitions use less movement."),
                toggle(HighContrast, "High contrast", "Text stands out against a solid background.")
            )
            Section.Touch -> listOf(toggle(TwoPress, "Two presses", "Tap twice instead of holding to confirm."))
            else -> emptyList()
        }
        val guarded = (rows + extras[section].orEmpty()).mapIndexed { index, row ->
            // Local controls read the latest setting. Linked callbacks may capture their owner's old value.
            val local = index < rows.size
            row.copy(activate = SettingAction {
                if (dispatching || !owner.isActive || current.value !== page) return@SettingAction false
                val bindings = linked.value[section].orEmpty()
                if (!local && (bindings.none { it === row } || pending.any { it.get() === row.activate })) {
                    return@SettingAction false
                }
                val started = store.changes.value
                // A writer or a synchronous observer can call back before its result is known.
                dispatching = true
                if (!local) editing = section
                try {
                    // Only an explicit refusal guarantees that a linked writer made no change.
                    val accepted = row.perform()
                    if (!local && accepted) reading = null
                    accepted
                } catch (failure: Throwable) {
                    if (!local) reading = null
                    // A changed revision and a lost reply require the owner to read back and bind a fresh edit.
                    if (!local && started != store.changes.value) {
                        pending.removeAll { it.get() == null }
                        pending += WeakReference(row.activate)
                        observed.addAll(linked.value[section].orEmpty())
                        for (candidate in observed) {
                            val action = candidate.activate
                            val rebound = candidate.editKey === row.editKey && bindings.none { it.activate === action }
                            if (rebound && pending.none { it.get() === action }) pending += WeakReference(action)
                        }
                    }
                    throw failure
                } finally {
                    observed.clear()
                    editing = null
                    dispatching = false
                }
            })
        }
        return SettingsView(section, guarded, sample) { live(page, comfort, revision, extras) }
    }

    val view = combineTransform(current, phone.reported, store.changes, linked) { page, comfort, revision, extras ->
        if (!live(page, comfort, revision, extras)) return@combineTransform
        val screen = render(page, comfort, extras, revision)
        // Measuring the preview can change settings or navigate. The new inputs queue their own render.
        if (screen.live()) emit(screen)
    }.stateIn(owner, SharingStarted.Eagerly, render(current.value, phone.reported.value, linked.value))

    init {
        view.map { it.session }.distinctUntilChanged().onEach(applySession).launchIn(owner)
    }
}
