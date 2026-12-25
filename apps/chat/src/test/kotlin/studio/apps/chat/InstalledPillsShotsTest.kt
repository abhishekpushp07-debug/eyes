package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillKind
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.eventRow
import studio.engine.world.Item
import studio.script.model.ir.SysEvent
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InstalledPillsShotsTest {
    private val samples =
        mapOf(
            PillKind.MEMBERSHIP to "{actor} joined the group",
            PillKind.DELETED to "This message was deleted",
            PillKind.THIRD_PARTY_MEDIA to "{actor} shared a photo",
            PillKind.DELAYED to "Message received late",
            PillKind.CALL to "Missed call from {actor}",
            PillKind.REMINDER to "Reminder at 09:15",
            PillKind.RIDE to "Your driver has arrived",
            PillKind.LEDGER_OPEN to "Ledger opened",
            PillKind.LEDGER_SYNC to "Ledger synced",
            PillKind.PERMISSION to "Access requested",
            PillKind.RECORDER_ON to "Recording started",
            PillKind.RECORDER_OFF to "Recording stopped",
            PillKind.NOTICE to "New notification",
            PillKind.CARD to "Contact card saved",
            PillKind.PRIVATE_MESSAGE to "{actor} sent a private message",
        )

    @Test
    fun everyRegisteredKindAndRawFallbackUseTheConversationPill() {
        assertEquals(PillKind.entries.toSet(), samples.keys)
        val fixture = MediaSessionFixture()
        val words = samples.mapKeys { "chat.event.${it.key.wire}" }
        val title = fixture.title.copy(lexicon = fixture.title.lexicon + words)
        val raw = "Delivery window changed"
        val expected = samples.values.map { it.replace("{actor}", "Jo") } + raw
        val custom = SysEvent("custom", mapOf("text" to raw))
        val events = samples.keys.map { SysEvent(it.wire, mapOf("actor" to "Jo")) } + custom
        val rows = events.mapIndexed { index, event -> Item.Pill(index.inc(), null, event) }
        fixture.playing().use { time ->
            fixture.unlock(time)
            InstalledChat(time.director, title, fixture.pack).host.use { host ->
                val registry = PillRegistry.standard(host.lex)
                for (dark in listOf(false, true)) {
                    val config = ShotConfig.PhoneTall.copy(dark = dark)
                    val content: @Composable () -> Unit = {
                        StudioTheme(dark = dark, reduceMotion = true) {
                            Column(
                                Modifier.fillMaxSize().background(Studio.colors.surface1),
                                verticalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                for (row in rows) eventRow(row, host, registry, fixture.thread)
                            }
                        }
                    }
                    val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
                    withConversation(viewport, content) { view -> assertEquals(expected, view.chatTexts()) }
                    Shot.capture("timeline-pills", config, content)
                }
            }
        }
    }
}
