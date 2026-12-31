@file:UseSerializers(AnyFile::class)

package studio.script.compiler

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.StoryToml
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.bind.assets
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.AssetRef
import studio.script.model.story.Shows
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.readLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** The module of the types keeps its own to itself. */
internal object AnyFile : KSerializer<AssetId> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.AssetId", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): AssetId = AssetId(decoder.decodeString())

    override fun serialize(
        encoder: Encoder,
        value: AssetId,
    ) = encoder.encodeString(value.value)
}

@Serializable
internal data class Scenes(
    val scene: List<Scene>,
)

@Serializable
internal data class Scene(
    @property:Shows("clip") val film: AssetId,
    @property:Shows("image") val stills: List<AssetId> = emptyList(),
    @property:Shows(Shows.PAPER) val about: AssetId? = null,
)

@Serializable
internal data class Careless(
    val scene: List<Unnamed>,
)

@Serializable
internal data class Unnamed(
    val wall: AssetId,
)

@Suppress("MagicNumber")
internal class StoryAssetsTest {
    @get:Rule val temporary = TemporaryFolder()

    private val scenes = WriterTable(StoryTable("scenes", Scenes.serializer()))
    private val frames = WriterTable(StoryTable("frames", Scenes.serializer()))
    private val tables = StoryTables(listOf(scenes), listOf(frames))
    private val rows = "\n[[scene]]\nfilm = \"door-cam\"\nstills = [\"yard\", \"yard\"]\nabout = \"receipt\"\n"

    private fun title(): Path {
        val root = temporary.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        check(mini.toFile().copyRecursively(root.toFile(), true))
        return root
    }

