package studio.apps.chat

import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineDispatcher
import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.proof.SubmittedProofs
import studio.engine.director.Pace
import studio.engine.query.Pins
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal abstract class ProofSessionFixture {
    protected val submitted = SubmittedProofs()
    protected var readingPins: () -> Unit = {}
    protected val id = TitleId("sample")
    private val player = ContactId("player")
    private val other = ContactId("other")
    protected val context = OpContext.InThread(ThreadId("test"))
    protected val pin = PinId("item")
    private val header =
        PackHeader(id, SeasonId("s1"), EPISODE, "test", StoryDate(YEAR, MONTH, DAY), "", release = true)
    private val title = title()

    protected fun title(showPatience: Boolean = true): TitlePack {
        val manifest =
            TitleManifest(id, "test", VERSION, EngineApi.CURRENT, seasons = emptyList(), showPatience = showPatience)
        val members = listOf(player, other)
        val thread = ThreadDef(context.id, "test", ThreadKind.CHAT, "test", AppId("chat"), members, true)
        val cast = Cast(listOf(Contact(player, "Me", kind = ContactKind.ME), Contact(other, "Other")), listOf(thread))
        val catalog = CatalogEntry(id, "test", VERSION, "", null, emptyList(), EngineApi.CURRENT)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
    }

    private val options = listOf(OptionDef("Proof", pins = listOf(pin)))
    private val question = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, options)
    protected open val program =
        EpisodePack(
            header,
            listOf(
                Op.Enter(context),
                Op.Say(other, Body.Text("First")),
                Op.Grant(pin),
                Op.Say(other, Body.Text("Second")),
                Op.Ask(QUESTION),
                Op.Lock("Done", true),
            ),
            listOf(question),
            pins = listOf(PinDef(pin, "Test", "")),
        )

    protected fun TitleSession.anchorLine(): Int = checkNotNull(state.value.interaction?.anchor).seq

    protected fun exercise(run: (VirtualDirector<TitleSession, SessionState>, ProofAttachment.Owner) -> Unit) {
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, program, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            val host = it.director
            var available: Pins? = null
            it.observe(host.selectors.pins) { latest -> available = latest }
            val owner =
                ProofAttachment.Owner(host, submitted) {
                    readingPins()
                    checkNotNull(available)
                }
            assertNull(owner.open())
            host.intent(Intent.SetPace(Pace.INSTANT))
            host.intent(Intent.Unlock(null))
            host.intent(Intent.Focus(context))
            it.advanceUntilIdle()
            assertEquals(QUESTION, checkNotNull(host.state.value.interaction).index)
            run(it, owner)
            owner.retire()
            host.intent(Intent.Close)
            it.advanceUntilIdle()
            assertNull(owner.open())
        }
    }

    protected fun checkSubmission(
        line: Int,
        now: Long,
        origin: Rect,
    ) {
        val posted = assertNotNull(submitted[context.id, line]).single()
        assertEquals(pin.value, posted.pin)
        val inventory = Pins(persistentSetOf(pin), persistentSetOf(), persistentSetOf())
        assertTrue(posted.visible(inventory, archived = false))
        assertFalse(posted.visible(inventory, archived = true))
        assertFalse(posted.visible(null, archived = false))
        assertFalse(posted.visible(inventory.copy(held = persistentSetOf()), archived = false))
        assertEquals(origin, posted.launch(now))
        assertNull(posted.launch(now))
        assertEquals(setOf(pin.value), submitted.shown(QUESTION))
    }

    protected companion object {
        const val REJECTIONS = 2
        const val VERSION = 1
        const val EPISODE = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
        const val DELAY = 1L
        const val QUESTION = 0
    }
}
