package studio.ui.hub

import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.services.core.pay.*
import studio.ui.hub.pay.BuyProgress
import studio.ui.hub.pay.OfferSheet
import studio.ui.hub.pay.OwnedPass
import studio.ui.hub.pay.PurchasesAction
import studio.ui.hub.pay.PurchasesSection

object PurchasesSectionTest {
    @JvmStatic fun main(args: Array<String>) {
        val x = ProductId("x")
        val y = ProductId("y")
        val first = OwnedPass("Title A", "Season pass")
        val second = OwnedPass("Title B", "Season pass")
        val names = linkedMapOf(x to first, y to second)
        val access = mapOf(TitleId("a") to mapOf(2 to setOf(x)), TitleId("b") to mapOf(3 to setOf(y)))
        val file = Files.createTempFile("section-", ".bin")
        try {
            val grants = mapOf(x to EntitlementSource.Grant("fixture"))
            fun proof(id: ProductId) = EntitlementSource.Purchase(id.value, "sample")
            val disk = EntitlementStore(file, access, Build.Beta, grants) { id, p -> p == proof(id) }
            val empty = disk.read()
            val section = PurchasesSection(names, empty)
            names.clear()
            check(empty.owned() == setOf(x) && section.rows.isEmpty() && section.status == null)
            check(section.help.size == 3)
            check(section.actions.toList() == listOf(PurchasesAction.Restore, PurchasesAction.OrderHistoryAndRefunds))
            fun restore() = checkNotNull(section.pressRestore())
            val request = restore()
            check(section.pressRestore() == null)
            check(!disk.record(y, proof(x)))
            section.restored(request, disk.read())
            check(section.rows.isEmpty() && section.status == "No passes found on this store account.")
            check(disk.record(y, proof(y)))
            val single = disk.read()
            replacedControls(y, second, empty, single, disk.read())
            replaceDuringHistory(y, second, single, disk.read(), disk.read())
            replaceVisitDuringLaunch(y, second, single, empty)
            cancelReplacement(y, second, single, empty)
            val retry = restore()
            section.restored(request, single)
            check(section.rows.isEmpty())
            section.restored(retry, single)
            check(section.rows == listOf(second) && section.status == "Found one pass on this store account.")
            section.ownership(disk.read())
            check(section.status == "Found one pass on this store account.") { "Refresh erased restore count" }
            check(disk.record(x, proof(x)))
            val both = disk.read()
            renameDuringRestore(x, first, y, second, single, both)
            cancelDuringRelabel(y, second, single, empty)
            section.restored(restore(), both)
            check(section.rows == listOf(first, second) && section.status == "Found 2 passes on this store account.")
            section.restored(restore(), null)
            check(section.rows == listOf(first, second) &&
                section.status == "Could not reach the store. Try again later.")
            val stale = restore()
            disk.remove(y, Removal.Refunded)
            catalogueRefresh(mapOf(x to first, y to second), empty, single, both, disk.read())
            section.ownership(disk.read())
            section.restored(stale, both)
            check(section.rows == listOf(first) && section.status == null)
            val other = PurchasesSection(mapOf(x to first), empty)
            val fresh = checkNotNull(other.pressRestore())
            other.restored(restore(), both)
            check(other.rows.isEmpty() && other.status == null)
            other.restored(fresh, both)
            check(other.rows == listOf(first) && other.status == "Found 2 passes. Some names are unavailable.")
            val blank = mapOf(x to first.copy(titleName = " "), y to second.copy(productName = ""))
            val unnamed = PurchasesSection(blank, both)
            check(unnamed.rows.isEmpty() && unnamed.status == "Some pass names are unavailable.")
            unnamed.restored(checkNotNull(unnamed.pressRestore()), single)
            check(unnamed.rows.isEmpty() && unnamed.status == "Found one pass. Name unavailable.")
            unnamed.ownership(both)
            check(unnamed.rows.isEmpty() && unnamed.status == "Some pass names are unavailable.")
            unnamed.restored(checkNotNull(unnamed.pressRestore()), both)
            check(unnamed.rows.isEmpty() && unnamed.status == "Found 2 passes. Names unavailable.")
            unnamed.restored(checkNotNull(unnamed.pressRestore()), empty)
            check(unnamed.rows.isEmpty() && unnamed.status == "No passes found on this store account.")
            section.ownership(single)
            section.restored(restore(), empty)
            check(section.rows.isEmpty() && section.status == "No passes found on this store account.")
            restoreQuery(y, second, empty, single)
            val beforeFailure = section.controls
            section.restored(restore(), null)
            check(beforeFailure.pressRestore() == null) { "A queued tap retried a failed manual restore" }
            restoreLinks(y, second, empty, single)
            for (supersede in listOf(false, true)) retirement(y, second, empty, single, supersede)
            idleReplacement(y, second, single)
            historyAndRefunds(y, second, single)
            replaceDuringRestore(y, second, empty, single)
            val shots = PurchasesSectionShots()
            check(shots.nothingOwned.rows.isEmpty() && shots.nothingOwned.status == null)
            check(shots.onePassOwned.rows == listOf(OwnedPass("Sample title", "Season pass")))
            check(shots.onePassOwned.status == null)
            println("PurchasesSectionTest passed restore, names, history re-entry, retirement, replacement, 2 shot inputs")
        } finally {
            Files.deleteIfExists(file)
        }
    }

