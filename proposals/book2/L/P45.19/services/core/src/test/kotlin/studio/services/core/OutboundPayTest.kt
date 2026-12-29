package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart.UNDISPATCHED
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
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
    @get:Rule val files = TemporaryFolder()
    private val pay = OutboundPay()
    private val counts = mutableMapOf<OutboundKind, Int>()
    private var refuse = false
    private var defer = false
    private var retained: (() -> Unit)? = null
    private var beforeConsent: () -> Unit = {}
    private var afterConsent: () -> Unit = {}
    private val gate = object : Outbound {
        override fun count(kind: OutboundKind) = counts[kind] ?: 0
        override fun <T> send(kind: OutboundKind, block: () -> T): T? {
            if (refuse) return null
            if (kind == Purchase) {
                beforeConsent()
                if (!pay.consumeBuyPress()) return null
            }
            counts[kind] = count(kind) + 1
            if (kind == Purchase) afterConsent()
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
    private val sessions = RestorePurchases.Sessions()
    private val session = sessions.replace()
    private var waitForOwned: CompletableDeferred<Unit>? = null
    private val coordinator by lazy {
        val client = object : Store by store {
            override suspend fun owned(): StoreResult<List<BuyState.Purchased>> {
                waitForOwned?.await()
                return store.owned()
            }
        }
        val disk = EntitlementStore(files.root.toPath().resolve("held"), emptyMap()) { _, _ -> false }
        PurchaseCoordinator(client, disk, { false }, { false }, session::current, { _, _ -> }, line::ownership)
    }

    private suspend fun open(): OfferSheet.Offer {
        val request = checkNotNull(sheet.pressPassRow(TitlePage, 2, id))
        check(line.pressBuy(sheet, request) == null)
        sheet.details(request, store.details(listOf(id)))
        return checkNotNull(sheet.visible)
    }

    private fun button(offer: OfferSheet.Offer) = pay.bind(
        gate, offer, { it.product }, { line.pressBuy(sheet, offer) }, session::current,
    ) begin@{ product ->
        val handle = coordinator.begin(product) ?: return@begin null
        fun launch(bound: ProductId) {
            calls += bound
            check(gate.send<Unit>(Purchase) { error("reentrant send") } == null)
            store.outcomes += BuyState.Cancelled
            runBlocking {
                store.buy(bound).collect {
                    check(coordinator.update(handle, it) is StoreResult.Value)
                    line.update(offer, it)
                }
            }
        }
        ::launch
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

    @Test fun exactPressOnly() = runBlocking {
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

    @Test fun expiredAndDuplicateGateCallsCannotLaunch() = runBlocking {
        val old = open()
        val pressed = button(old)
        defer = true
        check(!pressed())
        checkNotNull(retained).invoke()
        check(calls.isEmpty())
        line.update(old, BuyState.Failed(StoreFailure.Rejected))
        defer = false
        check(button(open())())
        checkNotNull(retained).invoke()
        check(calls == listOf(id))
    }

    @Test fun refusalConsumesTheAttempt() = runBlocking {
        val shown = open()
        val current = button(shown)
        refuse = true
        check(!current())
        refuse = false
        check(!current() && !pay.consumeBuyPress())
        check(gate.count(Purchase) == 0 && calls.isEmpty())
        line.update(shown, BuyState.Failed(StoreFailure.Rejected))
        check(line.row.action == BuyProgress.Action.Retry && button(open())())
        check(gate.count(Purchase) == 1 && calls == listOf(id))
    }

    @Test fun retiredHandlerCannotDismissOrSend() = runBlocking {
        val shown = open()
        val old = button(shown)
        sessions.replace()
        check(!old() && sheet.visible === shown && line.row.action == BuyProgress.Action.Offer)
        check(gate.count(Purchase) == 0 && calls.isEmpty())
    }

    @Test fun retirementAtConsentDeniesAdmission() = runBlocking {
        beforeConsent = session::retire
        check(!button(open())() && !pay.consumeBuyPress())
        check(gate.count(Purchase) == 0 && calls.isEmpty())
    }

    private fun bindSession(
        owner: RestorePurchases.Sessions.Session,
        product: () -> ProductId = { id },
    ): suspend () -> Boolean {
        val offer = Any()
        return pay.bind(gate, offer, { product() }, { offer }, owner::current) {
            { bound -> calls += bound }
        }
    }

    @Test fun lateRenderCannotDisplaceThePressOnReturn() = runBlocking {
        val previous = bindSession(session)
        val other = sessions.replace()
        val fresh = bindSession(sessions.replace())
        check(!previous() && !bindSession(other)() && !bindSession(session)())
        check(calls.isEmpty() && gate.count(Purchase) == 0)
        check(fresh() && !fresh() && calls == listOf(id) && gate.count(Purchase) == 1)
    }

    @Test fun accountChangesWhileReadingTheProduct() = runBlocking {
        lateinit var fresh: suspend () -> Boolean
        val stale = bindSession(session) {
            fresh = bindSession(sessions.replace())
            id
        }
        check(!stale() && calls.isEmpty() && gate.count(Purchase) == 0)
        check(fresh() && calls == listOf(id) && gate.count(Purchase) == 1)
    }

    @Test fun newerOfferBoundDuringLookupKeepsItsHandler() = runBlocking {
        val shown = open()
        lateinit var fresh: suspend () -> Boolean
        val stale = bindSession(session) {
            fresh = button(shown)
            id
        }
        check(!stale() && sheet.visible === shown && calls.isEmpty() && gate.count(Purchase) == 0)
        check(fresh() && calls == listOf(id) && gate.count(Purchase) == 1)
    }

    @Test fun lateRenderDuringConsentLeavesTheCurrentPressIntact() = runBlocking {
        val fresh = bindSession(sessions.replace())
        beforeConsent = { bindSession(session) }
        check(fresh() && !pay.consumeBuyPress())
        check(calls == listOf(id) && gate.count(Purchase) == 1)
    }

    @Test fun sessionReplacementAfterConsentStopsTheLaunch() = runBlocking {
        val pressed = button(open())
        lateinit var fresh: suspend () -> Boolean
        afterConsent = {
            afterConsent = {}
            fresh = bindSession(sessions.replace())
        }
        check(!pressed() && !pay.consumeBuyPress())
        check(gate.count(Purchase) == 1 && calls.isEmpty())
        check(fresh() && !pressed() && calls == listOf(id) && gate.count(Purchase) == 2)
    }

    @Test fun retiredSessionWhileBeginWaits() = blockedBegin(retire = true)

    @Test fun reboundHandlerWhileBeginWaits() = blockedBegin(retire = false)

    private fun blockedBegin(retire: Boolean) = runBlocking {
        val shown = open()
        val old = button(shown)
        val release = CompletableDeferred<Unit>()
        waitForOwned = release
        val refresh = async(start = UNDISPATCHED) { coordinator.refresh() }
        val stale = async(start = UNDISPATCHED) { old() }
        check(!refresh.isCompleted && !stale.isCompleted && sheet.visible == null)
        if (retire) sessions.replace() else line.update(shown, BuyState.Failed(StoreFailure.Rejected))
        val fresh = if (retire) null else button(open())
        release.complete(Unit)
        check((refresh.await() is StoreResult.Failure) == retire)
        check(!stale.await() && !old() && !pay.consumeBuyPress())
        check(gate.count(Purchase) == 0 && calls.isEmpty())
        if (fresh != null) check(fresh() && gate.count(Purchase) == 1 && calls == listOf(id))
    }
}
