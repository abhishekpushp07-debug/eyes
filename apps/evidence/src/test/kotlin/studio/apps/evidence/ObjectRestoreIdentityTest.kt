package studio.apps.evidence

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardClue
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.LocalBoardClue
import studio.apps.evidence.objectviewer.ObjectEntry
import studio.apps.evidence.objectviewer.ObjectStill
import studio.apps.evidence.objectviewer.ObjectViewer
import studio.apps.evidence.objectviewer.resolveHeldObject
import studio.kernel.AssetId
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectRestoreIdentityTest {
    private val held = sampleInventory(SECOND).single().copy(player = false)
    private val scene = FakeScene3d()

    @Test
    fun sameGrantRestoresTheSecondPhotoAcrossResize() = recreate(null)

    @Test
    fun replacingTheStillUnderItsOldNameRequiresANewTap() = recreate("back")

    @Test
    fun replacingTheModelUnderItsOldNameRequiresANewTap() = recreate("box")

    private fun binding(changed: String?) =
        listOf("front", "back")
            .map { side ->
                ObjectStill(AssetId(side), ImageBitmap(SIDE, SIDE), PictureMetadata(side, emptyList()))
            }.let { photos ->
                val raw = boxPack(photos)
                val refs =
                    raw.header.assetRefs.map {
                        it.copy(hash = (if (it.id == changed) "b" else "a").repeat(HASH_LENGTH))
                    }
                val pack = raw.withAssets(false, refs).withHashes()
                val pixels = photos.associate { it.asset to it.image }
                assertNotNull(pack.resolveHeldObject(pack.pins.single().id, scene, pixels))
            }

    private fun secondPage(): List<String> {
        val clue = BoardClue(held) { ACTIVE }
        val entry = ObjectEntry(binding(null), clue)
        entry.open(false, SampleObject.FULL)
        val session = assertNotNull(entry.opening)
        session.photos.page(SECOND)
        entry.bind(session, null)
        val saved = assertNotNull(clue.save())
        assertEquals(SECOND.toString(), saved.last())
        entry.dispose()
        return saved
    }

    private fun recreate(changed: String?) {
        val saved = secondPage()
        val clue = assertNotNull(BoardClue.restore(saved, BoardState(listOf(held))) { ACTIVE })
        val pin = binding(changed)
        val anchors = EvidenceAnchors()
        withShell({
            CompositionLocalProvider(LocalBoardClue provides clue, LocalEvidenceAnchors provides anchors) {
                StudioTheme(reduceMotion = true) { ObjectViewer({ pin }, enabled = false) }
            }
        }) { view ->
            assertEquals(changed == null, anchors.viewing)
            if (changed == null) {
                view.resizeShell(NARROW, SHORT)
                assertTrue(anchors.viewing)
                assertEquals(saved, clue.save())
            } else {
                assertEquals(listOf(held.key), clue.save())
                assertTrue(view.boardAction("Stills")())
                view.settleShell()
                assertTrue(anchors.viewing)
                assertEquals(FIRST.toString(), clue.save()?.last())
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val ACTIVE = "active"
        const val SIDE = 32
        const val HASH_LENGTH = 64
        const val NARROW = 360
        const val SHORT = 640
    }
}
