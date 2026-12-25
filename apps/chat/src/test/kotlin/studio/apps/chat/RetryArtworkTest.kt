package studio.apps.chat

import studio.apps.chat.media.ArtworkKey
import studio.apps.chat.media.RevealedArtwork
import studio.apps.chat.media.SessionArtwork
import studio.engine.director.Pace
import studio.engine.query.mediaOrigin
import studio.engine.session.Intent
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic instruction positions, options and pages.
class RetryArtworkTest {
    private val fixture = ArtworkEpisode()
    private val start = fixture.start
    private val photo =
        Op.Say(
            start.cast.contacts
                .first { it.id != start.player }
                .id,
            Body.Media("photo"),
        )
    private val wrong = Input.Choose(0, 0)
    private val correct = Input.Choose(0, 1)

    private fun episode(
        mode: Resolution,
        correctReply: List<Op> = emptyList(),
        afterPhoto: List<Op> = emptyList(),
    ): EpisodePack {
        val enter = Op.Enter(OpContext.InThread(fixture.thread))
        val options =
            listOf(
                OptionDef("Retry", result = ChoiceResult.WRONG, outcome = listOf(photo)),
                OptionDef("Continue", result = ChoiceResult.RIGHT, outcome = correctReply),
            )
        val ask = InteractionDef(Presentation.CARD, null, mode, "Choose", null, options)
        val ops = listOf(enter, Op.Ask(0), photo) + afterPhoto + Op.Lock("Finish", true)
        val image = AssetRef("main", "image", true, brief = "Synthetic cue", op = 2)
        val packed = EpisodePack(fixture.pack.header, ops, listOf(ask)).withAssets(false, listOf(image))
        val key = start.episode
        val expected = PackExpectation(key.title, key.season, key.episode, start.cast)
        return assertNotNull(PackReader.read(PackCodec.V1.encode(packed), expected).getOrNull())
    }

    private fun Step.photos(): List<Emit.ItemAdded> =
        emits.filterIsInstance<Emit.ItemAdded>().filter { (it.item as? Item.Bubble)?.body is Body.Media }

    private fun Emit.ItemAdded.key() = ArtworkKey(start.episode, fixture.thread, item)

    @Test
    fun aWrongReplyCannotAcquireTheMainPhotoWhileTheChoiceRemainsOpen() {
        val pack = episode(Resolution.RETRY)
        val opened = Vm.run(pack, start)
        val retry = assertNotNull(Vm.apply(pack, opened.world, wrong).getOrNull())
        assertEquals(Block.NeedsChoice(0), retry.block)
        val reply = retry.photos().single()
        assertNull(reply.mediaOrigin)
        val attempted = setOf(reply.key())
        assertNull(RevealedArtwork(pack, retry.world, attempted).resolve(reply, 0))
        assertNull(Vm.apply(pack, retry.world, wrong).getOrNull())
        val accepted = assertNotNull(Vm.apply(pack, retry.world, correct).getOrNull())
        assertEquals(Block.Ended, accepted.block)
        val main = accepted.photos().single()
        assertEquals(2, main.mediaOrigin?.operation)
        val hidden = RevealedArtwork(pack, accepted.world, attempted)
        assertNull(hidden.resolve(main, 0))
        val visible = RevealedArtwork(pack, accepted.world, attempted + main.key())
        assertNull(visible.resolve(reply, 0))
        assertEquals("main", visible.resolve(main, 0)?.card?.assetId)
    }

    @Test
    fun rewindingAndCorrectingDirectlyCanReuseAReplySequence() {
        val pack = episode(Resolution.RETRY)
        val failed = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, Journal().append(wrong)))
        val previous = failed.step.photos().single()
        val direct = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, Journal().append(correct)))
        val main = direct.step.photos().single()
        assertEquals(previous.item, main.item)
        assertNotEquals(previous.key(), main.key())
        val stale = RevealedArtwork(pack, direct.step.world, setOf(previous.key()))
        assertNull(stale.resolve(main, 0))
        assertNull(previous.mediaOrigin)
        assertEquals(2, main.mediaOrigin?.operation)
        val reset = RevealedArtwork(pack, direct.step.world, emptySet())
        assertNull(reset.resolve(main, 0))
        val fresh = RevealedArtwork(pack, direct.step.world, setOf(main.key()))
        assertNull(fresh.resolve(previous, 0))
        assertNotNull(fresh.resolve(main, 0))
    }

    @Test
    fun installedArtworkKeepsTheRetryReplyUnillustratedWhenTheMainPhotoArrives() {
        val pack = episode(Resolution.RETRY, afterPhoto = listOf(Op.Say(start.player, Body.Text("Continue"))))
        val context = OpContext.InThread(fixture.thread)
        MediaSessionFixture().playing(pack).use { time ->
            val session = time.director
            val artwork = SessionArtwork(session, pack, start.cast)
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            assertTrue(
                session.state.value.view
                    .items(context)
                    .isEmpty(),
            )

            session.intent(Intent.Play(wrong))
            time.advanceUntilIdle()
            val wrongReply =
                session.state.value.view
                    .items(context)
                    .filterIsInstance<Item.Bubble>()
                    .single()
            assertNull(artwork.resolve(fixture.thread, wrongReply, 0))

            session.intent(Intent.Play(correct))
            time.advanceUntilIdle()
            val (retainedReply, main) =
                session.state.value.view
                    .items(context)
                    .filterIsInstance<Item.Bubble>()
            assertSame(wrongReply, retainedReply)
            assertNull(artwork.resolve(fixture.thread, retainedReply, 0))
            assertEquals(2, session.mediaOrigin(fixture.thread, main)?.operation)
            assertEquals("main", artwork.resolve(fixture.thread, main, 0)?.card?.assetId)
        }
    }

    @Test
    fun aCommittedReplyAndFollowingPhotoShareAStepButOnlyTheMainHasAnAddress() {
        val pack = episode(Resolution.COMMIT, listOf(photo))
        val opened = Vm.run(pack, start)
        val result = assertNotNull(Vm.apply(pack, opened.world, correct).getOrNull())
        val emitted = result.emits.filterIsInstance<Emit.ItemAdded>()
        assertTrue(start.showActions)
        assertEquals(3, emitted.size)
        assertIs<Item.PlayerAction>(emitted.first().item)
        val (reply, main) = result.photos()
        assertNull(reply.mediaOrigin)
        assertEquals(2, main.mediaOrigin?.operation)
        val visible = RevealedArtwork(pack, result.world, setOf(reply.key(), main.key()))
        assertNull(visible.resolve(reply, 0))
        assertEquals("main", visible.resolve(main, 0)?.card?.assetId)
    }
}
