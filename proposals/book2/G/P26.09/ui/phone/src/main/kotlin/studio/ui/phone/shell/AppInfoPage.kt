package studio.ui.phone.shell

import studio.engine.query.AppFacts
import studio.kernel.StoryInstant
import studio.script.model.ir.Details

/**
 * UI-thread model for the App info menu entry. Each publication replaces the previous App info
 * panel on this attempt. Dispose the old page on close or before changing attempts.
 */
internal class AppInfoPage(
    binding: Binding,
    labels: Labels,
    current: () -> Frame?,
    dispatch: (Attempt, Details) -> Boolean,
) {
    constructor(
        frame: Frame,
        labels: Labels,
        current: () -> Frame?,
        dispatch: (Attempt, Details) -> Boolean,
    ) : this(Binding(frame), labels, current, dispatch)

    /** Reserve the attempt at visibility change, before any deferred construction. */
    class Binding(val frame: Frame) {
        val owner = Any()

        init {
            frame.attempt?.mount(owner)
        }

        fun isCurrent() = frame.attempt?.owns(owner) != false

        fun dismiss() {
            frame.attempt?.dismiss(owner)
        }
    }

    /** Create a new identity on every question entry, retry or playback change. Keep it through redraws. */
    class Attempt(val playback: Long, val question: Int) {
        // Share this guard across pages and synchronous remounts of the same question.
        private var busy = false
        private var spent = false
        private var panel: Any? = null

        internal fun mount(owner: Any) {
            panel = owner
        }

        internal fun owns(owner: Any) = panel === owner

        internal fun dismiss(owner: Any) {
            if (panel === owner) panel = null
        }

        internal fun send(owner: Any, isCurrent: () -> Boolean, block: () -> Boolean): Boolean {
            if (panel !== owner || busy || spent) return false
            busy = true
            return try {
                // The lookup may synchronously dismiss or replace us and still return its old snapshot.
                if (!isCurrent() || panel !== owner) return false
                // An interrupt can follow the write. Only a definitive refusal permits a retry.
                spent = true
                block().also { spent = it }
            } finally {
                busy = false
            }
        }
    }

    /** Keep the exact frame while displayed. Publish a fresh frame on replacement, null when hidden. */
    data class Frame(val facts: AppFacts, val attempt: Attempt?)

    class Labels(
        val appInfo: String,
        val installedBy: String,
        val installedOn: String,
        val permissions: String,
        val none: String,
        val storage: String,
        val useAsAnswer: String,
        val grantTime: (StoryInstant) -> String,
    )

    class Row(val label: String, val value: String, val answer: Action?)

    class Action(val label: String, private val submit: () -> Boolean) {
        private var used = false

        fun confirm(): Boolean {
            if (used) return false
            used = true
            return submit()
        }
    }

    private val frame = binding.frame
    private val owner = binding.owner
    private val attempt = frame.attempt

    /** A delayed disposal callback belongs only to the mount that created it. */
    fun dismiss() {
        attempt?.dismiss(owner)
    }

    val menuLabel = labels.appInfo
    val app = frame.facts.app
    val answer: Action? =
        frame.facts.answer?.let { target ->
            val active = attempt ?: return@let null
            Action(labels.useAsAnswer) {
                active.send(owner, { current() === frame }) { dispatch(active, target) }
            }
        }

    val rows: List<Row> =
        buildList {
            frame.facts.install?.let { install ->
                add(Row(labels.installedBy, install.by, answer))
                add(Row(labels.installedOn, install.day.format(), answer))
            }
            if (frame.facts.grants.isEmpty()) add(Row(labels.permissions, labels.none, answer))
            for (grant in frame.facts.grants) {
                add(Row(grant.permission, labels.grantTime(grant.at), answer))
            }
            frame.facts.storage?.let { add(Row(labels.storage, it, answer)) }
        }
}
