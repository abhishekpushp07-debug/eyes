package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.ui.hub.account.EarnedLink
import studio.ui.hub.account.EarnedLink.PlatformList
import studio.ui.hub.account.EarnedLink.Surface

class EarnedLinkTest {
    private data class Client(val profile: Any)
    private var client: Client? = Client(Any())
    private val host = EarnedLink { client }
    private var visit = Any()
    private var opens = 0
    private val list = PlatformList { opens++ }
    private val requests = mutableListOf<(PlatformList?) -> Unit>()

    private fun show(
        surface: Surface = Surface.TitlePage,
        signedIn: Boolean = true,
        observedClient: Client? = client,
    ): EarnedLink.Action? {
        val original = visit
        return host.present(surface, signedIn, observedClient, { visit === original }, requests::add)
    }

    @Test fun onlySignedInTitleShowsAnAction() {
        for (surface in Surface.entries) {
            assertNull(show(surface, false))
            if (surface != Surface.TitlePage) assertNull(show(surface))
        }
        assertNotNull(show())
        assertEquals(0, requests.size)
    }

    @Test fun onePressOnePlatformListWithoutLocalData() {
        val link = show()!!
        link.press()
        link.press()
        requests.single()(list)
        requests.single()(list)
        assertEquals(1, opens)
        val api = link.javaClass.declaredMethods.filter {
            java.lang.reflect.Modifier.isPublic(it.modifiers) && !it.isSynthetic
        }
        assertEquals(listOf("press"), api.map { it.name })
        assertEquals(0, api.single().parameterCount)
        assertEquals(Void.TYPE, api.single().returnType)
    }

    @Test fun departuresRetirePendingAndDisplayedLinks() {
        for (surface in Surface.entries.filter { it != Surface.TitlePage }) {
            val stale = show()!!
            assertNull(show(surface))
            stale.press()
            show()!!.press()
            assertNull(show(surface))
            requests.last()(list)
        }
        assertEquals(Surface.entries.size - 1, requests.size)
        assertEquals(0, opens)
    }

    @Test fun replacementBeforePressOrReplyRequiresAFreshPress() {
        val stale = show()!!
        visit = Any()
        stale.press()
        show()!!.press()
        visit = Any()
        requests.single()(list)
        assertEquals(0, opens)
        show()!!.press()
        val replacement = show()!!
        requests.last()(list)
        replacement.press()
        assertEquals(0, opens)
        requests.last()(list)
        assertEquals(1, opens)
    }

    @Test fun lateTitleObservationCannotUseAnEqualReplacementClient() {
        val observed = client!!
        client = observed.copy()
        assertEquals(observed, client)
        assertNotSame(observed, client)
        val late = show(observedClient = observed)
        late?.press()
        requests.firstOrNull()?.invoke(list)
        assertEquals(0, opens)
        assertTrue(requests.isEmpty())
        assertNull(late)
        show()!!.press()
        requests.single()(list)
        assertEquals(1, opens)
    }

    @Test fun staleObservationCannotRetireTheReplacementPress() {
        val observed = client!!
        client = observed.copy()
        show()!!.press()
        val late = show(observedClient = observed)
        requests.single()(list)
        assertEquals(1, opens)
        assertNull(late)
    }

    @Test fun earlierVisitOnTheSameClientCannotRetireTheCurrentPress() {
        val observedClient = client
        val previous = visit
        visit = Any()
        show()!!.press()
        assertNull(host.present(Surface.TitlePage, true, observedClient, { visit === previous }, requests::add))
        requests.single()(list)
        assertEquals(1, opens)
    }

    @Test fun missingObservationCannotBorrowANowAvailableClient() {
        assertNull(show(observedClient = null))
        assertTrue(requests.isEmpty())
        assertNotNull(show())
    }

    @Test fun equalClientReplacementDuringPreparationNeedsANewPress() {
        val first = client!!
        val pending = show()!!
        pending.press()
        val late = requests.single()
        client = first.copy()
        assertEquals(first, client)
        assertNotSame(first, client)
        assertSame(first.profile, client!!.profile)
        late(list)
        assertEquals(0, opens)

        val replacement = show()!!
        pending.press()
        late(list)
        assertEquals(1, requests.size)
        replacement.press()
        replacement.press()
        assertEquals(2, requests.size)
        late(list)
        assertEquals(0, opens)
        requests.last()(list)
        requests.last()(list)
        assertEquals(1, opens)
    }

    @Test fun clientChangeBeforePressDoesNotStartPreparation() {
        val stale = show()!!
        client = client!!.copy()
        stale.press()
        assertTrue(requests.isEmpty())
    }

    @Test fun unavailableClientHasNoActionAndCannotFinishAnEarlierPress() {
        show()!!.press()
        client = null
        requests.single()(list)
        assertEquals(0, opens)
        assertNull(show())
    }

    @Test fun phoneAndSignedOutViewsDoNotQueryThePlatform() {
        val quiet = EarnedLink { error("client lookup") }
        for (surface in Surface.entries) {
            for (signedIn in listOf(false, true)) {
                if (surface == Surface.TitlePage && signedIn) continue
                assertNull(quiet.present(surface, signedIn, null, { error("visit lookup") }) { error("prepare") })
            }
        }
    }

    @Test fun failureSignOutAndDisposalRetireCallbacks() {
        show()!!.press()
        requests.last()(null)
        requests.last()(list)
        show()!!.press()
        assertNull(show(signedIn = false))
        requests.last()(list)
        show()!!.press()
        host.leave()
        requests.last()(list)
        assertEquals(0, opens)
    }
}
