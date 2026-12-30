package studio.ui.hub

import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.ui.hub.pay.*
import studio.ui.hub.pay.BuyProgress.Action

// Expected traversal of a single visible sheet. Bind to the actual semantics tree at integration.
internal enum class Role { Content, Price, Buy, Restore }
internal data class Node(val label: String, val role: Role = Role.Content, val enabled: Boolean = true)

internal fun OfferSheet.readingOrder(): List<Node> {
    val offer = visible ?: return emptyList()
    return buildList {
        add(Node(words.availableHeading))
        for (episode in offer.available) add(Node("Episode $episode"))
        if (offer.planned.isNotEmpty()) {
            add(Node(words.plannedHeading))
            for ((episode, date) in offer.planned) add(Node("Episode $episode" + (date?.let { " $it" } ?: "")))
            if (null in offer.planned.values) add(Node(words.datesNotPromised))
        }
        add(Node(words.onePayment))
        add(Node(words.notSubscription))
        val price = offer.price
        if (price != null) add(Node(price, Role.Price))
        val buy = if (price == null) words.buyButton else "${words.buyButton} $price"
        add(Node(buy, Role.Buy, offer.buyEnabled))
        add(Node(words.restoreLink, Role.Restore))
    }
}

// Keep one observer per product and title session, across rebinds.
internal class PendingAnnouncements(private val progress: BuyProgress, private val current: () -> Boolean) {
    private var waiting: BuyProgress.Row? = null

    fun observe(delivered: String): String? {
        if (!current()) return null
        val row = progress.row
        val previous = waiting
        // Cancellation and another press can occur between redraws with identical pending text.
        waiting = row.takeIf { it.action == Action.None && it.line != null }
        return when {
            waiting != null && waiting !== previous -> row.line
            previous != null && row.action == Action.Delivery -> delivered
            else -> null
        }
    }
}

internal val pass = ProductId("fixture")
internal val details = ProductDetails(pass, "Sample pass", "\u200f  STORE\u202fFORMAT  ")
internal val coverage = mapOf(2 to setOf(pass), 3 to setOf(pass), 4 to setOf(pass))
internal val words = OfferSheet.Words("Available", "Planned", "Dates unconfirmed", "One payment",
    "Not a subscription", "Restore", "Buy")

internal fun sheetWith(reply: StoreResult<List<ProductDetails>>): OfferSheet {
    val sheet = OfferSheet(words, coverage, setOf(2, 3), mapOf(4 to null))
    val request = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
    sheet.details(request, reply)
    return sheet
}

class PurchaseA11yTest {
    @Test fun withdrawingDetailsRemovesTheSpokenAmountAndInvalidatesTheOldPress() {
        val quoted = StoreResult.Value(listOf(details))
        val unavailable = listOf(
            StoreResult.Failure(StoreFailure.Unavailable),
            StoreResult.Value(emptyList<ProductDetails>()),
            StoreResult.Value(listOf(details.copy(formattedPrice = " \u202f "))),
            StoreResult.Value(listOf(details.copy(id = ProductId("other")))),
            StoreResult.Value(listOf(details, details)),
        )
        for (reply in unavailable) {
            val sheet = sheetWith(quoted)
            val shown = checkNotNull(sheet.visible)
            val progress = BuyProgress(pass, "Pending") { "Failed" }
            val before = sheet.readingOrder()
            check(before.takeLast(3) == listOf(
                Node(details.formattedPrice, Role.Price),
                Node("Buy ${details.formattedPrice}", Role.Buy),
                Node("Restore", Role.Restore),
            ))
            sheet.details(shown, reply)
            val disabled = checkNotNull(sheet.visible)
            val after = before.dropLast(3) + listOf(Node("Buy", Role.Buy, false), Node("Restore", Role.Restore))
            check(sheet.readingOrder() == after) { "Withdrawal left stale price or Buy text" }
            check(disabled !== shown && disabled.price == null)
            for (old in listOf(shown, disabled)) {
                sheet.details(old, quoted)
                check(sheet.visible === disabled && sheet.readingOrder() == after)
                check(progress.pressBuy(sheet, old) == null)
            }
            sheet.dismiss()
            val loading = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
            sheet.details(loading, quoted)
            val fresh = checkNotNull(sheet.visible)
            check(sheet.readingOrder() == before)
            check(progress.pressBuy(sheet, shown) == null) { "An old press consumed a matching new price" }
            check(progress.pressBuy(sheet, fresh) === fresh && sheet.readingOrder().isEmpty())
        }
    }

