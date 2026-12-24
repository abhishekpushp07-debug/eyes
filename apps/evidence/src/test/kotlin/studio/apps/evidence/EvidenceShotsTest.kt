package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.PinDetail
import studio.apps.evidence.detail.PinDetailView
import studio.kernel.Lexicon
import studio.script.model.ir.Op
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

/** Chat and card captures live beside their own surfaces. Only this test reads the full fixture inventory. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EvidenceShotsTest {
    @Test
    fun firstEpisodeInventoryAndDetailInBothThemes() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
        val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e01.pack")).getOrNull())
        val words = Lexicon(title.lexicon)
        val episode = pack.header.name
        // The pack also carries definitions from other episodes. A definition alone is not a grant.
        val pins =
            pack.ops.filterIsInstance<Op.Grant>().map { grant ->
                val pin = pack.pins.single { it.id == grant.pin }
                val source = PinSource(pin.id.value, episode, null, episode)
                HeldPin(pin.id.value, pin.title, pin.description, source, false)
            }
        val board = BoardState(pins)
        assertEquals(COUNT, board.newest.size)
        val detail = PinDetail(board.newest.first(), episode, emptyList(), null)
        val actions = DetailActions(back = {}, showSource = {})
        for (dark in listOf(false, true)) {
            val config = ShotConfig.PhoneTall.copy(dark = dark)
            Shot.capture("evidence-board", config) {
                StudioTheme(dark = dark) {
                    CompositionLocalProvider(LocalStudioLexicon provides words) { BoardContent(board) }
                }
            }
            Shot.capture("evidence-detail", config) {
                StudioTheme(dark = dark) {
                    CompositionLocalProvider(LocalStudioLexicon provides words) {
                        Box(
                            Modifier.fillMaxSize().background(Studio.colors.surface0),
                        ) { PinDetailView(detail, actions) }
                    }
                }
            }
        }
    }

    private companion object {
        const val COUNT = 6
    }
}
