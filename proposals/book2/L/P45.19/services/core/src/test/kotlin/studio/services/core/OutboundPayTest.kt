package studio.services.core

import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.services.core.fake.FakeStore
import studio.services.core.outbound.Outbound
import studio.services.core.outbound.OutboundKind
import studio.services.core.outbound.OutboundKind.*
import studio.services.core.outbound.OutboundPay
import studio.services.core.pay.*
import studio.ui.hub.pay.BuyProgress
import studio.ui.hub.pay.OfferSheet
import studio.ui.hub.pay.OfferSheet.Surface.TitlePage

class OutboundPayTest {
    private val pay = OutboundPay()
    private val counts = mutableMapOf<OutboundKind, Int>()
    private var refuse = false
    private var defer = false
    private var retained: (() -> Unit)? = null
    private val gate = object : Outbound {
        override fun count(kind: OutboundKind) = counts[kind] ?: 0
        override fun <T> send(kind: OutboundKind, block: () -> T): T? {
            if (refuse) return null
            if (kind == Purchase && !pay.consumeBuyPress()) return null
            counts[kind] = count(kind) + 1
            if (defer) {
                retained = { check((block() as? Boolean) == false) }
                return null
            }
            retained?.invoke()
            val result = block()
            if (retained != null) check((block() as? Boolean) == false)
            return result
        }
    }
    private val id = ProductId("synthetic.pass")
    private val store = FakeStore(listOf(ProductDetails(id, "pass", "formatted")))
    private val line = BuyProgress(id, "waiting") { it.name }
    private val sheet = OfferSheet(
        OfferSheet.Words("now", "later", "dates", "once", "pass", "restore", "buy"),
        mapOf(2 to setOf(id)), setOf(2), emptyMap(),
    )
    private val calls = mutableListOf<ProductId>()

    private fun open(): OfferSheet.Offer = runBlocking {
        val request = checkNotNull(sheet.pressPassRow(TitlePage, 2, id))
        check(line.pressBuy(sheet) == null)
        sheet.details(request, store.details(listOf(id)))
        checkNotNull(sheet.visible)
    }

    private fun button(offer: OfferSheet.Offer) = pay.bind(
        gate, offer, { it.product }, { if (sheet.visible === offer) line.pressBuy(sheet) else null },
    ) { product ->
        calls += product
        check(gate.send<Unit>(Purchase) { error("reentrant send") } == null)
        store.outcomes += BuyState.Cancelled
        runBlocking { store.buy(product).collect { line.update(offer, it) } }
    }

    @Test fun seasonWithoutBuy() {
        val title = TitleId("synthetic")
        val season = (1..6).associateWith { if (it == 1) emptySet() else setOf(id) }
        val owned = Entitlements(mapOf(title to season), mapOf(id to EntitlementSource.Grant("fixture")))
        for (episode in season.keys) {
            check(owned.covers(title, episode))
            gate.send(CloudSave) { Unit }
            gate.send(AchievementUnlock) { Unit }
            runBlocking { store.owned() }
        }
        check(gate.count(CloudSave) == 6 && gate.count(AchievementUnlock) == 6)
        check(gate.send<Unit>(Purchase) { error("unpressed") } == null)
        check(gate.count(Purchase) == 0 && calls.isEmpty())
    }

    @Test fun exactPressOnly() {
        val stale = button(open())
        sheet.dismiss()
        check(!stale())
        val shown = open()
        val earlier = button(shown)
        val current = button(shown)
        check(!earlier() && sheet.visible === shown)
        check(current() && sheet.visible == null)
        check(!current() && !button(shown)())
        check(gate.count(Purchase) == 1 && calls == listOf(id))
        check(button(open())())
        check(gate.count(Purchase) == 2 && calls == listOf(id, id))
    }

    @Test fun expiredAndDuplicateGateCallsCannotLaunch() {
        val old = Any()
        val pressed = pay.bind(gate, old, { ProductId("other") }, { old }) { calls += it }
        defer = true
        check(!pressed())
        checkNotNull(retained).invoke()
        check(calls.isEmpty())
        defer = false
        check(button(open())())
        checkNotNull(retained).invoke()
        check(calls == listOf(id))
    }

    @Test fun refusalConsumesTheAttempt() {
        val current = button(open())
        refuse = true
        check(!current())
        refuse = false
        check(!current() && !pay.consumeBuyPress())
        check(gate.count(Purchase) == 0 && calls.isEmpty())
    }
}
