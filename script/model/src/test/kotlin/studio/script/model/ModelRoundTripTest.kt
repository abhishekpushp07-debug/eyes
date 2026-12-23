package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.serializer
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.MeterId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.testkit.Golden
import studio.testkit.Props
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

internal class ModelRoundTripTest {
    @Test
    fun loadedTitleMatchesGolden() {
        val source = Path.of(checkNotNull(System.getProperty("studio.loadedTitle")))
        val name = checkNotNull(System.getProperty("studio.titleGolden"))
        val loaded = roundTrip(Json.decodeFromString<LoadedTitle>(Files.readString(source)))
        val bytes = CanonicalJson.encode(LoadedTitle.serializer(), loaded)
        Golden.assertText(name, bytes.decodeToString())
        assertContentEquals(Files.readAllBytes(Path.of("src/test/golden", name)), bytes)
    }

    @Test
    fun twoHundredSeededExamplesOfEverySerializableType() {
        Props.forAll(seed = SEED, runs = CASES) { stream ->
            val sample = Sample(stream)
            val manifest = sample.title()
            sample.cast()
            sample.catalog(manifest)
        }
    }

    @Test
    fun equalVocabulariesEncodeIdenticallyRegardlessOfInsertionOrder() {
        val first = Vocab(tools = mapOf("Z" to "last", "A" to "first"), replyPrompts = setOf("Z", "A"))
        val second = Vocab(tools = mapOf("A" to "first", "Z" to "last"), replyPrompts = setOf("A", "Z"))
        assertEquals(first, second)
        assertContentEquals(
            CanonicalJson.encode(Vocab.serializer(), first),
            CanonicalJson.encode(Vocab.serializer(), second),
        )
    }

    @Test
    fun sortsNestedKeysPreservesArrayOrderAndUsesPlainDecimals() {
        val input = """{ "z": 1.25e-8, "a": [ { "z": true, "a": "é 🫡" }, 1e+15, null, false ] }"""
        val expected = """{"a":[{"a":"é 🫡","z":true},1000000000000000,null,false],"z":0.0000000125}"""
        val bytes = CanonicalJson.encode(JsonElement.serializer(), Json.parseToJsonElement(input))
        assertContentEquals(expected.encodeToByteArray(), bytes)
    }

    @Test
    fun escapedKeysAndNumberLikeStringsStayLiteral() {
        val input = """{"z":"1.2300e+12","a\"":"line\nnext"}"""
        val expected = """{"a\"":"line\nnext","z":"1.2300e+12"}"""
        val bytes = CanonicalJson.encode(JsonElement.serializer(), Json.parseToJsonElement(input))
        assertEquals(expected, bytes.decodeToString())
    }

    @Test
    fun numericBoundariesKeepTheirValueAndSign() {
        roundTrip(listOf(Double.MIN_VALUE, Double.MAX_VALUE, NEGATIVE_ZERO))
        roundTrip(listOf(Long.MIN_VALUE, Long.MAX_VALUE))
    }

    private companion object {
        const val SEED = 324L
        const val CASES = 200
        const val NEGATIVE_ZERO = -0.0
    }
}

@Serializable
private data class LoadedTitle(
    val manifest: TitleManifest,
    val cast: Cast,
)

private inline fun <reified T> roundTrip(value: T): T {
    val codec = serializer<T>()
    val bytes = CanonicalJson.encode(codec, value)
    assertContentEquals(bytes, CanonicalJson.encode(codec, value))
    val restored = Json.decodeFromString(codec, bytes.decodeToString())
    assertEquals(value, restored)
    assertContentEquals(bytes, CanonicalJson.encode(codec, restored))
    return restored
}

