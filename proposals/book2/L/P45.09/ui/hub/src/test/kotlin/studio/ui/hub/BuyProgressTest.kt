package studio.ui.hub

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.ui.hub.pay.BuyProgress
import studio.ui.hub.pay.BuyProgress.Action
import studio.ui.hub.pay.BuyProgress.Row
import studio.ui.hub.pay.OfferSheet

object BuyProgressTest {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        val pass = ProductId("alpha")
        val title = TitleId("demo")
        val products = mapOf(2 to setOf(pass))
        val words = OfferSheet.Words("now", "later", "dates", "once", "single", "restore", "buy")
        val sheet = OfferSheet(words, products, setOf(2), emptyMap())
        val paid = BuyState.Purchased(pass, "receipt", "sample", "token")
        val proof = EntitlementSource.Purchase(paid.receipt, paid.signature)
        val file = Files.createTempFile("progress-", ".bin")
        val disk = EntitlementStore(file, mapOf(title to products)) { id, p -> id == pass && p == proof }
        val waiting = Row(Action.None, "waiting")

        suspend fun delayedBuy() {
            val progress = BuyProgress(pass, "waiting") { it.name }
            val store = FakeStore(listOf(ProductDetails(pass, "A", "STORE")))
            suspend fun show(): OfferSheet.Offer {
                val loading = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
                sheet.details(loading, store.details(listOf(pass)))
                val shown = checkNotNull(sheet.visible)
                check(shown.buyEnabled && progress.pressBuy(sheet, loading) == null)
                return shown
            }
            fun reject(vararg stale: OfferSheet.Offer) {
                val row = progress.row
                val shown = sheet.visible
                for (offer in stale) {
                    check(progress.pressBuy(sheet, offer) == null)
                    check(progress.row === row && sheet.visible === shown)
                }
            }
            val original = show()
            sheet.details(original, StoreResult.Failure(StoreFailure.Unavailable))
            val withdrawn = checkNotNull(sheet.visible)
            reject(original, withdrawn)
            sheet.dismiss()
            reject(original)
            val replacement = show()
            check(replacement !== original && replacement.price == original.price)
            reject(original, withdrawn)
            check(progress.pressBuy(sheet, replacement) === replacement)
            store.outcomes += BuyState.Failed(StoreFailure.Unavailable)
            store.buy(pass).collect { progress.update(replacement, it) }
            check(progress.row == Row(Action.Retry, StoreFailure.Unavailable.name))
            val retry = show()
            reject(original, replacement)
            check(progress.pressBuy(sheet, retry) === retry)
            reject(retry)
            store.outcomes += BuyState.Pending
            store.buy(pass).collect { progress.update(retry, it) }
            val payment = checkNotNull(store.pendingAttempt(pass))
            val unrelated = show()
            reject(retry, unrelated)
            sheet.details(unrelated, StoreResult.Failure(StoreFailure.Unavailable))
            progress.update(replacement, BuyState.Cancelled)
            check(progress.row == waiting && store.settle(payment, paid))
            check(disk.record(pass, proof))
            progress.ownership(disk.read())
            check(progress.row == Row(Action.Delivery))
            disk.remove(pass, Removal.Revoked)
            sheet.dismiss()
        }

        suspend fun restoredPending() {
            val other = ProductId("other")
            fun open(id: ProductId) = BuyProgress(pass, "waiting", restoredPending = id) { it.name }
            check(open(other).row == Row(Action.Offer))
            val store = FakeStore(listOf(ProductDetails(pass, "A", "STORE")))
            suspend fun offer(): OfferSheet.Offer {
                val request = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
                sheet.details(request, store.details(listOf(pass)))
                return checkNotNull(sheet.visible).also { check(it.buyEnabled) }
            }
            val original = BuyProgress(pass, "waiting") { it.name }
            val attempt = checkNotNull(original.pressBuy(sheet, offer()))
            store.outcomes.add(BuyState.Pending)
            store.buy(pass).collect { original.update(attempt, it) }
            val payment = checkNotNull(store.pendingAttempt(pass))
            val reopened = open(pass)
            val marker = reopened.row
            check(marker == waiting)
            check(reopened.pressBuy(sheet, offer()) == null)
            sheet.dismiss()
            reopened.update(attempt, BuyState.Cancelled)
            reopened.cancelPending(other, marker)
            reopened.cancelPending(pass, open(pass).row)
            reopened.cancelPending(pass, marker.copy())
            check(reopened.row === marker)
            repeat(2) {
                check(store.owned() == StoreResult.Value(emptyList<BuyState.Purchased>()))
                reopened.ownership(disk.read())
                check(reopened.row === marker)
            }
            val beta = EntitlementStore(file, mapOf(title to products), Build.Beta,
                mapOf(pass to EntitlementSource.Grant("fixture"))) { _, _ -> false }
            reopened.ownership(beta.read())
            check(!disk.record(pass, proof.copy(signature = "invalid")))
            reopened.ownership(disk.read())
            check(reopened.row === marker)
            check(store.settle(payment, paid))
            check(store.owned() == StoreResult.Value(listOf(paid)))
            check(disk.record(pass, proof))
            reopened.ownership(disk.read())
            reopened.cancelPending(pass, marker)
            check(reopened.row == Row(Action.Delivery))
            disk.remove(pass, Removal.Revoked)
            reopened.ownership(disk.read())
            check(reopened.row == Row(Action.Offer))
        }

