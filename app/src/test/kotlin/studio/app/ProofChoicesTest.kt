package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.compare.acceptsComparisonPin
import studio.surfaces.compare.submitComparisonPin
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ProofChoicesTest {
    private val chat = OpContext.InThread(ThreadId("desk"))
    private val sender = ContactId("peer")
    private val id = TitleId("board")
    private val date = StoryDate(YEAR, FIRST, FIRST)
    private val left = PinId("map")
    private val right = PinId("note")
    private val unseen = PinId("future")

    @Test
    fun aProofAndAComparePickCanCoexistWithoutExposingOtherTargets() {
        val pack = episode()
        val title = fixture()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { run ->
            val session = run.director
            run.advance(START)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            run.advanceUntilIdle()
            val now = session.state.value
            val links = ProofLinks(session) { _, _ -> error("Lookup must stay read-only") }
            val choices = links.destinations(now, right.value)
            assertEquals(listOf(LABEL, null), choices.map { it.name })
            assertEquals(listOf(false, true), choices.map { it.requiresConfirmation })
            assertTrue(choices.all { it.conversation == chat.id.value })
            assertEquals(LABEL, links.destinations(now, left.value).single().name)
            assertTrue(links.destinations(now, unseen.value).isEmpty())
            assertTrue(links.destinations(now.copy(), right.value).isEmpty())
            assertFalse(session.acceptsComparisonPin(now, left))
            assertFalse(session.acceptsComparisonPin(now, unseen))
            assertTrue(session.acceptsComparisonPin(now, right))
            session.submitComparisonPin(now, right)
            run.advanceUntilIdle()
            assertNull(session.state.value.lastRejection)
            assertNull(session.state.value.interaction)
            assertTrue(links.destinations(now, right.value).isEmpty())
        }
    }

    private fun fixture(): TitlePack {
        val api = EngineApi.CURRENT
        val manifest = TitleManifest(id, LABEL, FIRST, api, seasons = emptyList(), attention = AttentionMode.FREE)
        val contacts = listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME), Contact(sender, LABEL))
        val thread = ThreadDef(chat.id, LABEL, ThreadKind.CHAT, LABEL, AppId("chat"), contacts.map { it.id })
        val catalog = CatalogEntry(id, LABEL, FIRST, "", null, emptyList(), api)
        return TitlePack(manifest, Cast(contacts, listOf(thread)), emptyMap(), catalog, emptyMap(), emptyMap(), false)
    }

    private fun episode(): EpisodePack {
        val header = PackHeader(id, SeasonId("s"), FIRST, LABEL, date, "")
        val line = Op.Say(sender, Body.Text("Show me"), StoryInstant(date, StoryClock(INDEX)))
        val ops =
            listOf(
                Op.Enter(chat),
                line,
                Op.Grant(left, GrantMode.AUTO),
                Op.Grant(right, GrantMode.AUTO),
                Op.Ask(INDEX),
                Op.Ask(FIRST),
                Op.Lock("Done", true),
            )
        val show = OptionDef("OK", pins = listOf(right))
        val proof = InteractionDef(Presentation.PROOF, null, Resolution.OPTIONAL, "Show", null, listOf(show))
        val target = OptionDef("OK", targets = listOf(Target.Pin(right)))
        val tool = InteractionDef(Presentation.TOOL, "compare", Resolution.COMMIT, "Pick", null, listOf(target))
        val definitions = listOf(left, right, unseen).map { PinDef(it, it.value, LABEL) }
        val fields =
            buildJsonObject {
                put("form", "pick")
                put("reference", "pin(map)")
                putJsonArray("kinds") { add(JsonPrimitive("pin")) }
            }
        val direction = mapOf("choice.${ops.indexOf(Op.Ask(FIRST))}" to fields)
        return EpisodePack(header, ops, listOf(proof, tool), pins = definitions, direction = direction)
    }

    private companion object {
        const val YEAR = 2024
        const val FIRST = 1
        const val INDEX = 0
        const val START = 0L
        const val LABEL = "Station"
    }
}
