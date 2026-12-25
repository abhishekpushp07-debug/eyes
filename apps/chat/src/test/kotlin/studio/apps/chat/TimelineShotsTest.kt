package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every frame comes from the installed chat route. Mini cases vary only the script and the player's actions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class TimelineShotsTest {
    private enum class Scene {
        RUN,
        EVENTS,
        NARRATION,
        DELETED,
        FORWARDED,
        EMOJI,
        TYPING,
        UNREAD,
        NEW_MESSAGES,
        SELECTED,
    }

    private val source = MediaSessionFixture()
    private val player =
        source.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val sender =
        source.cast.contacts
            .single { it.kind == ContactKind.PERSON }
            .id
    private val stamp = StoryInstant(source.pack.header.date, StoryClock(MORNING))
    private val lines = listOf("Ready?", "Yes, in a moment.", "See you soon.", "Here.", "Thanks.")

    // Keep the newest two arrivals below the fold while the menu holds the previous message.
    // FollowLatestTest covers the complementary case of a short thread that still fits.
    private val earlier =
        listOf(
            "I have the route for tomorrow. The usual entrance is closed for repairs.",
            "There is a gate around the corner beside the cafe.",
            "Turn left when you see the old clock and take the path past the bookshop.",
            "I checked with the desk. They will hold our tickets until ten.",
            "We can pick them up together. You only need to bring your pass.",
            "If the first bus is full, take the train. The station is a short walk.",
            "I am on my way now. Traffic is light on this side of town.",
            "The market has opened early. There are people everywhere.",
            "Found the new gate. Look for the blue sign over the stairs.",
            "I am by the last window on the right, just inside the entrance.",
        )
    private val words = ChatStrings(source.words)
    private val configs =
        listOf(
            ShotConfig.PhoneTall,
            ShotConfig.PhoneTall.copy(dark = true),
            ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT),
        )

    @Test
    fun verifyMiniConversations() {
        var count = NONE
        for (config in configs) {
            val scenes = if (config.fontScale > NORMAL) Scene.entries.take(SMALL) else Scene.entries
            for (scene in scenes) {
                capture(scene, config)
                count++
            }
        }
        assertEquals(MINI_FRAMES, count)
    }

    @Test
    fun verifyEpisodeConversations() {
        val episode = EpisodeShotHost()
        for (config in configs) {
            episode.capture("DIRECT", ThreadKind.CHAT, config)
            episode.capture("GROUP", ThreadKind.GROUP, config)
        }
    }

    private fun capture(
        scene: Scene,
        config: ShotConfig,
    ) {
        val pack = script(scene)
        val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
        lateinit var frame: Bitmap
        source.playing(pack).use { time ->
            val visit = TimelinePassage(source, time, pack)
            visit.prepare(scene)
            visit.mount(viewport, config.dark, reduced = true) { view, _ ->
                view.settleChat(SETTLE)
                view.layoutChat()
                view.inspect(scene, visit)
                frame = view.captureChat()
            }
        }
        frame.captureInstalled("timeline-${scene.name.lowercase()}", config)
    }

    private fun TimelinePassage.prepare(scene: Scene) {
        if (scene != Scene.TYPING && scene != Scene.NEW_MESSAGES) session.intent(Intent.SetPace(Pace.INSTANT))
        open()
        when (scene) {
            Scene.TYPING -> {
                reveal(TWO)
                until { fixture.context in it.director.typing }
            }

            Scene.NEW_MESSAGES -> {
                reveal(earlier.size + THREE)
            }

            else -> {
                until { it.director.ready != null }
                if (scene.hasReply()) {
                    session.intent(Intent.Play(Input.Send))
                    until { it.director.ready?.text == CONTINUE }
                }
            }
        }
        readThrough(if (scene == Scene.UNREAD) ONE else items.size)
    }

    private fun ComposeView.inspect(
        scene: Scene,
        visit: TimelinePassage,
    ) {
        when (scene) {
            Scene.SELECTED -> {
                selectMessage()
            }

            Scene.NEW_MESSAGES -> {
                showNew(visit)
            }

            Scene.UNREAD -> {
                assertTrue(words.divider(TWO) in chatTexts())
            }

            Scene.TYPING, Scene.NARRATION, Scene.DELETED, Scene.FORWARDED -> {
                val label = scene.label()
                assertTrue(visibleLabels().any { label in it }, "Missing ${scene.name} label")
            }

            Scene.EMOJI -> {
                messageNode(EMOJI)
            }

            Scene.EVENTS -> {
                assertTrue(visit.items.size > THREE)
            }

            Scene.RUN -> {
                lines.forEach { messageNode(it) }
            }
        }
    }

    private fun Scene.label(): String =
        when (this) {
            Scene.TYPING -> source.words.text(LexKeys.CHAT_TYPING)
            Scene.NARRATION -> NARRATION
            Scene.DELETED -> source.words.text(LexKeys.CHAT_DELETED)
            Scene.FORWARDED -> source.words.text(LexKeys.CHAT_FORWARDED)
            else -> error("No extra label in $name")
        }

    private fun ComposeView.selectMessage() {
        SemanticDriver(this).hold(lines[ONE])
        settleChat(SETTLE)
        layoutChat()
        assertTrue(source.words.text(LexKeys.LIVE_MENU_INFO) in visibleLabels())
    }

    private fun ComposeView.showNew(visit: TimelinePassage) {
        selectMessage()
        visit.reveal(earlier.size + lines.size)
        settleChat(SETTLE)
        TimelineFinger(this, Offset(width / TWO.toFloat(), SCRIM_Y)).lift()
        settleChat(SETTLE)
        layoutChat()
        val indicator = "↓ " + words.divider(TWO)
        assertTrue(indicator in chatTexts())
        assertTrue(timelineNode().boundsInRoot.bottom <= timelineText(indicator).boundsInRoot.top)
    }

    private fun Scene.hasReply() = this !in setOf(Scene.RUN, Scene.UNREAD, Scene.TYPING, Scene.NEW_MESSAGES)

    private fun script(scene: Scene): EpisodePack {
        val ops =
            buildList {
                add(Op.Enter(source.context))
                if (scene == Scene.NEW_MESSAGES) {
                    earlier.forEach { add(Op.Say(sender, Body.Text(it), stamp)) }
                }
                add(Op.Say(sender, Body.Text(lines.first()), stamp))
                addMiddle(scene)
                if (scene.hasReply()) {
                    add(Op.Say(player, Body.Text(lines[TWO]), stamp + TWO.toLong()))
                } else {
                    val end = if (scene == Scene.UNREAD) THREE else lines.size
                    for (i in TWO until end) add(Op.Say(sender, Body.Text(lines[i]), stamp + i.toLong()))
                }
                add(Op.Say(player, Body.Text(CONTINUE)))
                add(Op.Lock("Done", true))
            }
        return EpisodePack(source.pack.header, ops).withAssets(false, emptyList()).withHashes()
    }

    private fun MutableList<Op>.addMiddle(scene: Scene) {
        if (scene == Scene.DELETED) {
            add(Op.Sys(SysEvent("msg.deleted"), stamp))
            return
        }
        if (scene == Scene.EVENTS) {
            add(Op.Sys(SysEvent("reminder", mapOf("label" to "Break")), stamp))
            add(Op.Sys(SysEvent("call.missed"), stamp))
        }
        if (scene == Scene.NARRATION) add(Op.Narrate(listOf(NARRATION)))
        val body = Body.Text(if (scene == Scene.EMOJI) EMOJI else lines[ONE])
        add(Op.Say(sender, body, stamp + ONE.toLong(), SayMeta(forwarded = scene == Scene.FORWARDED)))
    }

    private companion object {
        const val MINI_FRAMES = 24
        const val SETTLE = 24
        const val MORNING = 540
        const val NORMAL = 1f
        const val SMALL = 4
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val SCRIM_Y = 140f
        const val EMOJI = "🙂🙂"
        const val CONTINUE = "Continue"
        const val NARRATION = "The room grows quiet."
    }
}
