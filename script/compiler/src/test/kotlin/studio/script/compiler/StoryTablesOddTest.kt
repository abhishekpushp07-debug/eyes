package studio.script.compiler

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Target
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private const val EMPTY = 0
private const val FULL = 100

@Serializable
internal enum class Tone {
    @SerialName("soft")
    SOFT,

    @SerialName("hard")
    HARD,
}

internal object SlugSerializer : KSerializer<AssetId> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.AssetId", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: AssetId,
    ) = encoder.encodeString(value.value)

    override fun deserialize(decoder: Decoder): AssetId =
        AssetId.of(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid AssetId")
}

internal object MomentSerializer : KSerializer<StoryInstant> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.StoryInstant", PrimitiveKind.LONG)

    override fun serialize(
        encoder: Encoder,
        value: StoryInstant,
    ) = encoder.encodeLong(value.epochMinute)

    override fun deserialize(decoder: Decoder): StoryInstant = StoryInstant(decoder.decodeLong())
}

@Serializable
@Suppress("LongParameterList")
internal data class Crate(
    val id: String,
    val tone: Tone = Tone.SOFT,
    val seen: StoryLine? = null,
    val note: String? = null,
    val answers: List<Target> = emptyList(),
    val nested: Map<String, Map<String, List<Int>>> = emptyMap(),
    val byTone: Map<Tone, Int> = emptyMap(),
    val byNumber: Map<Int, String> = emptyMap(),
    val byLine: Map<StoryLine, String> = emptyMap(),
    @Serializable(SlugSerializer::class) val art: AssetId? = null,
    val inner: List<Crate> = emptyList(),
    val size: Int = 1,
    @Serializable(MomentSerializer::class) val since: StoryInstant? = null,
) {
    init {
        require(size > EMPTY) { "A crate is never empty" }
        check(size < FULL) { "A crate is never full" }
    }
}

@Serializable
internal data class Crates(
    val crate: List<Crate> = emptyList(),
)

/** A copy of the practice title with one book, read through a table that only a test knows. */
internal abstract class OddBooks {
    @get:Rule val temporary = TemporaryFolder()

    protected val crates = StoryTable("crates", Crates.serializer())
    protected val cellar = StoryTable("cellar", Cellar.serializer())
    protected val none = SeasonRules(emptyList(), emptyList())
    protected val head = "[[crate]]\nid = \"a\"\n"

    protected fun finish(
        book: String,
        table: StoryTable<*> = crates,
        rules: SeasonRules = none,
        rows: String = "",
    ): CheckedSeason {
        val root = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        root
            .resolve("book")
            .createDirectories()
            .resolve("${table.name}.toml")
            .writeText(book)
        root.resolve("seasons/s1/e1.bind.toml").appendText(rows)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val own = StoryTables(listOf(WriterTable(cellar)), listOf(WriterTable(table)))
        val trees = source.manifest.seasons.map { Binder.bind(source, SeasonAssembler.assemble(source, it), own) }
        val seasons = trees.map { checkBoundSeason(source, it, SeedBinding.compileTitle(source, trees)) }
        return finishSeasons(source, seasons, own.title, rules).single()
    }

    protected fun faults(book: String): List<Problem> =
        finish(book).problems.filter { it.ref?.file == "book/crates.toml" }

    protected fun crate(book: String): Crate {
        val season = finish(book)
        assertEquals(emptyList(), season.problems.filter { it.ref?.file == "book/crates.toml" })
        return assertNotNull(season.books.of(crates)).value.crate.first()
    }

    protected fun lines(book: String) = faults(book).map { it.ref?.line }
}

@Suppress("MagicNumber")
internal class StoryTablesOddTest : OddBooks() {
    @Test
    fun namesOfAnEnumAreTypedAsTheirSerialNames() {
        assertEquals(Tone.HARD, crate(head + "tone = \"hard\"\n").tone)
        assertContains(faults(head + "tone = \"HARD\"\n").single().message, "soft, hard")
        assertEquals(mapOf(Tone.HARD to 2), crate(head + "byTone = { hard = 2 }\n").byTone)
    }

    @Test
    fun aNullableLineIsFound() {
        assertNotNull(crate(head + "seen = \"e1 pin(P01)\"\n").seen)
        assertEquals(listOf<Int?>(3), lines(head + "seen = \"e1 pin(P99)\"\n"))
    }

    @Test
    fun answersMayStandInAList() {
        val row = "answers = [\n  'e1 message(nell, 23.49, \"Please\")',\n  'e1 message(nell, 23.49, \"Nobody\")',\n]\n"
        assertEquals(listOf<Int?>(5), lines(head + row))
    }

    @Test
    fun aMapMayHoldMapsOfLists() {
        val row = "[crate.nested.x]\ny = [1, 2]\n"
        assertEquals(mapOf("x" to mapOf("y" to listOf(1, 2))), crate(head + row).nested)
        assertEquals(listOf<Int?>(4), lines(head + "[crate.nested.x]\ny = [1, \"2\"]\n"))
    }

    @Test
    fun aRowMayHoldRowsOfItsOwnType() {
        assertEquals("b", crate(head + "[[crate.inner]]\nid = \"b\"\n").inner.single().id)
    }

    @Test
    fun aDateWhereTextIsMeantIsRefused() {
        assertEquals(listOf<Int?>(3), lines(head + "note = 2028-02-28\n"))
    }

    @Test
    fun aTableMayBeAMap() {
        val table = StoryTable("prices", MapSerializer(String.serializer(), Int.serializer()))
        val season = finish("left = 1\n\"a.b\" = 2\n", table)
        assertEquals(mapOf("left" to 1, "a.b" to 2), season.books.of(table)?.value)
        val wrong = finish("left = 1\n\"a.b\" = \"2\"\n", table).problems.single { it.ref?.file == "book/prices.toml" }
        assertEquals(2, wrong.ref?.line)
    }

    @Test
    fun dottedKeysAndInlineTablesKeepTheirLines() {
        assertEquals(listOf<Int?>(3), lines(head + "nested.x.y = [\"1\"]\n"))
        assertEquals(listOf<Int?>(3), lines(head + "nested = { x = { y = [\"1\"] } }\n"))
        assertEquals(listOf<Int?>(3), lines(head + "nested.x = 1\n"))
        assertEquals(listOf<Int?>(1), lines("crate = [{ id = \"a\", size = \"1\" }]\n"))
    }

    @Test
    fun anEmptyFileIsAnEmptyTableOrMissesItsRows() {
        assertEquals(emptyList(), faults(""))
        assertEquals(1, finish("", cellar).problems.count { "Missing 'shelf'" in it.message })
    }

    @Test
    fun aFileThatIsNoTomlIsNamedWithItsFolder() {
        val fault = faults(head + "size = = 1\n").first()
        assertEquals(3, fault.ref?.line)
        assertEquals(ProblemCode.PARSE_TOML, fault.code)
    }

    @Test
    fun aRowTypedWithOneBracketIsAFault() {
        assertEquals(listOf<Int?>(1), lines("[crate]\nid = \"a\"\n"))
    }

    @Test
    fun twoRowsWithOneIdAreNamed() {
        assertEquals(listOf<Int?>(3), lines(head + head))
    }
}