        suspend fun explicitCancellation() {
            val progress = BuyProgress(pass, "waiting", restoredPending = pass) { it.name }
            val marker = progress.row
            progress.cancelPending(pass, marker)
            check(progress.row == Row(Action.Offer))
            val request = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
            sheet.details(request, StoreResult.Value(listOf(ProductDetails(pass, "A", "STORE"))))
            val attempt = checkNotNull(progress.pressBuy(sheet, checkNotNull(sheet.visible)))
            progress.update(attempt, BuyState.Pending)
            progress.cancelPending(pass, marker)
            progress.cancelPending(pass, progress.row)
            check(progress.row == waiting)
            progress.update(attempt, BuyState.Cancelled)
            progress.update(attempt, BuyState.Pending)
            check(progress.row == Row(Action.Offer))
        }

        suspend fun exercise(outcome: BuyState, expected: Row) {
            val store = FakeStore(listOf(ProductDetails(pass, "A", "STORE")))
            val progress = BuyProgress(pass, "waiting") { "reason-${it.name}" }
            val request = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
            check(progress.pressBuy(sheet, request) == null)
            sheet.details(request, store.details(listOf(pass)))
            val attempt = checkNotNull(progress.pressBuy(sheet, checkNotNull(sheet.visible)))
            check(sheet.visible == null && progress.pressBuy(sheet, attempt) == null)
            if (outcome is BuyState.Purchased && outcome.product != pass) {
                // The scripted store rejects this malformed callback before dispatch.
                progress.update(attempt, outcome)
            } else {
                store.outcomes.add(outcome)
                store.buy(attempt.product).collect {
                    progress.update(attempt, it)
                    if (it == BuyState.Launching) check(progress.row == Row(Action.None))
                }
            }
            check(progress.row == expected)
            progress.update(attempt, BuyState.Failed(StoreFailure.Error))
            check(progress.row == expected)
            if (outcome == BuyState.Pending || outcome == paid) {
                progress.ownership(disk.read())
                check(progress.row == waiting)
                if (outcome == BuyState.Pending) {
                    check(store.owned() == StoreResult.Value(emptyList<BuyState.Purchased>()))
                    store.settle(paid)
                }
                check(store.owned() == StoreResult.Value(listOf(paid)))
                check(disk.record(pass, proof))
                progress.ownership(disk.read())
                check(progress.row == Row(Action.Delivery))
                progress.update(attempt, BuyState.Pending)
                check(progress.row == Row(Action.Delivery))
                disk.remove(pass, Removal.Revoked)
                progress.ownership(disk.read())
                check(progress.row == Row(Action.Offer))
            } else {
                val retry = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
                sheet.details(retry, store.details(listOf(pass)))
                val fresh = checkNotNull(progress.pressBuy(sheet, checkNotNull(sheet.visible)))
                progress.update(attempt, paid)
                check(progress.row == Row(Action.None))
                progress.update(fresh, BuyState.Cancelled)
                check(progress.row == Row(Action.Offer))
            }
        }
        try {
            delayedBuy()
            restoredPending()
            explicitCancellation()
            exercise(BuyState.Cancelled, Row(Action.Offer))
            exercise(BuyState.Pending, waiting)
            exercise(paid, waiting)
            exercise(paid.copy(product = ProductId("other")), Row(Action.Retry, "reason-Error"))
            for (failure in StoreFailure.entries) {
                exercise(BuyState.Failed(failure), Row(Action.Retry, "reason-${failure.name}"))
            }
            println("OK BuyProgressTest: delayed Buy after withdrawal and identical retry, pending settlement")
            println("OK BuyProgressTest: restored, explicit cancel, cancelled, pending, paid, mismatch, " +
                "${StoreFailure.entries.size} failures")
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