    private fun renameDuringRestore(
        x: ProductId, first: OwnedPass, y: ProductId, second: OwnedPass,
        single: Entitlements, both: Entitlements,
    ) = runBlocking {
        val session = RestorePurchases.Sessions().replace()
        val renamed = second.copy(productName = "New name")
        for (available in listOf(true, false)) {
            val section = PurchasesSection(mapOf(y to second), single, session::current)
            val superseded = CompletableDeferred<StoreResult<Entitlements>>()
            val reply = CompletableDeferred<StoreResult<Entitlements>>()
            var calls = 0
            val service = RestorePurchases.start(session::current, {
                when (++calls) {
                    1 -> StoreResult.Value(single)
                    2 -> superseded.await()
                    3 -> reply.await()
                    else -> error("A queued tap repeated the query after its result")
                }
            }) {}
            val published = mutableListOf<Entitlements>()
            val original = section.controls
            val old = launch(start = CoroutineStart.UNDISPATCHED) {
                original.restore(service) { error("Replaced catalogue published ownership") }
            }
            check(calls == 2 && !old.isCompleted)
            section.replaceCatalogue(emptyMap(), single)
            check(section.rows.isEmpty() && section.status == "Some pass names are unavailable.")
            val replacement = section.controls
            val pending = launch(start = CoroutineStart.UNDISPATCHED) {
                replacement.restore(service) { published.add(it) }
            }
            check(calls == 3 && !pending.isCompleted)
            section.updateNames(mapOf(y to second))
            check(section.rows == listOf(second) && section.status == null)
            val names = linkedMapOf(x to first, y to renamed)
            section.updateNames(names)
            names.clear()
            check(section.rows == listOf(renamed) && section.status == null)
            val queued = section.controls
            check(original !== queued && replacement !== queued && queued.pressRestore() == null)
            if (available) {
                superseded.complete(StoreResult.Failure(StoreFailure.Unavailable))
                old.join()
                check(section.controls === queued && section.status == null && queued.pressRestore() == null)
            }
            reply.complete(if (available) StoreResult.Value(both) else StoreResult.Failure(StoreFailure.Unavailable))
            pending.join()
            if (!available) {
                superseded.complete(StoreResult.Value(both))
                old.join()
            }
            ignoredActions(service, original, replacement, queued)
            check(calls == 3)
            if (available) {
                check(published == listOf(both) && section.rows == listOf(first, renamed) &&
                    section.status == "Found 2 passes on this store account.") { "Rename lost a verified restore" }
            } else {
                check(published.isEmpty() && section.rows == listOf(renamed) &&
                    section.status == "Could not reach the store. Try again later.") { "Rename lost an offline reply" }
            }
            val retry = checkNotNull(section.controls.pressRestore())
            section.updateNames(emptyMap())
            check(section.controls.pressRestore() == null && section.status == null)
            section.restored(retry, single)
            check(section.status == "Found one pass. Name unavailable.")
        }
    }

