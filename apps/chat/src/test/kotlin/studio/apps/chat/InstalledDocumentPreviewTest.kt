package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.query.documentPreview
import studio.engine.session.Intent
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class InstalledDocumentPreviewTest {
    private val source = MediaSessionFixture()
    private val thread = source.cast.threads.single()
    private val author =
        source.cast.contacts
            .single { it.kind != ContactKind.ME }
            .id
    private val player =
        source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val asset = AssetId("receipt")
    private val pages = JsonArray(listOf(JsonPrimitive("$EXCERPT\nThird line"), JsonPrimitive("Next page")))
    private val document =
        mapOf(
            "id" to JsonPrimitive(asset.value),
            "template" to JsonPrimitive(TEMPLATE),
            "pages" to pages,
        )

    private fun pack(
        data: JsonObject = JsonObject(document),
        target: AssetId? = asset,
        episode: Int = source.pack.header.episode,
    ): EpisodePack {
        val ops =
            listOf(
                Op.Enter(source.context),
                Op.Say(author, Body.Doc(FILE, target)),
                Op.Say(player, Body.Text("Thanks.")),
                Op.Lock("Done", true),
            )
        val header = source.pack.header.copy(episode = episode)
        return EpisodePack(
            header,
            ops,
            direction = mapOf("doc.receipt" to data),
        ).withAssets(false, emptyList()).withHashes()
    }

    @Test
    fun onlyTheVisibleInstanceAndItsMatchingDocumentMayRevealThePreview() {
        val pack = pack()
        val result = Vm.run(pack, World.start(source.title, pack))
        val view = RevealedWorld(result.world, result.world.seq, pack)
        val item = view.items(source.context).first() as Item.Bubble
        val preview = assertNotNull(view.documentPreview(thread.id, item))
        assertEquals(pages.size, preview.pageCount)
        assertEquals(TEMPLATE, preview.template)
        assertEquals(EXCERPT, preview.firstLines)
        assertNull(view.documentPreview(thread.id, item.copy()))
        val hidden = RevealedWorld(result.world, item.seq.dec(), pack)
        assertNull(hidden.documentPreview(thread.id, item))
        val other = pack(episode = pack.header.episode.inc())
        assertNull(RevealedWorld(result.world, result.world.seq, other).documentPreview(thread.id, item))
        val unsafe =
            listOf(
                document + ("id" to JsonPrimitive("another")),
                document + ("template" to JsonPrimitive(" ")),
                document + ("pages" to JsonArray(emptyList())),
                document + ("pages" to JsonArray(listOf(JsonPrimitive("One"), JsonPrimitive(false)))),
                document + ("pin" to JsonPrimitive("P01")),
            )
        for (data in unsafe) {
            val unavailable = RevealedWorld(result.world, result.world.seq, pack(JsonObject(data)))
            assertNull(unavailable.documentPreview(thread.id, item))
        }
    }

    @Test
    fun theInstalledSheetReceivesOnlyTheFirstTwoLinesAfterATap() {
        assertEquals(setOf(TEMPLATE to EXCERPT), open(pack(), true))
    }

    @Test
    fun noDocumentIsResolvedByItsMatchingFilenameAlone() {
        assertTrue(open(pack(target = null), false).isEmpty())
    }

    private fun open(
        pack: EpisodePack,
        typed: Boolean,
    ): Set<Pair<String, String>> {
        val shown = mutableSetOf<Pair<String, String>>()
        source.playing(pack).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(INITIAL_FRAME_MS)
            val notice =
                owner.state.value.director.notices
                    .last()
            owner.intent(Intent.Unlock(notice))
            owner.intent(Intent.Focus(source.context))
            time.advanceUntilIdle()
            val graph = InstalledChat(owner, source.title, pack)
            val services =
                ChatServices(owner, pack, graph, graph.voices) { template, lines ->
                    SideEffect { shown.add(template to lines) }
                }
            val host = SessionPhoneHost(owner, source.title, graph, services) {}
            val plugin = ChatPlugins.forTitle(source.title).single { it.kind == "chat" }
            withConversation(content = {
                StudioTheme { plugin.Screen(AppRoute(thread.host, thread.id), host) }
            }) { view ->
                view.settleChat()
                assertTrue(shown.isEmpty())
                view.openDocument(typed)
                view.settleChat()
            }
            host.close()
        }
        return shown
    }

    private fun ComposeView.openDocument(typed: Boolean) {
        val visible = mediaLabels()
        assertTrue(FILE in visible)
        assertEquals(typed, EXCERPT in visible)
        assertFalse(visible.any { "Third line" in it || "Next page" in it })
        val open =
            mediaNodes(merged = true).firstNotNullOf { node ->
                val names = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                if (names.any { it.text == FILE }) node.config.getOrNull(SemanticsActions.OnClick)?.action else null
            }
        assertTrue(open())
    }

    private companion object {
        const val INITIAL_FRAME_MS = 0L
        const val FILE = "receipt"
        const val TEMPLATE = "typewriter"
        const val EXCERPT = "Monday\nOne ticket"
    }
}
