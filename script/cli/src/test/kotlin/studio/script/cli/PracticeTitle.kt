package studio.script.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Hash
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals

/** The same title with another `title.pack`. */
internal fun TitleFolder.with(pack: TitlePack) = TitleFolder(pack, files + (TITLE_PACK to pack.encode()))

/** Every byte, and what stands inside a compressed pack: whatever somebody could read out of a build that he opened. */
internal fun TitleFolder.everything(): String =
    buildString {
        append(index().decodeToString()).append(pack.json())
        for ((path, bytes) in files) append(path).append(String(bytes, Charsets.ISO_8859_1))
        for (episode in EpisodeFile.all(this@everything)) append(episode.pack.json())
    }

/** The mini title with what it is too small to have: pictures, files, places, people and old messages of each episode. */
internal object PracticeTitle {
    const val FIRST = "s1/e01"
    const val SECOND = "s1/e02"
    private const val FIRST_NUMBER = 1
    private const val SECOND_NUMBER = 2
    private const val OLDER = 4

    /** Only the second episode says these. [released] must not hold one of them. */
    val later =
        listOf(
            "Renewal",
            "\"e2\"",
            "An old number calls from inside the locked library.",
            "cold-store",
            "The cold store",
            "vault-door",
            "late-copy",
            "back-room-log",
            "Night log",
            "Drawer nine",
            "Leave the key under the third step.",
            "A machine is feeding pages into the slot.",
            "Eight clicks",
        )

    val pictures: Map<String, ByteArray> =
        listOf("lobby-map", "door-stamp", "vault-door", "vault-door.depth", "wall-photo")
            .associateWith { "RIFF picture $it".encodeToByteArray() }

    val folder: TitleFolder by lazy(::build)

    fun digest(id: String): String = Hash.sha256(pictures.getValue(id)).hex

    fun compiled(): Path = Files.createTempDirectory("practice-").also { write(folder, it) }

    fun write(
        folder: TitleFolder,
        root: Path,
    ) = writeFiles(root, folder.files + (INDEX to folder.index()))

    private fun build(): TitleFolder {
        val out = Files.createTempDirectory("mini-")
        val sink = PrintStream(ByteArrayOutputStream())
        assertEquals(SUCCESS, runCli(arrayOf("compile", "mini", "--out", out.toString()), Fixtures.repoRoot(), sink))
        val mini = TitleFolder.read(out.resolve("mini"))
        val first = mini.episode(FIRST).with("card.extra", "picture" to "lobby-map", "back" to "door-stamp")
        val second =
            mini.episode(SECOND).with(
                "note.extra",
                "thread" to "back-room",
                "who" to "porter",
                "place" to "cold-store",
            )
        val pack = title(mini.pack)
        return TitleFolder(
            pack,
            mini.files +
                pictures.map { (_, bytes) -> ASSETS + Hash.sha256(bytes).hex to bytes } +
                mapOf(
                    TITLE_PACK to pack.encode(),
                    "$FIRST.pack" to PackCodec.V1.encode(first),
                    "$SECOND.pack" to
                        PackCodec.V1.encode(
                            second.with(
                                "card.extra",
                                "a" to "vault-door",
                                "b" to "door-stamp",
                                "c" to "late-copy",
                            ),
                        ),
                ),
        )
    }

    private fun title(mini: TitlePack): TitlePack {
        val porter = Contact(ContactId("porter"), "Mr Vane")
        val name = "Back room"
        val room =
            ThreadDef(ThreadId("back-room"), name, ThreadKind.ARCHIVE, name, AppId("chat"), listOf(porter.id), true)
        return mini.copy(
            cast = Cast(mini.cast.contacts + porter, mini.cast.threads + room),
            places = mini.places + ("cold-store" to "The cold store"),
            assets = pictures.keys.associateWith(::digest) + ("late-copy" to digest("lobby-map")),
            seeds = seeds(checkNotNull(mini.seeds)),
            files = files(),
        )
    }

    /** One message that only the second episode opens stands between the two of the mini title. */
    private fun seeds(mini: SeedHistory): SeedHistory {
        val (one, two) = mini.entries
        val between =
            SeedEntry(one.seq, ThreadId("back-room"), one.at, one.sender, "Leave the key under the third step.")
        val rows = listOf(one, between, two)
        val numbered = rows.mapIndexed { index, row -> row.copy(seq = index.toLong() - rows.size) }
        return SeedHistory(numbered, mapOf(ThreadId("back-room") to OLDER))
    }

    private fun files(): FileDirectory {
        val season = SeasonId("s1")
        val hidden = "Night log"
        val byPin = FileVisibility.Granted(PinId("P04"), season)
        val byLine = FileVisibility.AtAnchor(FileOrigin(season, SECOND_NUMBER), OLDER)
        return FileDirectory(
            listOf(FileFolder("desk", "Desk"), FileFolder("nine", "Drawer nine")),
            listOf(
                file("wall", "desk" to "Wall", FileContent.Image(AssetId("wall-photo")), FileVisibility.Always),
                file("back-room-log", "nine" to hidden, FileContent.Image(AssetId("vault-door")), byPin),
                file(
                    "back-room-log-two",
                    "nine" to hidden,
                    FileContent.Log("log", FileOrigin(season, FIRST_NUMBER)),
                    byLine,
                ),
            ),
        )
    }

    private fun file(
        id: String,
        place: Pair<String, String>,
        source: FileContent,
        from: FileVisibility,
    ) = FileDef(
        AssetId(id),
        FileDetails(place.first, place.second, checkNotNull(StoryDate.parse("1 Feb 2028").getOrNull())),
        source,
        from,
    )

    private fun TitleFolder.episode(slot: String): EpisodePack =
        checkNotNull(PackCodec.V1.decode(files.getValue("$slot.pack")).getOrNull())

    private fun EpisodePack.with(
        key: String,
        vararg fields: Pair<String, String>,
    ): EpisodePack {
        val row = JsonObject(fields.associate { (name, value) -> name to JsonPrimitive(value) })
        val more = fields.filter { it.first == "place" }.associate { PlaceId(it.second) to "The cold store" }
        return EpisodePack(
            header,
            ops,
            interactions,
            pages,
            pins,
            places + more,
            assets,
            direction = direction + (key to row),
            infoPages = infoPages,
        )
    }
}