    @get:Rule val temporary = TemporaryFolder()
    private val sessions = RestorePurchases.Sessions()
    private val session = sessions.replace()

    private fun PendingAnnouncements.redraw() = List(3) { observe("Ready") }.filterNotNull()

    @Test fun actionFocusFollowsTheRoleWhenPriceAppearsAndExpiresOnDismissal() = runBlocking {
        val store = FakeStore(listOf(details))
        val sheet = OfferSheet(words, coverage, setOf(2, 3), mapOf(4 to null))
        fun open() = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass))
        fun focus(bound: OfferSheet.Offer, role: Role) =
            if (sheet.visible === bound) sheet.readingOrder().single { it.role == role } else null
        val loading = open()
        val before = sheet.readingOrder()
        check(focus(loading, Role.Buy) == Node("Buy", Role.Buy, false))
        sheet.details(loading, store.details(listOf(pass)))
        val priced = checkNotNull(sheet.visible)
        val after = sheet.readingOrder()
        for (action in listOf(Node("Buy ${details.formattedPrice}", Role.Buy), Node("Restore", Role.Restore))) {
            val index = before.indexOfFirst { it.role == action.role }
            check(after[index].role != action.role)
            check(focus(loading, action.role) == null && focus(priced, action.role) == action)
        }
        sheet.dismiss()
        val fresh = open()
        sheet.details(loading, store.details(listOf(pass)))
        check(sheet.visible === fresh && focus(priced, Role.Buy) == null)
        check(sheet.readingOrder().first() == Node("Available"))
        check(focus(fresh, Role.Buy) == Node("Buy", Role.Buy, false))
    }

    @Test fun pendingCancellationIsSilentAndOnlyANewPressCanAnnounceAgain() = pendingAgain(redrawAfterCancel = true)

    @Test fun nextPendingAnnouncesEvenWhenCancellationAndNewPressShareOneRedraw() =
        pendingAgain(redrawAfterCancel = false)

    private fun pendingAgain(redrawAfterCancel: Boolean) = runBlocking {
        val store = FakeStore(listOf(details))
        val progress = BuyProgress(pass, "Pending") { "Failed" }
        val speech = PendingAnnouncements(progress, session::current)
        suspend fun begin(): OfferSheet.Offer {
            val sheet = sheetWith(store.details(listOf(pass)))
            val attempt = checkNotNull(progress.pressBuy(sheet, checkNotNull(sheet.visible)))
            store.outcomes += BuyState.Pending
            store.buy(pass).collect { progress.update(attempt, it) }
            check(speech.redraw() == listOf("Pending")) { "A new pending attempt must speak exactly once" }
            return attempt
        }
        val first = begin()
        store.revoke(pass) // Drop the fake pending entry before the explicit cancellation callback.
        progress.update(first, BuyState.Cancelled)
        check(progress.row == BuyProgress.Row(Action.Offer))
        if (redrawAfterCancel) check(speech.redraw().isEmpty())
        val second = begin()
        progress.update(first, BuyState.Cancelled)
        progress.update(second, BuyState.Pending)
        check(speech.redraw().isEmpty())
        progress.update(second, BuyState.Failed(StoreFailure.Unavailable))
        progress.update(second, BuyState.Cancelled)
        check(progress.row == BuyProgress.Row(Action.None, "Pending") && speech.redraw().isEmpty())
    }

    @Test fun reopenedCancellationRequiresTheExactMarkerAndRetiresOldSpeech() {
        fun open() = BuyProgress(pass, "Pending", restoredPending = pass) { "Failed" }
        val previous = open()
        val oldSpeech = PendingAnnouncements(previous, session::current)
        val fresh = sessions.replace()
        val progress = open()
        val marker = progress.row
        val speech = PendingAnnouncements(progress, fresh::current)
        check(oldSpeech.redraw().isEmpty()) { "A replaced session announced its pending row" }
        check(speech.redraw() == listOf("Pending"))
        progress.cancelPending(pass, previous.row)
        progress.cancelPending(ProductId("other"), marker)
        check(progress.row === marker && speech.redraw().isEmpty())
        progress.cancelPending(pass, marker)
        check(progress.row == BuyProgress.Row(Action.Offer) && speech.redraw().isEmpty())
        val sheet = sheetWith(StoreResult.Value(listOf(details)))
        check(progress.pressBuy(sheet, checkNotNull(sheet.visible)) != null)
    }

    @Test fun restoredPendingStaysQuietThroughFailedAndEmptyRestoresUntilVerified() = runBlocking {
        val progress = BuyProgress(pass, "Pending", restoredPending = pass) { "Failed" }
        val marker = progress.row
        val speech = PendingAnnouncements(progress, session::current)
        check(speech.redraw() == listOf("Pending"))
        val proof = EntitlementSource.Purchase("fixture", "synthetic")
        val disk = EntitlementStore(temporary.newFile().toPath(), mapOf(TitleId("sample") to coverage)) { id, p ->
            id == pass && p == proof
        }
        var reply: StoreResult<Entitlements> = StoreResult.Failure(StoreFailure.Unavailable)
        val purchases = RestorePurchases.start(session::current, { reply }) { check(it == reply) }
        val section = PurchasesSection(mapOf(pass to OwnedPass("Sample", details.name)), disk.read(), session::current)
        section.restore(purchases) { error("Failed restore published ownership") }
        check(progress.row === marker && speech.redraw().isEmpty())
        reply = StoreResult.Value(disk.read())
        section.restore(purchases, progress::ownership)
        check(progress.row === marker && speech.redraw().isEmpty())
        check(disk.record(pass, proof))
        reply = StoreResult.Value(disk.read())
        section.restore(purchases, progress::ownership)
        check(progress.row.action == Action.Delivery && speech.redraw() == listOf("Ready"))
        progress.cancelPending(pass, marker)
        section.restore(purchases, progress::ownership)
        check(progress.row.action == Action.Delivery && speech.redraw().isEmpty())
    }

    @Test fun currentContentAndTermsPrecedeUnchangedPriceAndNamedButton() {
        for (price in listOf(details.formattedPrice, "\u2067SECOND\u00a0FORMAT\u2069")) {
            val sheet = sheetWith(StoreResult.Value(listOf(details.copy(formattedPrice = price))))
            check(sheet.readingOrder() == listOf(
                Node("Available"), Node("Episode 2"), Node("Episode 3"),
                Node("Planned"), Node("Episode 4"), Node("Dates unconfirmed"),
                Node("One payment"), Node("Not a subscription"),
                Node(price, Role.Price), Node("Buy $price", Role.Buy), Node("Restore", Role.Restore),
            ))
            sheet.dismiss()
            check(sheet.readingOrder().isEmpty())
        }
    }

    @Test fun missingPriceLeavesDisabledBuyAndWorkingRestore() {
        for (reply in listOf(StoreResult.Failure(StoreFailure.Unavailable),
            StoreResult.Value(listOf(details.copy(formattedPrice = " "))))) {
            val sheet = sheetWith(reply)
            val nodes = sheet.readingOrder()
            check(nodes.none { it.role == Role.Price })
            check(nodes.single { it.role == Role.Buy } == Node("Buy", Role.Buy, false))
            check(nodes.last() == Node("Restore", Role.Restore))
            val shown = checkNotNull(sheet.visible)
            check(BuyProgress(pass, "Pending") { "Failed" }.pressBuy(sheet, shown) == null)
        }
    }

    @Test fun pendingAndVerifiedDeliveryAnnounceOnceEachAcrossRebinds() {
        val proof = EntitlementSource.Purchase("fixture", "synthetic")
        val disk = EntitlementStore(temporary.newFile().toPath(), mapOf(TitleId("sample") to coverage)) { id, p ->
            id == pass && p == proof
        }
        val progress = BuyProgress(pass, "Pending") { "Failed" }
        val speech = PendingAnnouncements(progress, session::current)
        val events = mutableListOf<String>()
        fun rebind() { events += speech.redraw() }
        rebind()
        val sheet = sheetWith(StoreResult.Value(listOf(details)))
        val attempt = checkNotNull(progress.pressBuy(sheet, checkNotNull(sheet.visible)))
        rebind()
        progress.update(attempt, BuyState.Pending)
        rebind()
        progress.ownership(disk.read())
        rebind()
        check(events == listOf("Pending"))
        check(disk.record(pass, proof))
        progress.ownership(disk.read())
        rebind()
        progress.ownership(disk.read())
        rebind()
        check(events == listOf("Pending", "Ready"))
        check(PendingAnnouncements(progress, session::current).redraw().isEmpty())
    }
}