    private suspend fun ignoredActions(service: RestorePurchases, vararg handles: PurchasesSection.Controls) {
        for (stale in handles) {
            stale.restore(service) { error("Stale action published ownership") }
            stale.openOrderHistoryAndRefunds { error("Stale action launched store history") }
            check(stale.pressRestore() == null) { "Stale action acquired a restore request" }
        }
    }

    private fun cancelDuringRelabel(id: ProductId, pass: OwnedPass, owned: Entitlements, empty: Entitlements) =
        runBlocking {
            val section = PurchasesSection(mapOf(id to pass), owned)
            val renamed = pass.copy(productName = "Renamed pass")
            var calls = 0
            var reply = CompletableDeferred<StoreResult<Entitlements>>()
            val service = RestorePurchases.start({ if (++calls == 1) StoreResult.Value(owned) else reply.await() }) {}
            val original = section.controls
            val pending = launch(start = CoroutineStart.UNDISPATCHED) {
                original.restore(service) { error("Cancelled restore published ownership") }
            }
            check(calls == 2 && !pending.isCompleted)
            section.updateNames(mapOf(id to renamed))
            val queued = section.controls
            pending.cancelAndJoin()
            reply.complete(StoreResult.Value(empty))
            ignoredActions(service, original, queued)
            check(calls == 2 && section.rows == listOf(renamed) && section.status == null)
            val retry = section.controls
            retry.openOrderHistoryAndRefunds { false }
            check(section.historyError != null)
            reply = CompletableDeferred()
            val published = mutableListOf<PurchasesSection.Controls>()
            val next = launch(start = CoroutineStart.UNDISPATCHED) {
                retry.restore(service) {
                    check(it === empty && section.status == "No passes found on this store account.")
                    published.add(section.controls)
                    section.retire()
                }
            }
            check(calls == 3 && !next.isCompleted)
            section.updateNames(mapOf(id to pass))
            val redrawn = section.controls
            ignoredActions(service, original, queued, retry)
            reply.complete(StoreResult.Value(empty))
            next.join()
            ignoredActions(service, queued, retry, redrawn, published.single())
            check(calls == 3 && section.actions.isEmpty() && section.rows.isEmpty())
            check(section.status == null && section.historyError == null)
        }

    private fun catalogueRefresh(
        names: Map<ProductId, OwnedPass>,
        empty: Entitlements,
        single: Entitlements,
        both: Entitlements,
        swapped: Entitlements,
    ) {
        val section = PurchasesSection(emptyMap(), empty)
        val partial = names.filterKeys { it in single.purchased() }
        val visible = partial.values.toList()
        section.restored(checkNotNull(section.pressRestore()), both)
        check(section.status == "Found 2 passes. Names unavailable.")
        section.replaceCatalogue(partial, both)
        check(section.rows == visible && section.status == "Found 2 passes. Some names are unavailable.") {
            "A catalogue refresh lost the verified restore count"
        }
        section.replaceCatalogue(names, both)
        check(section.rows == names.values.toList() && section.status == "Found 2 passes on this store account.")
        section.replaceCatalogue(emptyMap(), both)
        check(section.rows.isEmpty() && section.status == "Found 2 passes. Names unavailable.")
        section.replaceCatalogue(emptyMap(), single)
        check(section.status == "Some pass names are unavailable.")
        section.restored(checkNotNull(section.pressRestore()), swapped)
        check(section.status == "Found one pass. Name unavailable.")
        section.replaceCatalogue(emptyMap(), single)
        check(section.status == "Some pass names are unavailable.") { "A different pass retained the old report" }
        section.restored(checkNotNull(section.pressRestore()), null)
        section.replaceCatalogue(names, single)
        check(section.rows == visible && section.status == "Could not reach the store. Try again later.")
        section.replaceCatalogue(names, empty)
        check(section.rows.isEmpty() && section.status == null)
        section.restored(checkNotNull(section.pressRestore()), empty)
        section.replaceCatalogue(emptyMap(), empty)
        check(section.status == "No passes found on this store account.")
    }

