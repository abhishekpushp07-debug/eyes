package studio.engine.vm

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.*
import studio.kernel.WallClock
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.*
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack

class PlaybackTest {
    private var now = 0L
    private val clock = object : WallClock {
        override fun monotonicMs() = now
        override fun epochMs() = now
    }
    private val card = Op.Sys(SysEvent("card", mapOf("series" to "a", "n" to "1")))
    private val pack = PackCodec.V1.run {
        decode(encode(episode(listOf(Op.Hold(1), card), Op.Hold(9), Op.Lock("", true)))).getOrNull()!!
    }
    private val manifest = TitleManifest(header.title, "test", 1, 1, seasons = emptyList())
    private val title = TitlePack.decode(TitlePack(manifest, start.cast, emptyMap(), CatalogEntry.from(manifest),
        emptyMap(), emptyMap(), false).encode()).getOrNull()!!
    private val step = choose(pack)
    private val saved = DirectorSnapshot(locked = false, revealed = 2, completedEmits = 4, pace = Pace.INSTANT)
    private fun player(snapshot: DirectorSnapshot) =
        Playback(title, pack, clock, Sleeper { error("unexpected delay") }, snapshot.restore(), false, {},
            manifest.pacing, Progress(snapshot))

    private val source = Journal().append(Input.Choose(0, 0))
    private val locks = mapOf(OutcomePoint(0, 0, 1, 1) to 125L)
    private val stage = OutcomeStage(source, locks)

    @Test fun boundaryBeforeSuffix() = runBlocking {
        val live = player(saved)
        live.enqueue(step, stage)
        val mailbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        live.pump(this, mailbox)
        assertEquals(4, live.capture().completedEmits)
        assertTrue(live.current.locked)
        assertTrue(live.current.notices.isEmpty())
        assertNull(live.current.ending)
        val token = checkNotNull(live.opening)
        assertTrue(live.stageDark(token))
        now = 124
        assertFalse(live.stageWake(token))
        live.pump(this, mailbox)
        assertNull(live.current.ending)
        now++
        assertTrue(live.stageWake(token))
        live.pump(this, mailbox)
        // ENDED halts the director before its own completion marker.
        assertEquals(5, live.capture().completedEmits)
        assertNotNull(live.current.ending)
        assertEquals(DirectorMode.ENDED, live.current.mode)
        assertNull(live.capture().outcomeWake)
    }

    @Test fun checkpointBeforeDrainRetainsAcceptedSourceAcrossBookmarks() = runBlocking {
        val live = player(saved)
        live.enqueue(step, stage)
        val mailbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
        live.pump(this, mailbox)
        val token = checkNotNull(live.opening)
        assertTrue(live.stageDark(token))
        now = 125
        assertTrue(live.stageWake(token))
        val accepted = live.capture()
        assertEquals(1, accepted.outcomeWake?.journalPosition)
        val thread = studio.kernel.ThreadId("t")
        val journal = source.append(Input.SavePin(thread, 1)).append(Input.DropPin(thread, 1))
        val restored = player(accepted)
        assertEquals(accepted, restored.capture())
        restored.enqueue(step, OutcomeStage(journal, locks))
        assertEquals(accepted, restored.capture())
        val again = player(restored.capture())
        again.enqueue(step, OutcomeStage(journal, locks))
        again.pump(this, mailbox)
        assertNull(again.opening)
        assertEquals(DirectorMode.ENDED, again.current.mode)
        assertNull(again.capture().outcomeWake)
    }

    @Test fun ordinaryPlaybackStillDrainsWithoutStaging() = runBlocking {
        val live = player(saved)
        live.enqueue(step)
        live.pump(this, Channel(Channel.UNLIMITED))
        assertEquals(5, live.capture().completedEmits)
        assertEquals(DirectorMode.ENDED, live.current.mode)
        assertNull(live.opening)
    }
}
