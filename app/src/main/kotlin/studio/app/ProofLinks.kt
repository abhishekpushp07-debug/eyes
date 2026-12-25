package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.chat.proof.ConversationProof
import studio.apps.evidence.detail.EvidenceAnswers
import studio.apps.evidence.detail.PinDestination
import studio.engine.director.DirectorMode
import studio.engine.query.AnchorView
import studio.engine.query.Selectors.ProofChoice
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.surfaces.compare.acceptsComparisonPin
import studio.surfaces.compare.submitComparisonPin

/** The installation owns the request between the board leaving and its conversation mounting. */
@Stable
internal class ProofLinks(
    private val owner: TitleSession,
    private val open: (ThreadId, Int) -> Boolean,
) {
    private class Request(
        val frame: SessionState,
        val key: String,
        val line: AnchorView,
        val destination: PinDestination,
        val proof: ProofChoice? = null,
    )

    private val playback = owner.state.value.playback
    private val selectors = owner.selectors
    private var selected: String? = null
    private var queued by mutableStateOf<Request?>(null)

    val answers =
        EvidenceAnswers(
            destinations = { key ->
                val frame by owner.state.collectAsState()
                destinations(frame, key)
            },
            route = { selected = it },
            attach = ::attach,
        )

    internal fun destinations(
        frame: SessionState,
        key: String,
    ): List<PinDestination> = requests(frame, key).map { it.destination }

    private fun requests(
        frame: SessionState,
        key: String,
    ): List<Request> {
        if (!available(frame)) return emptyList()
        val token = "$playback/${frame.committedInputs}/"
        return buildList {
            for (proof in selectors.proofChoices(key)) {
                val destination = PinDestination(proof.line.thread.value, token + proof.index, true, proof.recipient)
                add(Request(frame, key, proof.line, destination, proof))
            }
            val source = selectors.comparisonSource() ?: return@buildList
            val id = PinId.of(key).getOrNull() ?: return@buildList
            val index = frame.interaction?.index ?: return@buildList
            if (owner.acceptsComparisonPin(frame, id)) {
                val destination = PinDestination(source.thread.value, token + index, true, requiresConfirmation = true)
                add(Request(frame, key, source, destination))
            }
        }
    }

    private fun available(frame: SessionState): Boolean =
        owner.state.value === frame && frame.playback == playback && frame.status == SessionStatus.PLAYING &&
            frame.director.mode == DirectorMode.IDLE && !frame.director.locked && frame.director.gate == null

    private fun attach(
        token: String,
        key: String,
    ) {
        val conversation = selected ?: return
        selected = null
        val request =
            requests(owner.state.value, key).singleOrNull {
                it.destination.interaction == token && it.destination.conversation == conversation
            } ?: return
        if (open(request.line.thread, request.line.seq)) queued = request
    }

    private fun current(thread: ThreadId): Request? {
        val pending = queued ?: return null
        val frame = owner.state.value
        if (!available(frame) || pending.frame.view !== frame.view || pending.line.thread != thread) return null
        return pending
    }

    fun requestedProof(thread: ThreadId): ProofChoice? = current(thread)?.proof

    fun onConversationReady(thread: ThreadId) {
        val request = current(thread) ?: return
        val frame = owner.state.value
        if (request.proof != null || frame.director.focus != OpContext.InThread(thread)) return
        queued = null
        val id = PinId.of(request.key).getOrNull() ?: return
        owner.submitComparisonPin(frame, id)
    }

    @Composable
    fun Receive(proof: ConversationProof) {
        val request = queued ?: return
        LaunchedEffect(request, proof) {
            if (request.proof != null && current(proof.thread) === request) {
                queued = null
                if (proof.useFromDetail(request.key)) return@LaunchedEffect
            }
        }
    }
}
