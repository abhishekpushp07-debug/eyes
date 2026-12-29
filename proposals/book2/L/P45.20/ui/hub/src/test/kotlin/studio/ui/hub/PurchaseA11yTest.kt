package studio.ui.hub

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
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
internal class PendingAnnouncements {
    private var waiting = false

    fun observe(row: BuyProgress.Row, delivered: String): String? {
        val wasWaiting = waiting
        waiting = row.action == Action.None && row.line != null
        return when {
            waiting && !wasWaiting -> row.line
            wasWaiting && row.action == Action.Delivery -> delivered
            wasWaiting && row.action == Action.Retry -> row.line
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
    @get:Rule val temporary = TemporaryFolder()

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
            check(BuyProgress(pass, "Pending") { "Failed" }.pressBuy(sheet) == null)
        }
    }

    @Test fun pendingAndVerifiedDeliveryAnnounceOnceEachAcrossRebinds() {
        val proof = EntitlementSource.Purchase("fixture", "synthetic")
        val disk = EntitlementStore(temporary.newFile().toPath(), mapOf(TitleId("sample") to coverage)) { id, p ->
            id == pass && p == proof
        }
        val progress = BuyProgress(pass, "Pending") { "Failed" }
        val speech = PendingAnnouncements()
        val events = mutableListOf<String>()
        fun rebind() = repeat(3) { speech.observe(progress.row, "Ready")?.let(events::add) }
        rebind()
        val attempt = checkNotNull(progress.pressBuy(sheetWith(StoreResult.Value(listOf(details)))))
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
        check(PendingAnnouncements().observe(progress.row, "Ready") == null)
    }
}
