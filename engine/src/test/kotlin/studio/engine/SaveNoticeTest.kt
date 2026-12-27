package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.Playback
import studio.engine.director.Progress
import studio.engine.director.Sleeper
import studio.engine.director.restore
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.rebuild
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import studio.testkit.FakeWallClock
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class SaveNoticeTest {
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val peer = Contact(ContactId("peer"), "Peer")
    private val thread = ThreadDef(ThreadId("chat"), "Chat", ThreadKind.CHAT, "Chat", AppId("chat"))
    private val chat = OpContext.InThread(thread.id)
    private val cast = Cast(listOf(me, peer), listOf(thread))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val entry = CatalogEntry.from(manifest)
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", StoryDate(2026, 1, 1), "")
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(peer.id, Body.Text("First")),
            Op.Say(me.id, Body.Text("Send")),
            Op.Say(peer.id, Body.Text("Next")),
            Op.Say(peer.id, Body.Text("Later")),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(header, ops)

    @Test
    fun closingBookmarkRestoresOnlyTheNextWaitingPreview() {
        val next = Notice(chat, peer.id, "", NoticeKind.MESSAGE, 3)
        val notices = persistentListOf(next.copy(part = 1), next, next.copy(seq = 4))
        val current =
            CurrentEpisode(
                World.start(title, pack).episode,
                header.contentHash,
                header.structureHash,
                journal = Journal().append(Input.Send).append(Input.SavePin(chat.id, 1)),
                director = DirectorSnapshot(revealed = 2, completedEmits = 1, notices = notices),
            )
        val encoded = SaveCodec.encode(SaveFile(manifest.id, 1, current = current))
        val decoded = assertNotNull(SaveCodec.decode(encoded).getOrNull())
        assertEquals(persistentListOf(next), decoded.current?.director?.notices)
        val boot = assertNotNull(rebuild(title, pack, decoded, 0L).getOrNull())
        assertNull(boot.notice)
        assertEquals(Block.Ended, boot.step.block)
        val point = assertNotNull(boot.point)
        val playback =
            Playback(
                title,
                pack,
                FakeWallClock(),
                Sleeper { error("Unexpected wake") },
                point.restore(),
                autoSend = false,
                send = {},
                profile = manifest.pacing,
                progress = Progress(point),
            )
        playback.enqueue(boot.step)
        assertEquals(2, playback.current.revealed)
        assertEquals(listOf("Next"), playback.current.notices.map { it.preview })
        assertEquals(listOf(next.copy(preview = "Next")), point.notices)
    }

    @Test
    fun aStaleOccurrenceCannotDisplaceTheCurrentSlotOrDropEarlierPrompts() {
        val prompt = Notice(chat, null, "", NoticeKind.MESSAGE)
        val prior = Notice(chat, peer.id, "", NoticeKind.MESSAGE, 1)
        val latest = prior.copy(seq = 2)
        val laterPart = latest.copy(part = 2)
        val pending = prior.copy(seq = 3)
        val invalid = prior.copy(seq = Int.MAX_VALUE)
        val notices =
            persistentListOf(
                prior.copy(seq = -1),
                prior,
                invalid,
                prompt,
                latest,
                latest.copy(part = -1),
                laterPart,
                prior.copy(seq = 0),
                pending,
                prior.copy(seq = 4),
            )
        val point = DirectorSnapshot(revealed = 2, notices = notices)
        val key = World.start(title, pack).episode
        val episode = CurrentEpisode(key, "", "", seed = 12L, journal = Journal().append(Input.Send), director = point)
        val save = SaveFile(manifest.id, 1, current = episode, playSeconds = 45L)
        val backup = SaveCodec.encode(save.copy(current = null))
        val bytes = SaveCodec.encode(save)
        val slots = mutableMapOf(AtomicStore.MAIN to bytes.copyOf(), AtomicStore.BACKUP to backup.copyOf())
        val files = MemoryFileSpace(slots)
        val expected = point.copy(notices = persistentListOf(prior, prompt, latest, laterPart, pending))
        val loaded = assertNotNull(AtomicStore(files).load().getOrNull())
        assertEquals(save.copy(current = episode.copy(director = expected)), loaded)
        assertContentEquals(bytes, files.read(AtomicStore.MAIN))
        assertContentEquals(backup, files.read(AtomicStore.BACKUP))
        assertEquals(loaded, SaveCodec.decode(SaveCodec.encode(loaded)).getOrNull())
    }

    @Test
    fun anElapsedHoldExcludesOnlyTheNextNumberedNotice() {
        val prior = Notice(chat, peer.id, "", NoticeKind.MESSAGE, 1)
        val part = prior.copy(part = 1)
        val prompt = Notice(chat, null, "", NoticeKind.MESSAGE)
        val pending = prior.copy(seq = 3)
        val notices = persistentListOf(prior, part, prompt, pending)
        val earlier = persistentListOf(prior, part, prompt)
        val key = World.start(title, pack).episode
        for ((elapsed, expected) in listOf(750L to earlier, 0L to notices)) {
            val point = DirectorSnapshot(revealed = 2, notices = notices, elapsedHoldMs = elapsed, completedEmits = 1)
            val episode = CurrentEpisode(key, "", "", journal = Journal().append(Input.Send), director = point)
            val save = SaveFile(manifest.id, 1, current = episode)
            val decoded = assertNotNull(SaveCodec.decode(SaveCodec.encode(save)).getOrNull())
            assertEquals(point.copy(notices = expected), decoded.current?.director)
        }
    }

    @Test
    fun theLastRepresentableOccurrenceSurvivesAnExhaustedSequence() {
        val last = Notice(chat, peer.id, "", NoticeKind.MESSAGE, Int.MAX_VALUE)
        val key = World.start(title, pack).episode
        for (through in listOf(Int.MAX_VALUE.dec(), Int.MAX_VALUE)) {
            val point = DirectorSnapshot(revealed = through, notices = persistentListOf(last))
            val episode = CurrentEpisode(key, "", "", director = point)
            val save = SaveFile(manifest.id, 1, current = episode)
            assertEquals(save, SaveCodec.decode(SaveCodec.encode(save)).getOrNull())
        }
    }
}
