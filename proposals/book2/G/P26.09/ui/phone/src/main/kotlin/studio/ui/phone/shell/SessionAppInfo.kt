package studio.ui.phone.shell

import studio.engine.query.AppDisclosure
import studio.engine.query.AppNotice
import studio.engine.query.appInfoFacts
import studio.engine.query.routeAppInfo
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.AppDef
import studio.ui.phone.shell.AppInfoPage.Attempt
import studio.ui.phone.shell.AppInfoPage.Frame

/** One home slot. The journal and UI executor must outlive the slot and its pending commands. */
internal class SessionAppInfo(
    private val session: TitleSession,
    private val journal: AppInfoHost.Journal,
    labels: AppInfoPage.Labels,
    private val visible: () -> AppDef?,
    private val onUi: (() -> Unit) -> Unit,
    private val miss: (SessionState) -> Unit,
) {
    private var expected: SessionState? = null
    private var frame: Frame? = null
    private val host = AppInfoHost(labels, journal, ::current) { attempt, input ->
        val source = expected
        source != null && frame?.attempt === attempt && frame?.facts?.answer == input.target &&
            session.routeAppInfo(source, input, miss) {
                journal.submit(source) { complete ->
                    session.playFrom(source, input) { accepted, _ -> onUi { complete(accepted) } }
                }
            }
    }

    private fun current(): Frame? {
        val shown = frame ?: return null
        val source = expected ?: return null
        return shown.takeIf { visible() === shown.facts.app && frame === shown && session.state.value === source }
    }

    /** Pass just the validated disclosures already displayed for this publication. */
    fun longPress(
        source: SessionState,
        storage: String?,
        disclosure: AppDisclosure,
        notices: Map<Int, AppNotice>,
    ): AppInfoHost.Menu? {
        dismiss()
        val icon = visible() ?: return null
        val ready = journal.ready(source)
        val facts = session.appInfoFacts(source, icon, storage, disclosure, ready, notices) ?: return null
        val attempt = if (facts.answer == null) null else source.interaction?.let { Attempt(source.playback, it.index) }
        expected = source
        val next = Frame(facts, attempt)
        frame = next
        return host.longPress(next)
    }

    fun dismiss() {
        frame = null
        expected = null
    }
}
