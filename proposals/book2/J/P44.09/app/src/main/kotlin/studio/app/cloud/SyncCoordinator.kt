package studio.app.cloud

import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import studio.engine.save.Order
import studio.engine.save.SaveFile
import studio.kernel.TitleId
import studio.platform.net.Connectivity
import studio.platform.net.Link
import studio.services.core.cloud.Absence
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult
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
    private val stageQuarantine: suspend (Selection, ByteArray) -> () -> Unit,
    private val compare: suspend (Selection, SaveFile) -> Evidence,
) {
    /** Retain on the serialized title writer. Replacing the host retires its predecessor immediately. */
    class Window(val title: TitleId, val journal: ReceiptJournal? = null) {
        internal var owner = Any()
        internal var busy = false
        internal var lastAttempt: Long? = null
        internal var failedAt: Long? = null
        internal val receipts = mutableMapOf<PlayerRef, Receipt>()
    }

    internal class Receipt(val selection: Selection, val deletion: Tombstone? = null)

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
        val clientKey: Any = client,
        val scope: SaveScope? = local?.scope,
    )

    /** Only committed, active-slot revisions. Never pass a set-aside or uncertain copy here. */
    class Local(
        val player: PlayerRef,
        val title: TitleId,
        val edition: String,
        val meta: CloudMeta,
        bytes: ByteArray,
        val revision: Long? = null,
        val scope: SaveScope? = null,
    ) {
        // A later observation can invalidate a review, never the fact that this revision was confirmed.
        internal var confirmed = false
        private val snapshot = bytes.copyOf()
        val valid = snapshot.size in 1 until 256 * 1024 && meta.bytes == snapshot.size
        fun bytes(): ByteArray = snapshot.copyOf()
    }

    /** A read-only proposal for a later title-page visit. Never an installation permit. */
    class Review(val selection: Selection, val offer: CloudOffer, val decision: SaveDecision)

    /** The independent metadata authority issues a fresh object for this exact install and selection. */
    class RestorePermission(val selection: Selection)

    /** Expose facts and one accepted inspection, never a provider handle or an installation permit. */
    class Welcome(
        val meta: CloudMeta,
        val current: () -> Boolean,
        val retire: () -> Unit,
        val claim: () -> Boolean,
        val accept: suspend (selected: () -> Boolean) -> CloudVerify.Report?,
    )

    private var visit: Any? = null
    private val title = window.title
    private val owner = Any().also { window.owner = it }
    private var quiet: Selection? = null

    private fun confirm(selection: Selection, local: Local) {
        local.confirmed = true
        if (window.journal == null) window.receipts[local.player] = Receipt(selection)
        quiet = selection
    }

    private fun observed(selection: Selection, deletion: Tombstone): Boolean {
        val receipt = window.receipts[selection.player] ?: return false
        val saved = receipt.selection
        if (saved.clientKey !== selection.clientKey || saved.edition != selection.edition) return false
        val floor = saved.local?.revision ?: return false
        val revision = selection.local?.revision ?: return false
        if (floor <= 0 || revision <= 0) return false
        if (receipt.deletion == deletion) return revision > floor
        window.receipts[selection.player] = Receipt(if (revision > floor) selection else saved, deletion)
        return false
    }

    /** Stage privately off-thread. Only the original serialized writer may publish the staged rejection. */
    private suspend fun quarantine(original: Selection, live: () -> Boolean): suspend (ByteArray) -> Unit {
        val writer = currentCoroutineContext().minusKey(Job)
        suspend fun guarded(action: () -> Unit) = withContext(writer) {
            ensureActive()
            check(live() && window.journal?.intact() != false)
            action()
        }
        return { bytes ->
            guarded {}
            val publish = stageQuarantine(original, bytes)
            guarded(publish)
        }
    }

    private suspend fun inspect(original: Selection, offer: CloudOffer, eligible: () -> Boolean): Order? {
        val bytes = read(eligible) { offer.download(it) }
        if (bytes !is Success) return null
        var evidence: Evidence? = null
        val report = CloudVerify.inspect(title, bytes.value, quarantine(original, eligible)) { file ->
            val result = compare(original, file)
            evidence = result
            if (result.edition == original.edition) result.replay else CloudVerify.Replay.Unavailable
        }
        if (report != CloudVerify.Report.Matched) return null
        return evidence?.order
    }

    private fun tooSoon(since: Long?): Boolean {
        if (since == null) return false
        val now = elapsedMs()
        return now < since || now - since < 60_000L
    }

    private fun Selection.valid(): Boolean = this.title == this@SyncCoordinator.title && edition.isNotBlank() &&
        (local == null || local.valid && local.player === player && local.title == title && local.edition == edition)

    private fun available(): Boolean = window.owner === owner && !handlingInput() && !sessionOpen() &&
        network.link.value != Link.None

    private fun current(original: Selection, slot: Publication?): Boolean =
        available() && selected() === original &&
            (identity.state.value as? IdentityState.SignedIn)?.player === original.player &&
            (slot == null || window.journal?.current(slot) == true)

    private fun defer() {
        window.failedAt = elapsedMs()
        window.journal?.save(window)
    }

    /** Only the live, one-shot callback can admit the actual read. Reject an unguarded success. */
    private suspend fun <T> read(
        live: () -> Boolean,
        submit: suspend (() -> Boolean) -> CloudResult<T>,
    ): CloudResult<T>? {
        val context = currentCoroutineContext()
        context.ensureActive()
        if (!live()) return null
        var pending = true
        var admitted = false
        val intact: Boolean
        val result = try {
            submit {
                if (!pending) return@submit false
                pending = false
                admitted = context.isActive && window.journal?.intact() != false && live()
                admitted
            }
        } finally {
            pending = false
            // The title still owns this read on logout or cancellation. Check before releasing its window.
            intact = window.journal?.intact() != false
        }
        context.ensureActive()
        if (!intact || !live() || result is Success && !admitted) return null
        return result
    }

    /** First-install lookup at start or sign-in. This grant authorizes metadata only. */
    suspend fun welcome(permission: () -> RestorePermission?): Welcome? {
        if (window.busy || !available() || tooSoon(window.failedAt)) return null
        val token = Any()
        visit = token
        val grant = permission() ?: return null
        val original = grant.selection
        if (!original.valid() || original.local != null || original.scope == null) return null
        val journal = window.journal ?: return null
        if (!journal.restore(window, elapsedMs()) || tooSoon(window.failedAt)) return null
        val slot = journal.slot(original) as? EmptySlot ?: return null
        if (slot.through == null) return null
        fun retire() {
            if (visit === token) visit = null
        }
        fun live(): Boolean {
            if (visit !== token) return false
            if (permission() === grant && current(original, slot) && journal.intact()) return true
            retire()
            return false
        }
        window.busy = true
        val lookup = try {
            read(::live) { original.client.offer(title, it) } ?: return null
        } finally {
            window.busy = false
        }
        if (lookup !is Success) {
            defer()
            return null
        }
        val offer = lookup.value
        val meta = offer.meta ?: return null
        fun valid(choice: () -> Boolean = { true }): Boolean {
            if (visit !== token) return false
            var proved = false
            try {
                proved = choice() && live() && offer.title == title && offer.isCurrent() && visit === token
                return proved
            } finally {
                // Quarantine can catch a reader failure as a write error. Retire before it can return a report.
                if (!proved) retire()
            }
        }
        if (!valid()) return null
        var claimed = false
        var spent = false
        // A second renderer must neither start a new lineage nor retire the sheet already inspecting.
        fun claim(): Boolean {
            if (claimed || spent) return false
            claimed = true
            return valid()
        }
        return Welcome(meta, { valid() }, ::retire, ::claim) accept@{ selected ->
            if (spent) return@accept null
            spent = true
            if (window.busy || tooSoon(window.failedAt)) {
                retire()
                return@accept null
            }
            fun accepted(): Boolean = valid(selected)
            var delivered = false
            window.busy = true
            try {
                val bytes = read(::accepted) { offer.download(it) } ?: return@accept null
                val report = if (bytes is Success) {
                    CloudVerify.inspect(title, bytes.value, quarantine(original, ::accepted)) { save ->
                        val proof = compare(original, save)
                        if (proof.edition == original.edition) proof.replay else CloudVerify.Replay.Unavailable
                    }
                } else CloudVerify.Report.Pending
                currentCoroutineContext().ensureActive()
                if (!accepted()) return@accept null
                if (report == CloudVerify.Report.Pending ||
                    report is CloudVerify.Report.Refused && !report.quarantined
                ) defer()
                delivered = true
                report
            } finally {
                // The sheet checks current again on a real report. Never revive an interrupted choice.
                if (!delivered) retire()
                window.busy = false
            }
        }
    }

    /** Observe for settings only. Bind this one-shot action to the confirmation on this visit. */
    suspend fun deletion(): (suspend () -> Boolean)? {
        if (window.busy || !available()) return null
        val journal = window.journal ?: return null
        val original = selected() ?: return null
        if (!original.valid() || !journal.restore(window, elapsedMs())) return null
        val slot = journal.slot(original) ?: return null
        window.busy = true
        val offer = try {
            val result = read({ current(original, slot) }) { original.client.offer(title, it) }
            (result as? Success)?.value ?: return null
        } finally {
            window.busy = false
        }
        fun live(): Boolean = current(original, slot) && offer.isCurrent()
        if (offer.title != title || offer.meta == null || !live()) return null
        val deletion = Tombstone(offer.deletionId ?: return null, original.edition)
        var used = false
        return confirm@{
            if (used) return@confirm false
            used = true
            val context = currentCoroutineContext()
            context.ensureActive()
            if (window.busy || !live() || !journal.intact()) return@confirm false
            var pending = true
            var admitted = false
            window.busy = true
            try {
                val result = offer.delete {
                    if (!pending) return@delete false
                    pending = false
                    // Persist before removal. Cancellation or a lost reply cannot roll this floor back.
                    admitted = context.isActive && live() &&
                        when (slot) {
                            is EmptySlot -> slot.through?.let { journal.save(window, it, deletion = deletion) }
                                ?: journal.intact()
                            is ActiveSlot -> journal.save(window, slot.through ?: slot.commit, deletion = deletion)
                        }
                    admitted
                }
                context.ensureActive()
                admitted && result is Success && current(original, slot) && journal.intact()
            } finally {
                pending = false
                window.busy = false
            }
        }
    }

    suspend fun on(moment: Moment): Review? {
        if (window.busy || !available()) return null
        window.busy = true
        try {
            currentCoroutineContext().ensureActive()
            val original = selected() ?: return null
            val local = original.local
            val journal = window.journal
            if (journal != null && !journal.restore(window, elapsedMs())) return null
            val writing = moment == Moment.EpisodeEnd || moment == Moment.Background
            if (!original.valid() || tooSoon(window.failedAt)) return null
            if (writing && (local == null || original === quiet || tooSoon(window.lastAttempt))) return null

            val slot = if (journal != null) journal.slot(original) ?: return null else null
            val active = slot as? ActiveSlot
            val commit = active?.commit
            val through = active?.through
            fun current(): Boolean = current(original, slot) && consent(original)

            val result = read(::current) { original.client.offer(title, it) } ?: return null
            if (result !is Success) {
                defer()
                return null
            }
            val offer = result.value
            var continuous = true
            fun eligible(): Boolean {
                if (!continuous) return false
                // A quarantine guard may throw and be caught as a failed write. Never reuse a lost observation.
                continuous = false
                continuous = current() && offer.title == title && offer.isCurrent()
                return continuous
            }
            if (!eligible()) return null
            val remote = offer.meta
            var deletion: Tombstone? = null
            if (remote == null && local != null) {
                if (offer.absence == Absence.Unknown) return null
                if (offer.absence == Absence.Deleted) {
                    deletion = Tombstone(offer.deletionId ?: return null, original.edition)
                    val known = if (commit == null) observed(original, deletion)
                        else journal!!.observed(window, through ?: commit, deletion)
                    if (!known) return null
                }
                if (local.confirmed) return null
            }
            quiet = null
            if (local == null) return if (remote == null) null else Review(original, offer, SaveDecision.Nothing)
            val order = if (remote == null) null else inspect(original, offer, ::eligible)
            currentCoroutineContext().ensureActive()
            if (!eligible() || journal?.intact() == false) return null
            if (remote != null && order == null) {
                defer()
                return null
            }
            val decision = SavePolicy.decide(local.meta, Success(remote), order, sessionOpen(), consent(original))
            when (decision) {
                SaveDecision.Nothing -> if (order == Order.Same) {
                    if (journal?.save(window, commit) == false) return null
                    confirm(original, local)
                }
                SaveDecision.TakeCloud, is SaveDecision.Ask -> return Review(original, offer, decision)
                SaveDecision.Upload -> {
                    if (!writing || !eligible() || tooSoon(window.lastAttempt)) return null
                    if (commit != null && !journal!!.permits(commit)) return null
                    window.lastAttempt = elapsedMs()
                    // An interrupted attempt protects this revision and retains the exact observed deletion.
                    if (journal?.save(window, commit, pending = true, deletion = deletion) == false) return null
                    val context = currentCoroutineContext()
                    var pending = true
                    var submitted = false
                    var rejected = false
                    val dispatch = object : UploadDispatch {
                        override fun <T : Any> submit(send: () -> T): T? {
                            if (!pending) return null
                            pending = false
                            if (journal?.intact() == false || !context.isActive || !eligible()) return null
                            return original.outbound.send(OutboundKind.CloudSave) {
                                submitted = true
                                send()
                            }
                        }
                    }
                    try {
                        val uploaded = offer.upload(local.bytes(), local.meta, dispatch)
                        val confirmed = submitted && uploaded is Success
                        rejected = uploaded == studio.services.core.cloud.CloudResult.Failure.Quota
                        if (confirmed) local.confirmed = true
                        currentCoroutineContext().ensureActive()
                        if (!confirmed) window.failedAt = elapsedMs()
                        else if (current()) quiet = original
                    } finally {
                        pending = false
                        // A lost response may already have committed. Never retry immediately.
                        window.lastAttempt = elapsedMs()
                        if (submitted && !rejected && journal == null) window.receipts[local.player] = Receipt(original)
                        if ((!submitted || rejected) && commit != null) journal!!.rejected(commit)
                        journal?.save(window)
                    }
                }
            }
            return null
        } finally {
            window.busy = false
        }
    }
}
