package studio.apps.chat

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.query.mediaOrigin
import studio.engine.session.Intent
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PictureMetadata
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhoneImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AttachmentRestoreTest {
    private val fixture = MediaSessionFixture(mixedAlbum = true)
    private val scale = mutableFloatStateOf(NORMAL)
    private val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
    private val route =
        AppRoute(
            fixture.cast.threads
                .single()
                .host,
            fixture.thread,
        )

    @Test
    fun theSettledAlbumPageSurvivesLargerText() {
        val pack = album()
        fixture.playing(pack).use { time ->
            fixture.unlock(time)
            withAlbum(time, pack) { view ->
                view.openSecondPage()
                scale.floatValue = LARGE
                view.layoutChat()
                view.settleChat(SETTLE)
                assertOpenPage(BACK)
            }
        }
    }

    @Test
    fun recreationRestoresTheSettledAlbumPageWithoutAnotherTap() {
        val pack = album()
        fixture.playing(pack).use { time ->
            fixture.unlock(time)
            val saved = saveOpenAlbum(time, pack)
            scale.floatValue = LARGE
            withAlbum(time, pack, restore = saved) {
                assertOpenPage(BACK)
            }
        }
    }

    @Test
    fun restoringWithAnotherPackLeavesItsAuthorizedAlbumClosed() {
        val pack = album()
        val replacement = album('e')
        assertNotEquals(pack.header.contentHash, replacement.header.contentHash)
        assertEquals(pack.imageHash(BACK), replacement.imageHash(BACK))
        assertNotEquals(pack.imageHash(FRONT), replacement.imageHash(FRONT))
        fixture.playing(pack).use { time ->
            fixture.unlock(time)
            val saved = saveOpenAlbum(time, pack)
            fixture.playing(replacement).use { next ->
                fixture.unlock(next)
                assertEquals(time.director.state.value.playback, next.director.state.value.playback)
                assertEquals(time.photo().seq, next.photo().seq)
                assertClosedAlbumStillOpens(next, replacement, saved)
            }
        }
    }

    @Test
    fun restoringAfterAnotherPlaybackLeavesItsAuthorizedAlbumClosed() {
        val pack = album()
        fixture.playing(pack).use { time ->
            fixture.unlock(time)
            val playback = time.director.state.value.playback
            val photo = time.photo().seq
            val saved = saveOpenAlbum(time, pack)
            time.director.intent(Intent.StartEpisode(pack.header.episode))
            time.advanceUntilIdle()
            fixture.unlock(time)
            assertNotEquals(playback, time.director.state.value.playback)
            assertEquals(photo, time.photo().seq)
            assertClosedAlbumStillOpens(time, pack, saved)
        }
    }

    private fun assertClosedAlbumStillOpens(
        time: MediaSession,
        pack: EpisodePack,
        saved: Bundle,
    ) {
        withAlbum(time, pack, restore = saved) { view ->
            assertFalse(ShadowDialog.getLatestDialog()?.isShowing == true, "A stale viewer reopened")
            view.openPage(BACK)
            assertOpenPage(BACK)
        }
    }

    private fun saveOpenAlbum(
        time: MediaSession,
        pack: EpisodePack,
    ): Bundle =
        Bundle().also { saved ->
            withAlbum(time, pack, save = saved) { it.openSecondPage() }
        }

    private fun ComposeView.openSecondPage() {
        openPage(FRONT)
        assertOpenPage(FRONT)
        val pager = dialogNodes().single { it.config.contains(SemanticsActions.ScrollToIndex) }
        val move = assertNotNull(pager.config[SemanticsActions.ScrollToIndex].action)
        assertTrue(move(SECOND_PAGE))
        settleChat(SETTLE)
        assertOpenPage(BACK)
    }

    private fun withAlbum(
        time: MediaSession,
        pack: EpisodePack,
        restore: Bundle? = null,
        save: Bundle? = null,
        check: (ComposeView) -> Unit,
    ) {
        val session = time.director
        val current = session.state.value
        val item = time.photo()
        val origin = assertNotNull(session.mediaOrigin(fixture.thread, item))
        assertEquals(pack.header.contentHash, origin.contentHash)
        val chat = InstalledChat(session, fixture.title, pack, ReaderImages())
        chat.host.use { host ->
            val photos = assertNotNull(chat.services.media(host)).photos.pages(fixture.thread, item)
            assertEquals(listOf(FRONT, BACK), photos.map { it.id })
            assertTrue(photos.all { !it.placeholder && it.hash != null })
            withRestorableConversation(restore = restore, save = save, content = {
                CompositionLocalProvider(LocalDensity provides Density(NORMAL, scale.floatValue)) {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }
            }) { view ->
                if (restore != null) view.settleChat(SETTLE)
                check(view)
            }
        }
        assertEquals(current.committedInputs, session.state.value.committedInputs)
    }

    private fun MediaSession.photo() =
        director.state.value.view
            .items(fixture.context)
            .single()

    private fun ComposeView.openPage(id: String) {
        val photographed = mediaNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == id }
        val tile = generateSequence(photographed) { it.parent }.first { it.config.contains(SemanticsActions.OnClick) }
        assertTrue(tile.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleChat(SETTLE)
    }

    private fun assertOpenPage(id: String) {
        val photo = dialogNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) in setOf(FRONT, BACK) }
        assertEquals(listOf(PAGE_LABEL), photo.config[SemanticsProperties.ContentDescription])
        assertEquals(id, photo.config[SemanticsProperties.TestTag])
        val view = dialogView()
        val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(frame))
            assertEquals(pageColor(id).toArgb(), frame.getPixel(frame.width / HALF, frame.height / HALF))
        } finally {
            frame.recycle()
        }
    }

    private fun dialogNodes(): List<SemanticsNode> {
        val root = assertNotNull(dialogView().composeRoot())
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(false)
    }

    private fun dialogView(): View {
        val dialog = assertNotNull(ShadowDialog.getLatestDialog(), "The authorized album was not reopened")
        assertTrue(dialog.isShowing, "The authorized album was not reopened")
        return assertNotNull(dialog.window).decorView
    }

    private class ReaderImages : SessionPhotosTest.RecordingImages(speakLabel = true) {
        @Composable
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            val id = asset.ref.id
            super.Image(asset, sizePx, modifier.testTag(id).background(pageColor(id)), contentDescription)
        }
    }

    private fun View.composeRoot(): RootForTest? =
        when (this) {
            is RootForTest -> this
            is ViewGroup -> (FIRST_CHILD until childCount).firstNotNullOfOrNull { getChildAt(it).composeRoot() }
            else -> null
        }

    private fun EpisodePack.imageHash(id: String): String? = header.assetRefs.single { it.id == id }.hash

    private fun album(frontHashDigit: Char = 'a'): EpisodePack {
        val refs =
            fixture.pack.header.assetRefs.map {
                when (it.id) {
                    FRONT -> {
                        it.copy(
                            hash = frontHashDigit.toString().repeat(HASH_LENGTH),
                            picture = PictureMetadata(PAGE_LABEL, emptyList()),
                        )
                    }

                    BACK -> {
                        it.copy(
                            placeholder = false,
                            hash = BACK_HASH,
                            picture = PictureMetadata(PAGE_LABEL, emptyList()),
                        )
                    }

                    else -> {
                        it
                    }
                }
            }
        return fixture.pack.withAssets(false, refs).withHashes()
    }

    private companion object {
        const val FIRST_CHILD = 0
        const val HALF = 2
        const val PAGE_LABEL = "Album photo"
        const val FRONT = "real"
        const val BACK = "wide"
        const val NORMAL = 1f
        const val LARGE = 1.5f
        const val SETTLE = 24
        const val SECOND_PAGE = 1
        const val HASH_LENGTH = 64
        val BACK_HASH = 'd'.toString().repeat(HASH_LENGTH)

        fun pageColor(id: String): Color = if (id == FRONT) Color.Red else Color.Blue
    }
}
