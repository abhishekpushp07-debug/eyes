package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.ui.phone.cards.CardFeed
import studio.ui.phone.cards.CardMoment

internal class CardFeedTest {
    private val thread = OpContext.InThread(ThreadId("room"))
    private val series = CardId("set")
    private val sources = listOf(OpContext.InScene, thread, thread)
    private val result = world()

    private fun world(): World {
        val title = TitleId("demo")
        val api = EngineApi.CURRENT
        val player = ContactId("me")
        val group = ThreadDef(thread.id, "Test", ThreadKind.CHAT, "Test", AppId("chat"), listOf(player), true)
        val cast = Cast(listOf(Contact(player, "Me", kind = ContactKind.ME)), listOf(group))
        val manifest = TitleManifest(title, "Demo", ONE, api, seasons = emptyList())
        val catalog = CatalogEntry(title, "Demo", ONE, "", null, emptyList(), api)
        val book = TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
        val header = PackHeader(title, SeasonId("s1"), ONE, "Demo", StoryDate(YEAR, ONE, ONE), "", release = true)
        val program =
            listOf(
                Op.Enter(thread),
                award(ONE),
                Op.Enter(OpContext.InScene),
                award(TWO),
                award(THREE),
                Op.Lock("Done", true),
            )
        val episode = EpisodePack(header, program)
        return Vm.run(episode, World.start(book, episode)).world
    }

    private fun award(number: Int): Op.Sys {
        val fields = mapOf("series" to series.value, "n" to number.toString(), "text" to "Test")
        return Op.Sys(SysEvent("card", fields))
    }

    private fun frame(award: Int): SessionState {
        val all = RevealedWorld(result, result.seq)
        val count =
            sources
                .distinct()
                .flatMap(all::items)
                .filterIsInstance<Item.CardEarned>()
                .single { it.n == award }
                .seq
        return SessionState(
            RevealedWorld(result, count),
            DirectorState(revealed = count, focus = thread, locked = false),
            SessionStatus.PLAYING,
        )
    }

    @Test
    fun hiddenCardsStayOffShelfAndRestoredCardsNeverFlipAgain() {
        val first = frame(ONE)
        val last = frame(TWO)
        val feed = CardFeed(sources)
        val delivery = mutableListOf<CardMoment>()
        val blocked =
            listOf(
                first.copy(director = first.director.copy(mode = DirectorMode.PAUSED)),
                first.copy(director = first.director.copy(gate = Gate(WAIT, "Test"))),
                first.copy(view = last.view),
                last.copy(status = SessionStatus.CLOSED),
            )
        for (state in blocked) feed.update(state) { _, _ -> error("Early award") }
        assertEquals(emptyList<Int>(), feed.shelf(series).map { it.number })
        feed.update(first) { _, moment -> delivery.add(moment) }
        assertEquals(listOf(ONE), feed.shelf(series).map { it.number })
        val restored = CardFeed(sources, first.view)
        restored.update(first) { _, _ -> error("Replayed award") }
        restored.update(last.copy(status = SessionStatus.EPISODE_ENDED)) { _, moment -> delivery.add(moment) }
        assertEquals(listOf(CardMoment.FLIP, CardMoment.NOTICE), delivery)
        assertEquals(listOf(ONE, TWO), restored.shelf(series).map { it.number })
    }

    @Test
    fun coalescedUpdatesKeepStoryOrderAndConsumeEachAwardOnce() {
        val feed = CardFeed(sources)
        val latest = frame(TWO)
        val deliveries = mutableListOf<Pair<Int, CardMoment>>()
        feed.update(latest) { card, moment ->
            deliveries.add(card.number to moment)
            feed.update(latest) { _, _ -> error("Reentrant duplicate") }
        }
        assertEquals(listOf(ONE to CardMoment.FLIP, TWO to CardMoment.NOTICE), deliveries)
        feed.update(frame(ONE)) { _, _ -> error("Older snapshot") }
        feed.update(latest) { _, _ -> error("Duplicate after older snapshot") }
    }

    @Test
    fun publishingANewerBatchInsideTheFirstCallbackPreservesStoryOrder() {
        val feed = CardFeed(sources)
        val seen = mutableListOf<Int>()
        feed.update(frame(TWO)) { card, _ ->
            seen.add(card.number)
            if (card.number == ONE) {
                feed.update(frame(THREE)) { later, _ ->
                    assertEquals(THREE, later.number)
                    seen.add(later.number)
                }
            }
        }
        assertEquals(listOf(ONE, TWO, THREE), seen)
    }

    @Test
    fun callbackFailurePreservesUndeliveredCardsUntilAValidFrame() {
        val feed = CardFeed(sources)
        val current = frame(TWO)
        val seen = mutableListOf<Int>()
        assertThrows(IllegalStateException::class.java) {
            feed.update(current) { card, _ ->
                seen.add(card.number)
                error("Screen lost")
            }
        }
        assertEquals(listOf(ONE, TWO), feed.shelf(series).map { it.number })
        feed.update(current.copy(status = SessionStatus.CLOSED)) { _, _ -> error("Closed") }
        feed.update(frame(ONE)) { _, _ -> error("Stale") }
        feed.update(current) { card, _ -> seen.add(card.number) }
        feed.update(current) { _, _ -> error("Duplicate") }
        assertEquals(listOf(ONE, TWO), seen)
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val YEAR = 2028
        const val WAIT = 500L
    }
}
