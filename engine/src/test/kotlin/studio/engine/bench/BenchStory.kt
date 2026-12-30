package studio.engine.bench

import studio.engine.EngineFixture
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundHour
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundTable

/** One chat that is played, a second one, a third with rows from before the story, one old chat inside a file, and one register. */
@Suppress("MagicNumber")
internal object BenchStory {
    val sender = Contact(ContactId("sender"), "A")
    val guest = Contact(ContactId("guest"), "C")
    val stranger = Contact(ContactId("stranger"), "D", kind = ContactKind.UNKNOWN_NUMBER)
    val chat = OpContext.InThread(ThreadId("chat"))
    val second = OpContext.InThread(ThreadId("second"))
    val oldChat = ThreadId("old")
    val known = ThreadId("known")
    val register = AssetId("register")
    val ticket = PinId("ticket")
    private val me = Contact(ContactId("self"), "B", kind = ContactKind.ME)
    private val threads =
        listOf(
            ThreadDef(chat.id, "A", ThreadKind.CHAT, "A", AppId("chat"), listOf(me.id, sender.id)),
            ThreadDef(second.id, "C", ThreadKind.CHAT, "C", AppId("chat"), listOf(me.id, guest.id)),
            ThreadDef(known, "D", ThreadKind.CHAT, "D", AppId("chat"), listOf(me.id, stranger.id), preexisting = true),
            ThreadDef(oldChat, "Old", ThreadKind.ARCHIVE, "Old", AppId("chat")),
        )
    private val date = StoryDate(2024, 1, 1)
    private val manifest =
        TitleManifest(TitleId("sample"), "A", 1, 1, seasons = listOf(SeasonDef(SeasonId("s"), "S", emptyList())))
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", date, "")

    fun voice(
        note: String,
        from: Contact = sender,
    ) = Op.Say(from.id, Body.Media("voice", seconds = 10, transcript = "It rang", assets = listOf(AssetId(note))))

    fun text(words: String) = Op.Say(sender.id, Body.Text(words))

    fun bench(note: String) =
        SoundBench(
            AssetId(note),
            AssetId("$note-layers"),
            10_000,
            listOf(SoundLayer(LayerKind.VOICE, 0, 0, AssetId("$note-voice"))),
            emptyList(),
        )

    fun hour(
        id: String,
        source: Target,
    ) = SoundHour(id, "The $id", StoryClock(972), source)

    /** The register is shown with the operation at [registerAt], the old chat with the pin [ticket]. */
    fun title(registerAt: Int): TitlePack {
        val origin = FileOrigin(header.season, 1)
        val details = FileDetails("box", "Notes", date)
        val files =
            listOf(
                FileDef(
                    register,
                    details,
                    FileContent.Log("desk", origin),
                    FileVisibility.AtAnchor(origin, registerAt),
                ),
                FileDef(
                    AssetId("old"),
                    details,
                    FileContent.OldChat(oldChat),
                    FileVisibility.Granted(ticket, header.season),
                ),
            )
        val before = StoryInstant(date, StoryClock(0))
        val rows =
            listOf(
                SeedEntry(-2, known, before, stranger.id, "The siren is at noon"),
                SeedEntry(-1, oldChat, before, sender.id, "The gong is at twelve past four"),
            )
        return TitlePack(
            manifest,
            Cast(listOf(me, sender, guest, stranger), threads),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            seeds = SeedHistory(rows),
            files = FileDirectory(listOf(FileFolder("box", "Box")), files),
        )
    }

    fun pack(
        ops: List<Op>,
        questions: List<InteractionDef>,
        sound: SoundTable,
    ): EpisodePack =
        EpisodePack(
            header,
            listOf(Op.Enter(chat)) + ops + Op.Lock("End", true),
            questions,
            pins = listOf(PinDef(ticket, "Ticket", "")),
            direction = mapOf(SoundTable.TABLE.name to SoundTable.TABLE.encode(sound)),
        ).withHashes()

    fun story(
        ops: List<Op>,
        questions: List<InteractionDef>,
        sound: SoundTable,
        registerAt: Int = 1,
    ): EngineFixture = title(registerAt) to pack(ops, questions, sound)
}