    private fun resolve(
        root: Path,
        release: Boolean,
    ): Outcome<List<AssetRef>> {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val assembled = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val tree = Binder.bind(source, assembled, tables)
        val season = checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)))
        return Placeholders
            .resolve(source, season, AssetManifest.collect(source, tables), release)
            .map { packs -> packs.first().header.assetRefs }
    }

    @Test
    fun aFileOnlyATableNamesGetsItsPlaceholderAndStopsARelease() {
        val root = title()
        val before = assertNotNull(resolve(root, false).getOrNull())
        val file = root.resolve("seasons/s1/e1.bind.toml")
        val start = file.readLines().size
        file.appendText(rows)

        val added = assertNotNull(resolve(root, false).getOrNull()) - before.toSet()
        assertEquals(listOf("door-cam" to "clip", "yard" to "image"), added.map { it.id to it.kind })
        assertEquals(listOf(true, true), added.map { it.placeholder })

        val missing =
            assertIs<Outcome.Err>(resolve(root, true)).problems.filter {
                it.severity == Severity.ERROR && it.ref?.file?.endsWith("e1.bind.toml") == true
            }
        assertEquals(listOf(start + 3, start + 4), missing.map { it.ref?.line })
        assertEquals(setOf(ProblemCode.ASSET_MISSING), missing.map { it.code }.toSet())
    }

    /** The files app looks a photo up in the episode. When it is not there, the reader sees its title and nothing else. */
    @Test
    fun aPhotoThatOnlyTheFilesAppShowsReachesTheEpisode() {
        val root = title()
        val before = assertNotNull(resolve(root, false).getOrNull())
        val entry = "folder = \"desk\"\nname = \"The yard\"\ndate = \"1 Mar 2028\"\nvisibleFrom = \"always\"\n"
        val photo = "kind = \"image\"\nimage = \"yard\"\n"
        val files = listOf("yard", "yard-again").joinToString("") { "\n[[file]]\nid = \"$it\"\n$entry$photo" }
        root.resolve("files.toml").writeText("[[folder]]\nid = \"desk\"\nname = \"Desk\"\n$files")

        val added = assertNotNull(resolve(root, false).getOrNull()) - before.toSet()
        assertEquals(listOf("yard" to "image"), added.map { it.id to it.kind })
        root.resolve("seasons/s1/e1.bind.toml").appendText(rows)
        val both = assertNotNull(resolve(root, false).getOrNull()) - before.toSet()
        assertEquals(listOf("door-cam" to "clip", "yard" to "image"), both.map { it.id to it.kind })
    }

    @Test
    fun aPictureThatIsNamedLikeTheFilmDoesNotPassForIt() {
        val root = title()
        root.resolve("seasons/s1/e1.bind.toml").appendText("\n[[scene]]\nfilm = \"yard\"\nstills = [\"yard\"]\n")
        val folder = root.resolve("assets/img/e1").createDirectories()
        Fixtures.repoRoot().resolve("titles/_fixtures/box/box-front.webp").copyTo(folder.resolve("yard.webp"))
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        assertContains(AssetManifest.collect(source, tables).missing, "yard")
        val yard = assertNotNull(resolve(root, false).getOrNull()).filter { it.id == "yard" }
        assertEquals(mapOf("clip" to true, "image" to false), yard.associate { it.kind to it.placeholder })
        // The place on the glass has the shape of the picture, or it is drawn with bars or cut at the sides.
        assertEquals(mapOf("clip" to "4:3", "image" to "256:256"), yard.associate { it.kind to it.aspect })
        val stops = assertIs<Outcome.Err>(resolve(root, true)).problems.filter { it.message.endsWith(" yard") }
        assertEquals(listOf("Episode 1 requires clip yard"), stops.map { it.message })
    }

    /** An answer points into the recording that a message has sent. Asked for twice, somebody would look for a film of that name. */
    @Test
    fun aRecordingThatIsSentAndPointedIntoIsAskedForOnce() {
        val sent = "[[art]]\nat = 'message(tove, 06:05, \"[voice\")'\nassets = [\"attic\"]\n"
        val answer = "[[choice]]\nat = \"What\"\n[[choice.option]]\nat = \"A step\"\ntargets = ['moment(attic, 3)']\n"
        val story = "@ Tove\n06:05 Tove: [voice note, 0.07]\n? What is heard?\n- [ok] A step => Yes."
        val root = SmallTitle(story).bind(1, sent + answer).source.titleDir
        val asked = assertNotNull(resolve(root, false).getOrNull())
        assertEquals(listOf("attic" to "voice"), asked.map { it.id to it.kind })
        assertEquals(1, assertIs<Outcome.Err>(resolve(root, true)).problems.count { it.message.endsWith(" attic") })
    }

    /** Each answer stands on a line of its own, and he is sent to the one whose film is missing. So is a paper that is taken from a film. */
    @Test
    fun aFilmThatOnlyAnAnswerNamesIsMissedAtTheLineOfThatAnswer() {
        val rows = "targets = [\n  'moment(gate, 3)',\n  'moment(yard, 3)',\n]\n"
        val pin = "[[pin]]\nid = \"P01\"\nsource = 'moment(porch, 288, 4)'\n"
        val answer = "[[choice]]\nat = \"What\"\n[[choice.option]]\nat = \"A step\"\n$rows$pin"
        val named =
            StoryToml("e1.bind.toml", assertNotNull(TomlSource.parse("e1.bind.toml", answer).getOrNull()), tables)
        assertEquals(listOf("gate" to 6, "yard" to 7, "porch" to 11), named.assets().map { it.id to it.ref.line })
    }

    /** "Which thing(s)" is a hint in plain words. The file that somebody would look for is called s. */
    @Test
    fun aHintThatLooksLikeAnAnswerAsksForNoFile() {
        val hints = "hints = [\"Which thing(s) did he move?\", \"The detail(s) matter\"]\nmissLine = \"Not thing(1)\"\n"
        val story = "@ Tove\n06:05 Tove: A step\n? What is heard?\n- [ok] A step => Yes."
        val source = SmallTitle(story).bind(1, "[[choice]]\nat = \"What\"\n$hints").source
        assertEquals(emptyList(), Emitter.prepare(source, CompileOptions()).compilation.problems)
        assertEquals(emptyList(), assertNotNull(resolve(source.titleDir, false).getOrNull()))
    }

    @Test
    fun whatAnEpisodeOrTheTitleNamesIsUsed() {
        val root = title()
        root.resolve("seasons/s1/e1.bind.toml").appendText(rows)
        root
            .resolve("book")
            .createDirectories()
            .resolve("frames.toml")
            .writeText("[[scene]]\nfilm = \"gate-cam\"\n")
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val missing = AssetManifest.collect(source, tables).missing
        assertEquals(setOf("door-cam", "yard", "gate-cam"), missing - AssetManifest.collect(source).missing)
    }

    @Test
    fun aPhoneOfItsOwnNamesItsPicturesAndTheMicrophoneIsDrawnByTheShell() {
        val root = title()
        val phone =
            """
            [[phone]]
            id = "red"
            owner = "self"
            [phone.profile]
            wallpaper = "red-wall"
            lockWallpaper = "red-lock"
            soundSet = "red-sounds"
            hapticSet = "red-touch"
            indicators = [{ icon = "status-microphone", label = "Recorder" }, { icon = "red-dot", label = "Watched" }]
            """
        root
            .resolve("book")
            .createDirectories()
            .resolve("phones.toml")
            .writeText(phone.trimIndent())
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val missing = AssetManifest.collect(source).missing
        assertEquals(
            setOf("red-wall", "red-lock", "red-sounds", "red-touch", "red-dot"),
            missing
                .filter {
                    "red" in it ||
                        "status" in it
                }.toSet(),
        )
    }
}
