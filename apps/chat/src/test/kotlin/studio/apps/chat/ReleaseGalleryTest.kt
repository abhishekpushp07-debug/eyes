package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ArtworkKey
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaA11y
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import studio.apps.chat.media.mediaGridView
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.EngineApi
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PictureMetadata
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic episodes, operation addresses and content hash width.
class ReleaseGalleryTest {
    private val base = ArtworkEpisode()
    private val id = base.start.episode.title
    private val cast = base.start.cast
    private val manifest = TitleManifest(id, "Demo", 1, EngineApi.CURRENT, seasons = emptyList())
    private val entry = CatalogEntry(id, "Demo", 1, "", null, emptyList(), EngineApi.CURRENT)
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), true)
    private val sender = cast.contacts.first { it.id != base.start.player }
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(base.thread)),
            Op.Say(sender.id, Body.Media("photo")),
            Op.Lock("End", true),
        )
    private val picture = PictureMetadata("A blue kite", emptyList())
    private val image = AssetRef("kite", "image", false, hash = "a".repeat(64), op = 1, picture = picture)

    private fun read(
        episode: Int,
        ref: AssetRef,
    ): EpisodePack? {
        val header = base.pack.header.copy(episode = episode)
        val bytes = PackCodec.V1.encode(EpisodePack(header, ops).withAssets(true, listOf(ref)))
        val expected = PackExpectation(id, header.season, episode, cast, release = true)
        return PackReader.read(bytes, expected).getOrNull()
    }

    private fun play(
        episode: Int,
        carry: Carry = Carry(),
    ): Pair<GridItem, Carry> {
        val pack = assertNotNull(read(episode, image))
        val initial = World.start(title, pack, carry)
        val result = Vm.run(pack, initial)
        assertEquals(Block.Ended, result.block)
        val event = result.emits.filterIsInstance<Emit.ItemAdded>().single()
        val origin = assertNotNull(event.mediaOrigin)
        val ref = pack.header.assetRefs.single { it.op == origin.operation }
        val key = ArtworkKey(result.world.episode, base.thread, event.item)
        val alt = MediaA11y.photo(ref.picture?.alt, sender.name, "")
        val row = GridItem(key, ref.id, GridKind.PHOTO, alt)
        return row to assertNotNull(result.world.result).carry
    }

    @Test
    fun loadedReleaseMediaWorksWithoutPlaceholderOrDevelopmentText() {
        assertNull(read(1, image.copy(brief = "Development only")))
        assertNull(read(1, image.copy(placeholder = true, hash = null)))
        val (first, carry) = play(1)
        val replay = play(1).first
        val original = PlayerPin(base.thread, first.key.seq, first.key.episode.episode)
        val pins = carry.inventory.playerPins.adding(original)
        val saved = carry.copy(inventory = carry.inventory.copy(playerPins = pins))
        val (next, carried) = play(2, saved)
        assertTrue(original in carried.inventory.playerPins)
        assertTrue(PlayerPin(base.thread, next.key.seq, next.key.episode.episode) !in carried.inventory.playerPins)
        var visible = setOf(first.key)
        val grid = MediaGrid(base.thread.value, sequenceOf(first)) { it in visible }
        assertEquals(listOf(first), grid.entries(MediaTab.IMAGES))
        val opened = mutableListOf<GridItem>()
        grid.open(first, opened::add)
        for (other in listOf(replay, next)) {
            assertEquals(first.sequence, other.sequence)
            assertNotEquals(first.key, other.key)
            visible = setOf(other.key)
            assertTrue(grid.entries(MediaTab.IMAGES).isEmpty())
            grid.open(first) { error("stale open") }
            grid.showInChat(first) { error("stale jump") }
        }
        assertEquals(listOf(first), opened)
    }

    @Test
    fun retainedScreenReaderActionCannotOpenAnEarlierEpisode() {
        val (first, carry) = play(1)
        val next = play(2, carry).first
        val grid = mutableStateOf(MediaGrid(base.thread.value, sequenceOf(first)) { it == first.key })
        val opened = mutableListOf<GridItem>()
        withConversation(content = {
            mediaGridView(grid.value, opened::add) {}
        }) { view ->
            val tile =
                view.mediaNodes(merged = true).single {
                    first.label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val activate = assertNotNull(tile.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(activate())
            grid.value = MediaGrid(base.thread.value, sequenceOf(next)) { false }
            view.layoutChat()
            for (merged in listOf(false, true)) assertFalse(first.label in view.mediaLabels(merged))
            assertFalse(activate())
            assertEquals(listOf(first), opened)
        }
    }
}
