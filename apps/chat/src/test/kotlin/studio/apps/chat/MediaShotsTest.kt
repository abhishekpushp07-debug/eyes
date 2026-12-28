package studio.apps.chat

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.chat.media.DocCard
import studio.apps.chat.media.LocalBriefCanvas
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.PackArtwork
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.albumGrid
import studio.apps.chat.media.docCardView
import studio.apps.chat.media.documentPanel
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.photoBubbleView
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

private const val FIRST_PAGE = 0
private const val MIN_STILLS = 2
private val passageKinds = setOf("photo", "screenshot", "scan")

private fun EpisodePack.body(index: Int) = (ops[index] as Op.Say).body as Body.Media

/** A grant can own images too. Only exclude stills accounted for by that grant's model. */
private fun EpisodePack.messageImages(): List<AssetRef> {
    val images = header.assetRefs.filter { it.kind == "image" }
    val (stills, messages) = images.partition { ops.getOrNull(checkNotNull(it.op)) is Op.Grant }
    stills.groupBy { checkNotNull(it.op) }.forEach { (op, refs) ->
        val block = checkNotNull(direction["model.$op"])
        val model = header.assetRefs.singleOrNull { it.op == op && it.kind == "model" }
        check(model?.id == checkNotNull(block["asset"]).jsonPrimitive.content)
        val declared = checkNotNull(block["stills"]).jsonArray
        val ids = declared.map { checkNotNull(it.jsonObject["asset"]).jsonPrimitive.content }
        check(ids.size >= MIN_STILLS && ids.distinct().size == ids.size)
        check(refs.map { it.id }.sorted() == ids.sorted())
    }
    return messages
}

/** Keep header order across shot pairs. Only image references advance a message's page. */
internal fun EpisodePack.passagePhotos(): List<Pair<Int, PackArtwork>> {
    check(!header.release)
    val pages = mutableMapOf<Int, Int>()
    val photos =
        messageImages().map { ref ->
            val op = checkNotNull(ref.op)
            val page = pages.getOrDefault(op, FIRST_PAGE)
            pages[op] = page.inc()
            val image = checkNotNull(PackArtwork.resolve(this, op, page, "Sender", "13.05"))
            check(image.card.assetId == ref.id)
            body(op).assets.getOrNull(page)?.let { check(it.value == ref.id) }
            op to image
        }
    // The compiler emits no image for a video loop. Still require every declared photo, even a missing album.
    ops.forEachIndexed { op, instruction ->
        val media = (instruction as? Op.Say)?.body as? Body.Media ?: return@forEachIndexed
        if (media.kind in passageKinds || op in pages) check(pages[op] == media.count)
    }
    return photos
}