    private fun replacedControls(
        id: ProductId,
        pass: OwnedPass,
        empty: Entitlements,
        owned: Entitlements,
        refreshed: Entitlements,
    ) = runBlocking {
        val section = PurchasesSection(mapOf(id to pass), owned)
        section.restored(checkNotNull(section.pressRestore()), owned)
        val origin = section.controls
        section.ownership(refreshed)
        check(origin.pressRestore() == null && section.status == "Found one pass on this store account.")
        val beforeRefund = section.controls
        section.openOrderHistoryAndRefunds {
            section.ownership(empty)
            false
        }
        check(section.historyError == null && section.rows.isEmpty())
        val beforeRename = section.controls
        val renamed = pass.copy(productName = "Updated pass")
        val names = mutableMapOf(id to renamed)
        section.replaceCatalogue(names, owned)
        names.clear()
        var calls = 0
        val service = RestorePurchases.start({
            calls++
            StoreResult.Value(empty)
        }) {}
        for (stale in listOf(origin, beforeRefund, beforeRename)) {
            check(stale.pressRestore() == null)
            stale.restore(service) { error("A queued restore published ownership") }
            stale.openOrderHistoryAndRefunds { error("A queued launch opened the store") }
        }
        check(calls == 1 && section.rows == listOf(renamed) && section.status == null)
        val current = section.controls
        current.openOrderHistoryAndRefunds { false }
        check(section.historyError != null)
        current.restore(service)
        check(calls == 2 && section.rows.isEmpty() && section.status == "No passes found on this store account.")
        check(current.pressRestore() == null)
    }

    private fun replaceDuringHistory(
        id: ProductId, pass: OwnedPass, first: Entitlements, second: Entitlements, third: Entitlements,
    ) = runBlocking {
        val sessions = RestorePurchases.Sessions()
        val names = mapOf(id to pass)
        val original = PurchasesSection(names, first, sessions.replace()::current)
        val old = original.controls
        val session = sessions.replace()
        val middle = PurchasesSection(names, second, session::current)
        val reply = CompletableDeferred<Entitlements>()
        var reads = 0
        val service = RestorePurchases.start(session::current, {
            when (++reads) {
                1 -> StoreResult.Value(second)
                2 -> StoreResult.Failure(StoreFailure.Unavailable)
                3 -> StoreResult.Value(reply.await())
                else -> error("Unexpected middle query")
            }
        }) { check(it == StoreResult.Value(second)) }
        val start = middle.controls
        start.restore(service) { error("Failed restore published") }
        val retry = middle.controls
        check(start !== retry && middle.status == "Could not reach the store. Try again later.")
        val pending = launch(start = CoroutineStart.UNDISPATCHED) {
            retry.restore(service) { error("Retired retry published") }
        }
        check(reads == 3 && !pending.isCompleted && middle.rows == listOf(pass))
        lateinit var fresh: PurchasesSection
        var launches = 0
        retry.openOrderHistoryAndRefunds {
            launches++
            retry.openOrderHistoryAndRefunds { error("Reentrant history tap opened the store twice") }
            middle.retire()
            fresh = PurchasesSection(names, third, sessions.replace()::current)
            fresh.controls.openOrderHistoryAndRefunds {
                launches++
                true
            }
            false
        }
        reply.complete(second)
        pending.join()
        ignoredActions(service, old, start, retry)
        check(original.rows.isEmpty() && middle.rows.isEmpty() && middle.historyError == null)
        check(reads == 3 && launches == 2 && fresh.rows == listOf(pass) && fresh.historyError == null)
        fresh.controls.openOrderHistoryAndRefunds { false }
        check(fresh.historyError != null && fresh.status == null)
    }