private class Sample(
    private val stream: Rng,
) {
    private val number = draw("number", LIMIT).inc()
    private val slug = "sample-$number"
    private val caption = "Café $number · \"新\"\n📝"
    private val artwork = if (flag("art")) AssetId("art-$number") else null
    private val application = AppId("app-$number")

    fun title(): TitleManifest {
        val app = roundTrip(AppDef(application, "chat", caption, artwork, flag("dock")))
        val meter = roundTrip(MeterDef(MeterId(slug), "p+", "p-", ZERO, -number, number))
        val proof = roundTrip(ProofRules(number, flag("cost"), flag("reset")))
        val series = roundTrip(CardSeriesDef(CardId(slug), caption, "(?<n>[0-9]+) (?<text>.+)", number))
        val event = roundTrip(EventPatternDef(slug, "^notice-$number$"))
        val pacing = roundTrip(PacingProfile(scale = number.toDouble(), bubbleGapMs = number.toLong()))
        val attention = roundTrip(select("mode", AttentionMode.entries))
        return roundTrip(
            TitleManifest(
                id = TitleId(slug),
                name = caption,
                version = number,
                engineApi = ONE,
                seasons = listOf(season()),
                vocab = vocabulary(),
                apps = listOf(app),
                meters = listOf(meter),
                proof = proof,
                cardSeries = listOf(series),
                eventPatterns = listOf(event),
                phone = phone(),
                pacing = pacing,
                attention = attention,
                blurb = caption,
                cover = artwork,
                banner = artwork,
                contentNote = if (flag("note")) caption else null,
            ),
        )
    }

    private fun season(): SeasonDef {
        val preview = if (flag("preview")) caption else null
        val episode = roundTrip(EpisodeRef(EpisodeId(slug), ONE, "e1.story", caption, preview))
        return roundTrip(SeasonDef(SeasonId(slug), caption, listOf(episode)))
    }

    private fun vocabulary(): Vocab =
        roundTrip(
            Vocab(
                me = slug,
                tools = mapOf("Z" to slug, "A" to "lookup"),
                unknownToken = caption,
                replyPrompts = setOf(caption, slug),
                saidWords = setOf(slug),
                actionWords = setOf(caption),
                appNames = setOf(caption),
            ),
        )

    private fun phone(): PhoneProfile =
        roundTrip(
            PhoneProfile(
                owner = caption,
                wallpaper = artwork,
                dark = flag("dark"),
                tokens = mapOf("z" to number.toString(), "a" to "#ffeedd"),
                carrier = slug,
                battery = draw("charge", CHARGE_LEVELS),
                grid = listOf(application),
                soundSet = artwork,
            ),
        )

    fun cast() {
        val speed = roundTrip(TypingProfile(number.toDouble(), number.toDouble() / LIMIT, number.toLong(), flag("dot")))
        val role = roundTrip(select("role", ContactKind.entries))
        val contact =
            roundTrip(
                Contact(
                    id = ContactId(slug),
                    name = caption,
                    aliases = listOf(slug),
                    kind = role,
                    typing = speed,
                    brushOffs = listOf(slug, caption),
                    exhausted = if (flag("last")) caption else null,
                    avatar = artwork,
                    colourSeed = stream.state.toInt(),
                ),
            )
        val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
        val contacts = if (role == ContactKind.ME) listOf(contact) else listOf(player, contact)
        val kind = roundTrip(select("kind", ThreadKind.entries))
        val name = roundTrip(ThreadName(kind, caption))
        val thread =
            roundTrip(
                ThreadDef(
                    ThreadId(slug),
                    caption,
                    name.kind,
                    name.title,
                    application,
                    contacts.map { it.id },
                    flag("existing"),
                ),
            )
        roundTrip(Cast(contacts, listOf(thread)))
    }

    fun catalog(title: TitleManifest) {
        val started = if (flag("started")) setOf(EpisodeId(slug)) else emptySet()
        val entry = roundTrip(CatalogEntry.from(title, started))
        val season = roundTrip(entry.seasons.single())
        roundTrip(season.episodes.single())
        roundTrip(Catalog(listOf(entry)))
    }

    private fun draw(
        label: String,
        bound: Int,
    ): Int = stream.fork(label).nextInt(bound).first

    private fun flag(label: String): Boolean = draw(label, TWO) == ZERO

    private fun <T> select(
        label: String,
        items: List<T>,
    ): T = items[draw(label, items.size)]

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val CHARGE_LEVELS = 101
        const val LIMIT = 1000
    }
}
