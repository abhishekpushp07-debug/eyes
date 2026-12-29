package studio.app.cloud

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.save.Order
import studio.kernel.TitleId
import studio.platform.net.Connectivity
import studio.platform.net.Link
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.SaveDecision
import studio.services.core.cloud.SavePolicy
import studio.services.core.identity.Identity
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef

/** One serialized app owner per title, surviving foreground, account and edition changes. */
internal class SyncCoordinator(
    private val title: TitleId,
    private val identity: Identity,
    private val network: Connectivity,
    private val elapsedMs: () -> Long,
    private val selected: () -> Selection?,
    private val consent: (Selection) -> Boolean,
    private val handlingInput: () -> Boolean,
    private val sessionOpen: () -> Boolean,
    private val verifiedOrder: suspend (Selection, CloudOffer, () -> Boolean) -> Order?,
) {
    enum class Moment { Start, SignedIn, EpisodeEnd, Background }

    /** Replace on every change, even a return to the same profile, edition, consent or local revision. */
    class Selection(
        val player: PlayerRef,
        val client: CloudOffers,
        val title: TitleId,
        val edition: String,
        val local: Local?,
    )

    /** Only committed, active-slot revisions. Never pass a set-aside or uncertain copy here. */
    class Local(val title: TitleId, val edition: String, val meta: CloudMeta, bytes: ByteArray) {
        private val snapshot = bytes.copyOf()
        val valid = snapshot.size in 1 until 256 * 1024 && meta.bytes == snapshot.size
        fun bytes(): ByteArray = snapshot.copyOf()
    }

    /** A read-only proposal for a later title-page visit. Never an installation permit. */
    class Review(val selection: Selection, val offer: CloudOffer, val decision: SaveDecision)

    private var busy = false
    private var lastAttempt: Long? = null
    private var failedAt: Long? = null
    private var confirmed: Selection? = null

    private fun tooSoon(since: Long?): Boolean {
        if (since == null) return false
        val now = elapsedMs()
        return now < since || now - since < 60_000L
    }

    suspend fun on(moment: Moment): Review? {
        if (busy || handlingInput() || sessionOpen() || network.link.value == Link.None) return null
        busy = true
        try {
            currentCoroutineContext().ensureActive()
            val original = selected() ?: return null
            val local = original.local
            val writing = moment == Moment.EpisodeEnd || moment == Moment.Background
            if (original.title != title || original.edition.isBlank() || tooSoon(failedAt)) return null
            if (local != null && (!local.valid || local.title != title || local.edition != original.edition)) return null
            if (writing && (local == null || original === confirmed || tooSoon(lastAttempt))) return null

            fun current(): Boolean = selected() === original && !handlingInput() && !sessionOpen() &&
                network.link.value != Link.None && consent(original) &&
                (identity.state.value as? IdentityState.SignedIn)?.player === original.player

            if (!current()) return null
            val result = original.client.offer(title)
            currentCoroutineContext().ensureActive()
            if (!current()) return null
            if (result !is Success) {
                failedAt = elapsedMs()
                return null
            }
            val offer = result.value
            fun eligible(): Boolean = current() && offer.title == title && offer.isCurrent()
            if (!eligible()) return null
            val remote = offer.meta
            val previous = confirmed
            if (remote == null && previous?.player === original.player && previous.local === local) return null
            confirmed = null
            if (local == null) return if (remote == null) null else Review(original, offer, SaveDecision.Nothing)
            val order = if (remote == null) null else verifiedOrder(original, offer, ::eligible)
            currentCoroutineContext().ensureActive()
            if (!eligible()) return null
            if (remote != null && order == null) {
                failedAt = elapsedMs()
                return null
            }
            val decision = SavePolicy.decide(local.meta, Success(remote), order, sessionOpen(), consent(original))
            when (decision) {
                SaveDecision.Nothing -> if (order == Order.Same) confirmed = original
                SaveDecision.TakeCloud, is SaveDecision.Ask -> return Review(original, offer, decision)
                SaveDecision.Upload -> {
                    if (!writing || !eligible() || tooSoon(lastAttempt)) return null
                    lastAttempt = elapsedMs()
                    try {
                        val uploaded = offer.upload(local.bytes(), local.meta)
                        currentCoroutineContext().ensureActive()
                        if (uploaded !is Success) failedAt = elapsedMs()
                        else if (current()) confirmed = original
                    } finally {
                        // A lost response may already have committed. Never retry immediately.
                        lastAttempt = elapsedMs()
                    }
                }
            }
            return null
        } finally {
            busy = false
        }
    }
}