    private fun replaceVisitDuringLaunch(id: ProductId, pass: OwnedPass, owned: Entitlements, empty: Entitlements) =
        runBlocking {
            for (throws in listOf(false, true)) for (success in listOf(false, true)) {
                val session = RestorePurchases.Sessions().replace()
                val old = PurchasesSection(mapOf(id to pass), owned, session::current)
                val queued = old.controls
                val late = CompletableDeferred<StoreResult<Entitlements>>()
                val next = CompletableDeferred<StoreResult<Entitlements>>()
                var calls = 0
                val service = RestorePurchases.start(session::current, {
                    when (++calls) {
                        1 -> StoreResult.Value(owned)
                        2 -> late.await()
                        3 -> next.await()
                        else -> error("Unexpected restore")
                    }
                }) {}
                val pending = launch(start = CoroutineStart.UNDISPATCHED) {
                    queued.restore(service) { error("Retired visit published") }
                }
                check(!pending.isCompleted && calls == 2)
                val failure = IllegalStateException("Synthetic launch failure")
                lateinit var fresh: PurchasesSection
                val thrown = runCatching {
                    queued.openOrderHistoryAndRefunds {
                        old.retire()
                        fresh = PurchasesSection(mapOf(id to pass.copy()), owned, session::current)
                        fresh.controls.openOrderHistoryAndRefunds { false }
                        check(fresh.historyError != null && fresh.rows == listOf(pass))
                        if (throws) throw failure
                        true
                    }
                }.exceptionOrNull()
                check(thrown === if (throws) failure else null)
                check(session.current() && old.rows.isEmpty() && old.historyError == null && old.actions.isEmpty())
                var ignored = false
                launch {
                    cancel()
                    queued.restore(service)
                    ignored = true
                }.join()
                check(ignored) { "Retired control entered restore in a cancelled caller" }
                ignoredActions(service, queued)
                val current = fresh.controls
                val published = mutableListOf<Entitlements>()
                val retry = launch(start = CoroutineStart.UNDISPATCHED) {
                    current.restore(service) { published += it }
                }
                val found = StoreResult.Value(empty)
                val offline = StoreResult.Failure(StoreFailure.Unavailable)
                late.complete(if (success) offline else found)
                pending.join()
                ignoredActions(service, queued)
                check(calls == 3 && !retry.isCompleted && published.isEmpty())
                check(current === fresh.controls && current.pressRestore() == null && fresh.status == null)
                check(fresh.historyError != null && fresh.rows == listOf(pass))
                next.complete(if (success) found else offline)
                retry.join()
                ignoredActions(service, queued, current)
                fresh.controls.openOrderHistoryAndRefunds { true }
                check(calls == 3 && fresh.historyError == null && old.status == null && old.rows.isEmpty())
                if (success) {
                    check(published.single() === empty && fresh.rows.isEmpty())
                    check(fresh.status == "No passes found on this store account.")
                } else {
                    check(published.isEmpty() && fresh.rows == listOf(pass))
                    check(fresh.status == "Could not reach the store. Try again later.")
                }
            }
            println("Same-session replacement passed 4 launcher and restore cases")
        }

