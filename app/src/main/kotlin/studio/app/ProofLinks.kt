package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.chat.proof.ConversationProof
import studio.apps.evidence.detail.EvidenceAnswers
import studio.apps.evidence.detail.PinDestination
import studio.engine.director.DirectorMode
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.Presentation

/** The installation owns the request between the board leaving and its conversation mounting. */
@Stable
internal class ProofLinks(
    private val owner: TitleSession,
    private val open: (ThreadId, Int) -> Boolean,
) {
    private class Request(
        val frame: SessionState,
        val key: String,
    )

    private val playback = owner.state.value.playback
    private val selectors = owner.selectors
    private var selected: String? = null
    private var queued by mutableStateOf<Request?>(null)

    val answers =
        EvidenceAnswers(
            destinations = { key ->
                val frame by owner.state.collectAsState()
                listOfNotNull(destination(frame, key))
            },
            route = { selected = it },
            attach = ::attach,
        )

    fun shownTo(key: String): List<String> = selectors.pinFacts(key)?.shownTo.orEmpty()

    fun savedAt(key: String): String? = selectors.pinFacts(key)?.savedAt

    internal fun destination(
        frame: SessionState,
        key: String,
    ): PinDestination? {
        if (!available(frame)) return null
        val question = frame.interaction?.takeIf { it.present == Presentation.PROOF } ?: return null
        val line = question.anchor ?: return null
        val facts = selectors.pinFacts(key)?.takeUnless { it.alreadyShown } ?: return null
        val token = "$playback/${frame.committedInputs}/${question.index}"
        return PinDestination(line.thread.value, token, true, facts.recipient)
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
        val frame = owner.state.value
        val current = destination(frame, key) ?: return
        val line = frame.interaction?.anchor ?: return
        if (conversation != current.conversation || token != current.interaction) return
        if (open(line.thread, line.seq)) queued = Request(frame, key)
    }

    @Composable
    fun Receive(proof: ConversationProof) {
        val request = queued ?: return
        LaunchedEffect(request, proof) {
            if (queued === request) {
                queued = null
                val frame = owner.state.value
                val matched = frame.view === request.frame.view && proof.thread == frame.interaction?.anchor?.thread
                if (matched && destination(frame, request.key) != null) proof.useFromDetail(request.key)
            }
        }
    }
}
