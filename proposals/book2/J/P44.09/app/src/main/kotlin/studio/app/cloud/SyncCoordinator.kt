package studio.app.cloud

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import studio.engine.save.Order
import studio.engine.save.SaveFile
import studio.kernel.TitleId
import studio.platform.net.Connectivity
import studio.platform.net.Link
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudVerify
import studio.services.core.cloud.SaveDecision
import studio.services.core.cloud.SavePolicy
import studio.services.core.cloud.UploadDispatch
import studio.services.core.identity.Identity
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef
import studio.services.core.outbound.Outbound
import studio.services.core.outbound.OutboundKind

/** One serialized app owner per title, surviving foreground, account and edition changes. */
internal class SyncCoordinator(
    private val window: Window,
    private val identity: Identity,
    private val network: Connectivity,
    private val elapsedMs: () -> Long,
    private val selected: () -> Selection?,
    private val consent: (Selection) -> Boolean,
    private val handlingInput: () -> Boolean,
    private val sessionOpen: () -> Boolean,
    private val quarantine: suspend (Selection, ByteArray) -> Unit,
    private val compare: suspend (Selection, SaveFile) -> Evidence,
) {
    /** Retain on the serialized title writer. Replacing the host retires its predecessor immediately. */
    class Window(val title: TitleId) {
        internal var owner = Any()
        internal var busy = false
        internal var lastAttempt: Long? = null
        internal var failedAt: Long? = null
    }

    class Evidence(val replay: CloudVerify.Replay, val edition: String?, val order: Order?)

    enum class Moment { Start, SignedIn, EpisodeEnd, Background }

    /** Replace on every change, even a return to the same profile, edition, consent or local revision. */
    class Selection(
        val player: PlayerRef,
        val client: CloudOffers,
        val outbound: Outbound,
        val title: TitleId,
        val edition: String,
        val local: Local?,
    )

    /** Only committed, active-slot revisions. Never pass a set-aside or uncertain copy here. */
    class Local(
        val player: PlayerRef,
        val title: TitleId,
        val edition: String,
        val meta: CloudMeta,
        bytes: ByteArray,
    ) {
        // A later observation can invalidate a review, never the fact that this revision was confirmed.
        internal var confirmed = false
        private val snapshot = bytes.copyOf()
        val valid = snapshot.size in 1 until 256 * 1024 && meta.bytes == snapshot.size
        fun bytes(): ByteArray = snapshot.copyOf()
    }

    /** A read-only proposal for a later title-page visit. Never an installation permit. */
    class Review(val selection: Selection, val offer: CloudOffer, val decision: SaveDecision)

    private val title = window.title
    private val owner = Any().also { window.owner = it }
    private var quiet: Selection? = null

    private fun confirm(selection: Selection, local: Local) {
        local.confirmed = true
        quiet = selection
    }

    private suspend fun inspect(original: Selection, offer: CloudOffer, eligible: () -> Boolean): Order? {
        var evidence: Evidence? = null
        val report = CloudVerify.inspectOffer(title, offer, eligible, { quarantine(original, it) }) { file ->
            val result = compare(original, file)
            evidence = result
            result.replay
        }
        if (report != CloudVerify.Report.Matched) return null
        return evidence?.takeIf { it.edition == original.edition }?.order
    }

    private fun tooSoon(since: Long?): Boolean {
        if (since == null) return false
        val now = elapsedMs()
        return now < since || now - since < 60_000L
    }

    suspend fun on(moment: Moment): Review? {
        if (window.owner !== owner || window.busy) return null
        if (handlingInput() || sessionOpen() || network.link.value == Link.None) return null
        window.busy = true
        try {
            currentCoroutineContext().ensureActive()
            val original = selected() ?: return null
            val local = original.local
            val writing = moment == Moment.EpisodeEnd || moment == Moment.Background
            if (original.title != title || original.edition.isBlank() || tooSoon(window.failedAt)) return null
            if (local != null && local.player !== original.player) return null
            if (local != null && (!local.valid || local.title != title || local.edition != original.edition)) return null
            if (writing && (local == null || original === quiet || tooSoon(window.lastAttempt))) return null

            fun current(): Boolean = window.owner === owner && selected() === original &&
                !handlingInput() && !sessionOpen() &&
                network.link.value != Link.None && consent(original) &&
                (identity.state.value as? IdentityState.SignedIn)?.player === original.player

            if (!current()) return null
            val result = original.client.offer(title)
            currentCoroutineContext().ensureActive()
            if (!current()) return null
            if (result !is Success) {
                window.failedAt = elapsedMs()
                return null
            }
            val offer = result.value
            fun eligible(): Boolean = current() && offer.title == title && offer.isCurrent()
            if (!eligible()) return null
            val remote = offer.meta
            if (remote == null && local?.confirmed == true) return null
            quiet = null
            if (local == null) return if (remote == null) null else Review(original, offer, SaveDecision.Nothing)
            val order = if (remote == null) null else inspect(original, offer, ::eligible)
            currentCoroutineContext().ensureActive()
            if (!eligible()) return null
            if (remote != null && order == null) {
                window.failedAt = elapsedMs()
                return null
            }
            val decision = SavePolicy.decide(local.meta, Success(remote), order, sessionOpen(), consent(original))
            when (decision) {
                SaveDecision.Nothing -> if (order == Order.Same) confirm(original, local)
                SaveDecision.TakeCloud, is SaveDecision.Ask -> return Review(original, offer, decision)
                SaveDecision.Upload -> {
                    if (!writing || !eligible() || tooSoon(window.lastAttempt)) return null
                    window.lastAttempt = elapsedMs()
                    val context = currentCoroutineContext()
                    var pending = true
                    var submitted = false
                    val dispatch = object : UploadDispatch {
                        override fun <T : Any> submit(send: () -> T): T? {
                            if (!pending) return null
                            pending = false
                            if (!context.isActive || !eligible()) return null
                            return original.outbound.send(OutboundKind.CloudSave) {
                                submitted = true
                                send()
                            }
                        }
                    }
                    try {
                        val uploaded = offer.upload(local.bytes(), local.meta, dispatch)
                        val confirmed = submitted && uploaded is Success
                        if (confirmed) local.confirmed = true
                        currentCoroutineContext().ensureActive()
                        if (!confirmed) window.failedAt = elapsedMs()
                        else if (current()) quiet = original
                    } finally {
                        pending = false
                        // A lost response may already have committed. Never retry immediately.
                        window.lastAttempt = elapsedMs()
                    }
                }
            }
            return null
        } finally {
            window.busy = false
        }
    }
}