    private fun cancelReplacement(id: ProductId, pass: OwnedPass, owned: Entitlements, empty: Entitlements) =
        runBlocking {
            val completed = mutableListOf<String>()
            val names = mapOf(id to pass)
            for (explicit in listOf(true, false)) {
                val sessions = RestorePurchases.Sessions()
                val first = sessions.replace()
                val old = PurchasesSection(names, owned, first::current)
                val queued = old.controls
                var oldReads = 0
                val prior = RestorePurchases.start(first::current, {
                    check(++oldReads == 1) { "Retired visit queried the store" }
                    StoreResult.Value(owned)
                }) {}
                if (explicit) old.retire()
                val current = if (explicit) first else sessions.replace()
                val fresh = PurchasesSection(names, owned, current::current)
                var reads = 0
                val service = RestorePurchases.start(current::current, {
                    when (++reads) {
                        1 -> StoreResult.Value(owned)
                        2 -> awaitCancellation()
                        else -> StoreResult.Value(empty)
                    }
                }) {}
                val pending = fresh.controls
                val child = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        pending.restore(service) { error("Cancelled restore published") }
                    } finally {
                        queued.restore(prior)
                        old.controls.restore(prior)
                        completed += if (explicit) "retired" else "replaced"
                        fresh.controls.restore(service)
                        error("A live control swallowed cancellation")
                    }
                }
                check(reads == 2 && !child.isCompleted)
                child.cancelAndJoin()
                check(reads == 2 && fresh.controls !== pending && fresh.rows == listOf(pass))
                check(old.actions.isEmpty() && old.rows.isEmpty())
                fresh.controls.restore(service)
                check(reads == 3 && fresh.rows.isEmpty() && fresh.status == "No passes found on this store account.")
            }
            check(completed == listOf("retired", "replaced")) { "Stale taps interrupted cleanup. Completed $completed" }
        }

    private fun replaceDuringRestore(id: ProductId, pass: OwnedPass, empty: Entitlements, owned: Entitlements) =
        runBlocking {
            val names = mapOf(id to pass)
            val section = PurchasesSection(names, owned)
            val reply = CompletableDeferred<StoreResult<Entitlements>>()
            var calls = 0
            val service = RestorePurchases.start({
                if (++calls == 1) StoreResult.Value(owned) else reply.await()
            }) {}
            val pending = launch(start = CoroutineStart.UNDISPATCHED) {
                section.controls.restore(service) { error("Superseded result published ownership") }
            }
            check(calls == 2 && !pending.isCompleted)
            section.replaceCatalogue(emptyMap(), owned)
            check(section.rows.isEmpty() && section.status == "Some pass names are unavailable.")
            val stale = checkNotNull(section.controls.pressRestore())
            section.replaceCatalogue(names, owned)
            val fresh = checkNotNull(section.controls.pressRestore())
            section.restored(stale, empty)
            reply.complete(StoreResult.Value(empty))
            pending.join()
            check(section.rows == listOf(pass) && section.status == null && section.pressRestore() == null)
            section.restored(fresh, owned)
            check(section.status == "Found one pass on this store account.")
            section.retire()
            section.replaceCatalogue(names, owned)
            check(section.rows.isEmpty() && section.actions.isEmpty() && section.controls.pressRestore() == null)
        }

    private fun idleReplacement(id: ProductId, pass: OwnedPass, owned: Entitlements) {
        val sessions = RestorePurchases.Sessions()
        val firstReads = listOf<PurchasesSection.() -> Boolean>(
            { rows.isNotEmpty() }, { status != null }, { historyError != null }, { actions.isNotEmpty() },
        )
        for (visible in firstReads) {
            val session = sessions.replace()
            val section = PurchasesSection(mapOf(id to pass), owned, session::current)
            section.restored(checkNotNull(section.pressRestore()), owned)
            section.openOrderHistoryAndRefunds { false }
            check(visible(section))
            sessions.replace()
            // No event or reply retires the old visit before the screen reads its first field.
            check(!visible(section)) { "A replaced session remained visible in settings" }
            check(section.pressRestore() == null)
        }
    }

    private fun restoreLinks(id: ProductId, pass: OwnedPass, empty: Entitlements, owned: Entitlements) = runBlocking {
        val sessions = RestorePurchases.Sessions()
        val session = sessions.replace()
        val names = mapOf(id to pass)
        val settings = PurchasesSection(names, owned, session::current)
        val progress = BuyProgress(id, "waiting") { it.name }
        var calls = 0
        var reply = CompletableDeferred<StoreResult<Entitlements>>()
        reply.complete(StoreResult.Failure(StoreFailure.Unavailable))
        val purchases = RestorePurchases.start(session::current, {
            calls++
            reply.await()
        }) { check(it == StoreResult.Failure(StoreFailure.Unavailable)) }
        val sheet = OfferSheet(
            OfferSheet.Words("now", "later", "dates", "once", "single", "restore", "buy"),
            mapOf(2 to setOf(id)), setOf(2), emptyMap(),
        )
        fun open(): PurchasesSection {
            val offer = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, id))
            sheet.details(offer, StoreResult.Failure(StoreFailure.Unavailable))
            check(!checkNotNull(sheet.visible).buyEnabled)
            return PurchasesSection(names, empty, session::current)
        }
        val offer = open()
        for (surface in listOf(settings, offer)) {
            surface.restore(purchases) { error("Offline results cannot change delivery") }
            surface.ownership(if (surface === settings) owned else empty)
            check(surface.status == "Could not reach the store. Try again later.")
        }
        check(calls == 3 && settings.rows == listOf(pass) && offer.rows.isEmpty())
        reply = CompletableDeferred()
        val dismissed = launch(start = CoroutineStart.UNDISPATCHED) {
            offer.restore(purchases) { error("Dismissed opening published ownership") }
        }
        offer.retire()
        sheet.dismiss()
        val reopened = open()
        reply.complete(StoreResult.Value(owned))
        dismissed.join()
        check(offer.status == null && reopened.status == null && progress.row.action == BuyProgress.Action.Offer)
        reopened.restore(purchases, progress::ownership)
        check(reopened.status == "Found one pass on this store account.")
        check(progress.row.action == BuyProgress.Action.Delivery)
        sheet.dismiss()
        reopened.retire()
        reply = CompletableDeferred()
        val old = launch(start = CoroutineStart.UNDISPATCHED) {
            settings.restore(purchases) { error("Replaced session published ownership") }
        }
        val replacement = sessions.replace()
        val fresh = PurchasesSection(names, empty, replacement::current)
        reply.complete(StoreResult.Value(owned))
        old.join()
        settings.restore(purchases)
        check(calls == 6 && settings.actions.isEmpty() && settings.rows.isEmpty() && settings.status == null)
        check(fresh.rows.isEmpty() && fresh.status == null && fresh.actions.size == 2)
    }

    private fun historyAndRefunds(id: ProductId, pass: OwnedPass, owned: Entitlements) {
        val section = PurchasesSection(mapOf(id to pass), owned)
        val request = checkNotNull(section.pressRestore())
        var launches = 0
        section.openOrderHistoryAndRefunds {
            launches++
            false
        }
        check(launches == 1 && section.historyError == "Could not open order history and refunds. Try again later.")
        check(section.rows == listOf(pass) && section.status == null)
        section.restored(request, owned)
        check(section.status == "Found one pass on this store account." && section.historyError != null)
        section.openOrderHistoryAndRefunds {
            launches++
            true
        }
        check(launches == 2 && section.historyError == null)
        check(section.status == "Found one pass on this store account.")
        val failure = IllegalStateException("Synthetic launcher failure")
        val thrown = runCatching {
            section.controls.openOrderHistoryAndRefunds { throw failure }
        }.exceptionOrNull()
        check(thrown === failure)
        section.controls.openOrderHistoryAndRefunds {
            launches++
            section.updateNames(mapOf(id to pass))
            section.controls.openOrderHistoryAndRefunds { error("Redraw reset a running launch") }
            false
        }
        check(launches == 3 && section.historyError == null)
        section.openOrderHistoryAndRefunds { false }
        check(section.historyError != null && section.status == "Found one pass on this store account.")
        section.openOrderHistoryAndRefunds {
            section.retire()
            false
        }
        check(section.historyError == null && section.status == null && section.rows.isEmpty())
        section.openOrderHistoryAndRefunds { error("A retired settings visit cannot launch the store") }
    }

    private fun retirement(
        id: ProductId,
        pass: OwnedPass,
        empty: Entitlements,
        owned: Entitlements,
        supersede: Boolean,
    ) = runBlocking {
        val names = mapOf(id to pass)
        val direct = PurchasesSection(names, owned)
        val token = checkNotNull(direct.pressRestore())
        direct.retire()
        direct.restored(token, owned)
        direct.ownership(owned)
        check(direct.rows.isEmpty() && direct.status == null && direct.actions.isEmpty())
        check(direct.pressRestore() == null)
        for (late in listOf(StoreResult.Value(owned), StoreResult.Failure(StoreFailure.Unavailable))) {
            val old = PurchasesSection(names, owned)
            val reply = CompletableDeferred<StoreResult<Entitlements>>()
            var calls = 0
            val purchases = RestorePurchases.start({
                calls++
                if (calls == 1) StoreResult.Value(owned) else reply.await()
            }) {}
            val pending = launch(start = CoroutineStart.UNDISPATCHED) { old.restore(purchases) }
            check(calls == 2 && !pending.isCompleted)
            val superseded = if (supersede) {
                old.ownership(empty)
                checkNotNull(old.pressRestore())
            } else null
            old.retire()
            old.retire()
            check(old.rows.isEmpty() && old.status == null && old.actions.isEmpty())
            val next = PurchasesSection(names, empty)
            val active = checkNotNull(next.pressRestore())
            next.restored(token, owned)
            old.ownership(owned)
            if (superseded != null) {
                old.restored(superseded, owned)
                next.restored(superseded, owned)
            }
            reply.complete(late)
            pending.join()
            old.restore(purchases)
            check(calls == 2 && old.rows.isEmpty() && old.status == null)
            check(next.rows.isEmpty() && next.status == null)
            next.restored(active, owned)
            next.ownership(owned)
            check(next.rows == listOf(pass) && next.status == "Found one pass on this store account.")
        }
    }

    private fun restoreQuery(
        id: ProductId,
        pass: OwnedPass,
        empty: Entitlements,
        owned: Entitlements,
    ) = runBlocking {
        val section = PurchasesSection(mapOf(id to pass), owned)
        val progress = BuyProgress(id, "pending") { it.name }
        var calls = 0
        var reply = CompletableDeferred<StoreResult<Entitlements>>()
        reply.complete(StoreResult.Value(empty))
        val purchases = RestorePurchases.start({
            calls++
            reply.await()
        }) { first ->
            check(first == StoreResult.Value(empty))
            section.ownership(empty)
        }
        check(calls == 1 && section.status == null)
        fun request() = launch(start = CoroutineStart.UNDISPATCHED) {
            section.restore(purchases, progress::ownership)
        }
        reply = CompletableDeferred()
        val loading = request()
        request().join()
        check(calls == 2 && section.rows.isEmpty())
        reply.complete(StoreResult.Value(owned))
        loading.join()
        check(progress.row.action == BuyProgress.Action.Delivery)
        check(section.rows == listOf(pass) && section.status == "Found one pass on this store account.")
        launch {
            cancel()
            section.restore(purchases)
        }.join()
        check(calls == 2 && section.status == "Found one pass on this store account.")
        for (reason in StoreFailure.entries) {
            reply = CompletableDeferred()
            reply.complete(StoreResult.Failure(reason))
            val before = section.controls
            section.restore(purchases)
            val line = if (reason == StoreFailure.Unavailable) "Could not reach the store. Try again later."
                else "Could not restore purchases. Try again later."
            check(section.rows == listOf(pass) && section.status == line)
            check(before.pressRestore() == null)
        }
        reply = CompletableDeferred()
        val beforeCancel = section.controls
        request().cancelAndJoin()
        check(section.rows == listOf(pass) && section.status == null)
        check(beforeCancel.pressRestore() == null)
        val stale = request()
        section.ownership(empty)
        progress.ownership(empty)
        val current = checkNotNull(section.pressRestore())
        reply.complete(StoreResult.Value(owned))
        stale.join()
        check(progress.row.action == BuyProgress.Action.Offer)
        check(section.pressRestore() == null && section.rows.isEmpty() && section.status == null)
        section.restored(current, empty)
        section.ownership(empty)
        check(section.status == "No passes found on this store account.")
        check(calls == 4 + StoreFailure.entries.size)
    }
}
