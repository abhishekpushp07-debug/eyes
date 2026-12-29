package studio.ui.phone.shell

import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.ui.phone.shell.AppInfoPage.Attempt
import studio.ui.phone.shell.AppInfoPage.Binding
import studio.ui.phone.shell.AppInfoPage.Frame
import studio.ui.phone.shell.AppInfoPage.Labels

/** UI thread only. Retain the same journal across all views of a board and its pending edits. */
internal class AppInfoHost(
    private val labels: Labels,
    private val journal: Journal,
    private val current: () -> Frame?,
    private val dispatch: (Attempt, Input.Submit) -> Boolean,
) {
    /** Outlives the views. The child writer alone receives its terminal callback. */
    class Journal {
        private class Child(val ticket: Any, var committed: Boolean? = null)
        private var child: Child? = null
        private var accepted: SessionState? = null
        private var sending = false
        var revision: Any? = Any()
            private set

        /** Reserve before dispatch. Returning from dispatch is not a terminal receipt. */
        fun begin(edit: Any, dispatch: (terminal: (Boolean) -> Boolean) -> Unit): Boolean =
            send(revision) { reserve(edit, dispatch) }

        private fun reserve(edit: Any, dispatch: (terminal: (Boolean) -> Boolean) -> Unit): Boolean {
            if (child?.ticket === edit) return false
            val active = Child(edit)
            child = active
            revision = null
            dispatch { applied -> record(active, applied) }
            return true
        }

        fun ready(frame: SessionState): Boolean = revision != null && accepted !== frame

        /** Inside the guarded send only. Keep the mailbox reservation until delivery on the UI thread. */
        fun submit(frame: SessionState, play: (complete: (Boolean) -> Unit) -> Unit): Boolean {
            if (!sending || !ready(frame)) return false
            val ticket = Any()
            return reserve(ticket) { terminal ->
                play { applied ->
                    if (terminal(applied)) {
                        if (applied) accepted = frame
                        acknowledge(ticket)
                    }
                }
            }
        }

        private fun record(active: Child, applied: Boolean): Boolean {
            if (child !== active) return false
            if (active.committed != null && active.committed != applied) {
                lost()
                return false
            }
            active.committed = applied
            return true
        }

        fun acknowledge(edit: Any): Boolean {
            val active = child ?: return false
            if (active.ticket !== edit || active.committed == null) return false
            if (revision == null) revision = Any()
            return true
        }

        // Invalidate all views until the writer can reconstruct a new trusted session.
        fun lost() {
            child = null
            revision = null
        }

        fun send(expected: Any?, write: () -> Boolean): Boolean {
            if (sending || expected == null || revision !== expected) return false
            sending = true
            return try {
                write()
            } catch (error: Throwable) {
                lost()
                throw error
            } finally {
                sending = false
            }
        }
    }

    private var menu: Menu? = null
    private var active: Placement? = null

    /** Call synchronously for the long-pressed visible icon. Only queue the returned actions. */
    fun longPress(frame: Frame): Menu {
        active?.dismiss()
        return Menu(frame, journal.revision).also { menu = it }
    }

    inner class Menu internal constructor(private val frame: Frame, private val revision: Any?) {
        val label = labels.appInfo
        private var opened = false

        fun dismiss() {
            if (menu === this) menu = null
        }

        fun open(): Placement? {
            if (menu !== this || opened) return null
            opened = true
            return try {
                if (journal.revision !== revision || current() !== frame || menu !== this ||
                    journal.revision !== revision
                ) return null
                Placement(frame, revision).also { active = it }
            } finally {
                dismiss()
            }
        }
    }

    inner class Placement internal constructor(private val frame: Frame, private val revision: Any?) {
        private val binding = Binding(if (revision == null) frame.copy(attempt = null) else frame)
        private var started = false
        private fun isCurrent() = active === this && binding.isCurrent() && journal.revision === revision
        private fun live(): Boolean {
            if (isCurrent() && current() === frame && isCurrent()) return true
            dismiss()
            return false
        }

        fun mount(): AppInfoPage? {
            if (!isCurrent() || started) return null
            started = true
            val scoped = with(labels) {
                Labels(appInfo, installedBy, installedOn, permissions, none, storage, useAsAnswer) { at ->
                    if (live()) grantTime(at) else ""
                }
            }
            return try {
                if (!live()) return null
                AppInfoPage(binding, scoped, { if (isCurrent()) current() else null }) { attempt, details ->
                    isCurrent() && journal.send(revision) { dispatch(attempt, Input.Submit(attempt.question, details)) }
                }.takeIf { live() }
            } catch (failure: Throwable) {
                dismiss()
                throw failure
            }
        }

        fun dismiss() {
            if (active !== this) return
            active = null
            binding.dismiss()
        }
    }
}
