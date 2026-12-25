package studio.apps.evidence.objectviewer

import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.ir.Presentation

/**
 * UI-thread owner for one viewer. Bind full session publications, since replay can reuse
 * an identical interaction. Close before queuing an episode change or discarding the viewer.
 * The host supplies question eligibility and every selectable region, including misses.
 * Receipts can outlive close and may run inline on enqueue failure. Marshal to the UI
 * and check the original owner before updating its views.
 */
internal class SessionHotspots(
    private val session: TitleSession,
    private val accepts: (SessionState, InteractionView) -> Boolean,
    private val model: AssetId,
    regions: Set<String>,
    private val receipt: (Boolean) -> Unit = {},
) : AutoCloseable {
    constructor(
        session: TitleSession,
        tool: String,
        model: AssetId,
        regions: Set<String>,
        receipt: (Boolean) -> Unit = {},
    ) : this(session, { _, prompt -> tool.isNotBlank() && prompt.tool == tool }, model, regions, receipt)

    private val offered = regions.toSet()
    private var publication: SessionState? = null
    private var active: HotspotQuestion? = null
    private var closed = false

    fun bind(state: SessionState): HotspotQuestion? {
        if (closed || state !== session.state.value) return null
        if (publication !== state) {
            publication = state
            active = state.question()
        }
        return active
    }

    private fun SessionState.question(): HotspotQuestion? {
        if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
        if (director.mode != DirectorMode.IDLE || offered.isEmpty()) return null
        val prompt = interaction ?: return null
        if (prompt.present != Presentation.TOOL || !accepts(this, prompt)) return null
        return HotspotQuestion(prompt.index, model, offered)
    }

    fun confirm(
        question: HotspotQuestion,
        asset: AssetId,
        region: String,
    ) {
        val input = question.submission(active, asset, region) ?: return
        val expected = publication ?: return
        if (expected !== session.state.value) return
        active = null
        val report = receipt
        session.playFrom(expected, input) { accepted, _ -> report(accepted) }
    }

    override fun close() {
        closed = true
        active = null
        publication = null
    }
}
