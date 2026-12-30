package studio.apps.ledger

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A phone in his hand has a title with its own look: another object, the same story. */
@Suppress("MagicNumber") // An invented day.
internal class SecondPhoneTest {
    private val app = AppDef(AppId("book"), "ledger", "Case")
    private val title = title("sample")

    @Test
    fun hisPageLiesOnASecondPhoneOfTheSameStory() {
        assertNotNull(pageOn(title))
        assertNotNull(pageOn(title.copy()))
    }

    @Test
    fun noPageOfThisStoryLiesInThePhoneOfAnother() = assertNull(pageOn(title("other")))

    private fun pageOn(phone: TitlePack) =
        VirtualDirector(
            { scope, clock ->
                val worker = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, PACK, clock, dispatcher = worker)
            },
            { it.state },
        ).use { run ->
            val session = run.director
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(BOOK)).forEach(session::intent)
            run.advanceUntilIdle()
            val ledger = assertNotNull(LedgerPlugin.forTitle(session, title))
            SessionPhoneHost<AppRoute, SurfaceRequest, Unit>(session, phone, Still, Unit) {}.use { host ->
                ledger.visible(session.state.value, AppRoute(app.id), host)
            }
        }

    private fun title(id: String): TitlePack {
        val manifest = TitleManifest(TitleId(id), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
        val cast = Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList())
        return TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    }

    private object Still : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ): Unit = error("Unexpected app switch")

        override fun push(route: AppRoute): Unit = error("Unexpected route")

        override fun back(): Unit = error("Unexpected back")

        override fun home(): Unit = error("Unexpected home")

        override fun showSurface(request: SurfaceRequest): Unit = error("Unexpected surface")
    }

    private companion object {
        const val ONE = 1
        val BOOK = OpContext.InApp(AppId("book"))
        val PACK =
            EpisodePack(
                PackHeader(TitleId("sample"), SeasonId("s"), ONE, "", StoryDate(2030, 1, 1), ""),
                listOf(Op.Enter(BOOK), Op.Page(0), Op.Lock("End", true)),
                pages = listOf(PageDef(listOf(listOf(PagePart.Blank("blue"))), listOf("blue", "red"))),
            )
    }
}