// A later redraw cannot tell us which conflicting measurement belongs to the captured frame.
internal fun MutableMap<String, String?>.recordCanvas(
    key: String,
    row: String,
) {
    this[key] = if (key in this && this[key] != row) null else row
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class MediaShotsTest {
    private val failures = mutableListOf<AssertionError>()
    private val measuredSlots = setOf(0, 1, 2, 3, 4, 5)
    private val briefRows = mutableMapOf<String, String?>()
    private val title = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$title/s1/e01.pack")).getOrNull())
    private val photos = pack.passagePhotos()
    private val voice =
        pack.body(
            checkNotNull(
                pack.header.assetRefs
                    .single { it.kind == "voice" }
                    .op,
            ),
        )
    private val document = DocCard("notes.txt", 1, "Text", "Line one\nLine two\nLine three\nLine four")
    private val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)

    @Test
    fun render() {
        // The passage references show development cards. Robolectric can start with release flags.
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val flags = info.flags
        try {
            check(!pack.header.release)
            info.flags = flags or ApplicationInfo.FLAG_DEBUGGABLE
            renderMatrix()
        } finally {
            info.flags = flags
        }
    }

    private fun renderMatrix() {
        check(photos.isNotEmpty())
        photos.forEachIndexed { index, (operation, artwork) ->
            val page = photos.take(index).count { it.first == operation }
            val kind = pack.body(operation).kind
            check(kind in passageKinds || kind == "video.loop")
            check(PackArtwork.resolve(pack, operation, page, "Sender", "13.05")?.card == artwork.card)
            System.out.appendLine("slot=$index page=$page kind=$kind")
        }
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            for (missing in listOf(false, true)) {
                photoPairs(tall, missing)
                passage("media-note-$missing", tall) { sampleVoice(false, true, missing, voice) }
            }
            passage("media-document", tall) {
                Column {
                    docCardView(document)
                    documentPanel(document)
                }
            }
            album(tall)
        }
        passage("media-voice", small) { sampleVoice(false, true, false, voice) }
        album(small)
        briefRows.forEach { (key, row) ->
            if (row == null) {
                System.out.appendLine("conflicting canvas $key")
                failures.add(AssertionError("Conflicting canvas measurements for $key"))
            } else {
                System.out.appendLine("brief $key $row")
            }
        }
        // One JUnit method must produce one verdict, even when several frames differ.
        if (failures.isNotEmpty()) {
            val error = AssertionError("Media assertions failed: ${failures.size}")
            failures.forEach(error::addSuppressed)
            throw error
        }
        check(briefRows.size == 2 * measuredSlots.size)
    }

    private fun photoPairs(
        config: ShotConfig,
        missing: Boolean,
    ) {
        photos.chunked(2).forEachIndexed { index, group ->
            passage("media-passage-$index-$missing", config) {
                Column(verticalArrangement = Arrangement.spacedBy(MediaTokens.gap)) {
                    group.forEachIndexed { offset, (operation, image) ->
                        val slot = index * 2 + offset
                        if (missing && slot in measuredSlots) {
                            CompositionLocalProvider(briefCanvas(slot, config.dark)) { photo(operation, image, true) }
                        } else {
                            photo(operation, image, missing)
                        }
                    }
                }
            }
        }
    }

    private fun briefCanvas(
        slot: Int,
        dark: Boolean,
    ) = LocalBriefCanvas provides { bounds, visible, ellipsis ->
        val ranges = visible.joinToString(",") { "${it.first}-${it.last + 1}" }
        briefRows.recordCanvas(
            "slot=$slot dark=$dark",
            "left=${bounds.left} top=${bounds.top} width=${bounds.width} height=${bounds.height} " +
                "lines=${visible.size} visible=$ranges ellipsis=$ellipsis",
        )
    }

    private fun album(config: ShotConfig) {
        passage("media-album", config) { albumGrid(6, {}) { cornerImage(it % 2 == 0) } }
    }

    private fun passage(
        name: String,
        config: ShotConfig,
        content: @Composable () -> Unit,
    ) {
        val screen = LiveScenes(config.dark, config.widthDp)
        val frame = "$name width=${config.widthDp} dark=${config.dark}"
        try {
            Shot.capture(name, config) {
                StudioTheme(dark = config.dark, reduceMotion = true) {
                    mediaTheme {
                        screen.show(LiveScene.READY, passage = {
                            Box(
                                Modifier.fillMaxSize().padding(MediaTokens.inset),
                                contentAlignment = Alignment.BottomStart,
                            ) { content() }
                        })
                    }
                }
            }
            System.out.appendLine("frame=$frame failed=false")
        } catch (failure: AssertionError) {
            // Finish the matrix and propagate every original assertion to JUnit.
            failures.add(failure)
            System.out.appendLine("frame=$frame failed=true")
        }
    }

    @Composable
    private fun photo(
        operation: Int,
        image: PackArtwork,
        missing: Boolean,
    ) {
        val caption = pack.body(operation).caption.takeIf { it.isNotBlank() }
        val card = PhotoBubble(image.card.time, outgoing = false, caption = caption)
        val size = DpSize(240.dp, (240f / image.card.ratio).dp)
        photoBubbleView(card, size, PhotoActions({}, {})) {
            if (missing) image.draw() else cornerImage(alternate = operation % 2 == 0)
        }
    }
}
