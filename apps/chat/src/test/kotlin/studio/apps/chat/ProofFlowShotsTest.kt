package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.mediaSender
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProofFlowShotsTest {
    private val plan = ProofPacks()

    @Test
    fun swipeAttachAndCommit() {
        for (dark in listOf(false, true)) {
            replay(ShotConfig.PhoneTall.copy(dark = dark))
            replay(ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT), compact = true)
        }
    }

    @Test
    fun patienceAfterAnUnlistedPlayerBookmark() {
        for (dark in listOf(false, true)) replay(ShotConfig.PhoneTall.copy(dark = dark), personal = true)
    }

    @Test
    fun theAcceptedQuoteTravelsOnlyInNormalMotion() {
        for (reduced in listOf(false, true)) replay(ShotConfig.PhoneTall, checkMotion = reduced)
    }

    @Test
    fun readingTheExactAnchorNeverAttachesOrSends() {
        replay(ShotConfig.PhoneTall, quoteScale = ShotConfig.PhoneTall.fontScale)
        replay(ShotConfig.PhoneSmall, quoteScale = ShotConfig.LARGE_FONT)
        replay(ShotConfig.PhoneTall, quoteScale = DOUBLE_TEXT)
    }

    private fun replay(
        config: ShotConfig,
        compact: Boolean = false,
        personal: Boolean = false,
        checkMotion: Boolean? = null,
        quoteScale: Float? = null,
    ) {
        ExchangeSlot(plan.title, plan.episode).use { slot ->
            val session = slot.open()
            val time = slot.timer
            slot.replayTo(session, plan.episode, Presentation.PROOF)
            val prompt = assertNotNull(session.state.value.interaction)
            val anchor = assertNotNull(prompt.anchor)
            val context = OpContext.InThread(anchor.thread)
            val line =
                session.state.value.view
                    .items(context)
                    .single { it.seq == anchor.seq } as Item.Bubble
            if (personal) {
                session.intent(Intent.Play(Input.SavePin(anchor.thread, line.seq)))
                time.settle(session)
            }
            session.intent(Intent.Focus(context))
            session.intent(Intent.SetPace(Pace.NORMAL))
            time.advanceUntilIdle()
            val proof = ProofShotPicker(plan.episode, session.selectors)
            val graph = InstalledChat(session, plan.title, plan.episode, tools = ChatTools(proof = proof))
            val action = if (personal) playerPin(graph, line) else heldCard(prompt.index)
            val mounted = MountedProof(slot, session, graph, config, action)
            mounted.capture(compact, personal, checkMotion, quoteScale)
            graph.host.close()
            slot.release(session)
        }
    }

    private fun heldCard(index: Int): Card {
        val answer =
            plan.episode.interactions[index]
                .options
                .first { it.result == ChoiceResult.RIGHT }
        val pin = plan.episode.pins.first { it.id in answer.pins }
        return Card(pin.id, pin.title)
    }

    private fun playerPin(
        graph: InstalledChat,
        line: Item.Bubble,
    ): Card {
        val label = graph.host.lex.text(LexKeys.EVIDENCE_MINE)
        return Card(null, "$label ${line.seq}")
    }

    private data class Card(
        val held: PinId?,
        val title: String,
    )

    private inner class MountedProof(
        val slot: ExchangeSlot,
        val session: TitleSession,
        val graph: InstalledChat,
        val config: ShotConfig,
        val card: Card,
    ) {
        val time = slot.timer
        val question = assertNotNull(session.state.value.interaction)
        val anchor = assertNotNull(question.anchor)
        val rows =
            session.state.value.view
                .items(OpContext.InThread(anchor.thread))
        val after = rows.last().seq
        val thread =
            plan.title.cast.threads
                .single { it.id == anchor.thread }
        val app =
            plan.title.manifest.apps
                .single { it.id == thread.host }
        val plugin = ChatPlugins.forTitle(plan.title).single { it.kind == app.kind }
        val route = AppRoute(app.id, thread.id)
        val replies = assertNotNull(graph.host.chatPlayback()).submitted
        val before = session.state.value.committedInputs
        val pictures = linkedMapOf<String, Bitmap>()

        private fun viewport(quoteScale: Float?) =
            ChatViewport(
                config.widthDp,
                config.heightDp,
                quoteScale ?: config.fontScale,
            )

        fun capture(
            compact: Boolean,
            personal: Boolean,
            checkMotion: Boolean?,
            quoteScale: Float?,
        ) {
            try {
                withConversation(viewport(quoteScale), {
                    CompositionLocalProvider(LocalStudioLexicon provides graph.host.lex) {
                        StudioTheme(dark = config.dark, reduceMotion = checkMotion ?: true) {
                            plugin.Screen(route, graph.host)
                        }
                    }
                }) { view ->
                    time.advanceUntilIdle()
                    view.layoutChat()
                    if (quoteScale != null) return@withConversation view.readQuote()
                    view.openPicker()
                    if (checkMotion != null) return@withConversation view.inspectFlight(checkMotion)
                    if (!personal) pictures["proof-picker"] = view.captureChat()
                    if (compact) return@withConversation
                    view.selectCard()
                    if (!personal) pictures["proof-composer"] = view.captureChat()
                    view.send()
                    if (!personal) pictures["proof-sent"] = view.captureChat()
                    time.settle(session)
                    view.layoutChat()
                    view.layoutChat()
                    val key = if (personal) "proof-patience" else "proof-episode-reply"
                    view.checkResponse(personal)
                    pictures[key] = view.captureChat()
                    assertSent()
                }
                for ((name, image) in pictures) {
                    val bitmap = image.asImageBitmap()
                    Shot.capture(name, config) { Image(bitmap, null, Modifier.fillMaxSize()) }
                }
            } finally {
                pictures.values.forEach(Bitmap::recycle)
            }
        }

        /** Advance only the display clock. Keep the following story beat out of the viewport. */
        private fun ComposeView.inspectFlight(reduced: Boolean) {
            selectCard()
            val positions = mutableListOf<Float>()
            repeat(DISPLAY_FRAMES) {
                settleChat(ONE_FRAME)
                val top = cardTop()
                if (top != null && !replies[anchor.thread, after].isNullOrEmpty()) positions.add(top)
                time.advance(NOW)
            }
            assertSent()
            assertTrue(positions.size >= MINIMUM_SAMPLES)
            assertEquals(SINGLE_CARD, positions.takeLast(SETTLED_FRAMES).distinct().size)
            val steps = positions.distinct().size
            if (reduced) assertEquals(SINGLE_CARD, steps) else assertTrue(steps >= MOVING_STEPS, "Motion: $positions")
        }

        private fun ComposeView.cardTop(): Float? {
            val cardNode =
                chatNodes().firstOrNull { node ->
                    val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    !node.boundsInRoot.isEmpty && texts.any { it.text == card.title }
                }
            return cardNode?.boundsInRoot?.top
        }

        private fun ComposeView.checkResponse(personal: Boolean) {
            assertEquals(SINGLE_CARD, visibleLabels().count { it == card.title })
            val feedback = graph.cues.filter { it in setOf("ui.right", "confirm", "reject") }
            assertEquals(if (personal) listOf("reject") else listOf("ui.right", "confirm"), feedback)
        }

        private fun ComposeView.readQuote() {
            val line = rows.single { it.seq == anchor.seq } as Item.Bubble
            val words = (line.body as Body.Text).text
            val sender =
                assertNotNull(
                    graph.host.title.cast
                        .mediaSender(anchor.thread, line.from),
                )
            val speech = graph.host.lex.text(LexKeys.LIVE_ANNOUNCE, "sender" to sender, "body" to words)
            checkPickerQuote(words, graph.host.lex.text(LexKeys.EVIDENCE_ATTACH), speech)
            assertEquals(before, session.state.value.committedInputs)
            assertTrue(replies[anchor.thread, after].isNullOrEmpty())
        }

        private fun ComposeView.openPicker() {
            val label = graph.host.lex.text(LexKeys.EVIDENCE_ATTACH)
            val targets = chatNodes().filter { !it.boundsInRoot.isEmpty }.sortedByDescending { it.boundsInRoot.bottom }
            val action = targets.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            assertTrue(action.first { it.label == label }.action())
            layoutChat()
            layoutChat()
            assertTrue(visibleLabels().any { card.title in it }, "Selected card missing in the active picker")
        }

        private fun ComposeView.selectCard() {
            val tile = chatNodes().single { card.title in it.chatLabel().orEmpty() && !it.boundsInRoot.isEmpty }
            assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action)())
            layoutChat()
            assertEquals(before, session.state.value.committedInputs)
            assertTrue(replies[anchor.thread, after].isNullOrEmpty())
            assertTrue(visibleLabels().any { card.title in it }, "Attached card missing from the composer")
        }

        private fun ComposeView.send() {
            layoutChat()
            time.advance(NOW)
            layoutChat()
            assertSent()
            assertTrue(visibleLabels().any { card.title in it }, "Accepted card missing from the timeline")
        }

        private fun assertSent() {
            val reply = assertNotNull(replies[anchor.thread, after]).single()
            assertEquals(anchor.seq, reply.anchor)
            val committed = slot.committed(session)
            assertEquals(before.inc(), committed.size)
            val input = committed.last() as Input.Present
            assertEquals(input.pin.value, reply.pin)
            if (card.held != null) assertEquals(card.held, input.pin)
        }
    }

    private companion object {
        const val DOUBLE_TEXT = 2f
        const val NOW = 0L
        const val SINGLE_CARD = 1
        const val ONE_FRAME = 1
        const val DISPLAY_FRAMES = 36
        const val MINIMUM_SAMPLES = 12
        const val SETTLED_FRAMES = 4
        const val MOVING_STEPS = 3
    }
}
