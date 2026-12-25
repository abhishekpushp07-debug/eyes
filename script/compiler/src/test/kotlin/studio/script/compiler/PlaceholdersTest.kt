package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BoundModel
import studio.script.compiler.bind.CameraBinding
import studio.script.compiler.bind.ModelBinding
import studio.script.compiler.bind.ModelSource
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.PinBinding
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.CheckReport
import studio.script.compiler.resolve.ArtBrief
import studio.script.compiler.resolve.EpisodeBindings
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PlaceholdersTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test fun partialArtIsPlayableOnlyInDevelopment() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val all = checkSeason(source, source.manifest.seasons.single())
        val season = all.copy(episodes = all.episodes.take(ONE))
        val assets = AssetManifest.collect(source)
        val pack = assertNotNull(Placeholders.resolve(source, season, assets).getOrNull()).single()
        assertFalse(pack.header.release)
        val refs = pack.header.assetRefs
        assertEquals(IMAGES, refs.count { it.placeholder && it.kind == "image" })
        assertEquals(ONE, refs.count { it.placeholder && it.kind == "voice" })
        val silent = refs.count { it.placeholder && it.kind == "image" && it.brief.isNullOrBlank() }
        assertEquals(NONE, silent, "Placeholder images without descriptions")
        val failure = assertIs<Outcome.Err>(Placeholders.resolve(source, season, assets, release = true))
        assertEquals(IMAGES + ONE, failure.problems.size)
        assertTrue(failure.problems.all { it.code == ProblemCode.ASSET_MISSING && it.ref != null })
    }

    @Test
    fun noCardOfAPhotographSpeaksOfTheWork() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.single())
        val packs = assertNotNull(Placeholders.resolve(source, season, AssetManifest.collect(source)).getOrNull())
        val notes =
            season.tree.episodes
                .flatMap { it.notes.art }
                .map { it.text }
        val cards = packs.flatMap { it.header.assetRefs }.mapNotNull { it.brief }
        assertTrue(notes.any(work::containsMatchIn) && cards.isNotEmpty())
        assertEquals(NONE, cards.count(work::containsMatchIn), "Cards with a note to the artist")
        assertEquals(NONE, cards.count { it in notes }, "Copies of artist notes")
    }

    @Test
    fun onlyTheMatchingNeighboringCardSuppliesAnImageBrief() {
        val images = pairedImages()
        assertEquals(
            listOf("First", "Has its own note", "Separate", null, "Names the adjacent picture", null, null),
            images.map { it.brief },
        )
        assertTrue(images.dropLast(ONE).all { it.placeholder })
        assertFalse(images.last().placeholder)
    }

    @Test
    fun aPrivateNoteWithoutWarningWordsCannotBecomeACaption() {
        val images = pairedImages(PAIRING.replace("[photo] Separate", "[photo]"))
        assertEquals("Photo · 09:02", images[DIRECT].brief)
        assertTrue(images.none { it.brief?.contains("A lamp") == true })
    }

    @Test
    fun aBoundLoopAndMapHaveTheirPicturesAndAnUnboundMapStaysDrawn() {
        val root = temporary.root.toPath().resolve("mini")
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        assertTrue(mini.toFile().copyRecursively(root.toFile()))
        val story = root.resolve("seasons/s1/e2.story")
        val media = listOf("[video loop the hatch]", "[location pin]", "[location pin] Bridge")
        val lines = media.joinToString("") { "00:09 Nell: $it\n" }
        val last = "! 00:10"
        Files.writeString(story, Files.readString(story).replaceFirst(last, lines + last))
        val bound =
            listOf(media.first(), media.last()).joinToString("") {
                "\n[[art]]\nat='message(nell,00:09,\"$it\")'\nassets=[\"corners-44\"]\n"
            }
        Files.writeString(root.resolve("seasons/s1/e2.bind.toml"), bound, StandardOpenOption.APPEND)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = checkSeason(source, source.manifest.seasons.single())
        val packs = assertNotNull(Placeholders.resolve(source, season, AssetManifest.collect(source)).getOrNull())
        val pack = packs.last()
        val kinds = pack.ops.map { ((it as? Op.Say)?.body as? Body.Media)?.kind }
        val (loop, drawn, map) =
            kinds.indices
                .filter { kinds[it] == "video.loop" || kinds[it] == "location.pin" }
                .map { pc -> pack.header.assetRefs.filter { it.op == pc } }
        assertTrue(drawn.isEmpty())
        assertTrue((loop + map).all { it.id == "corners-44" && it.kind == "image" && it.hash != null })
        assertEquals(listOf(ONE, ONE), listOf(loop.size, map.size))
    }

    private fun pairedImages(fixture: String = PAIRING): List<AssetRef> {
        val entry = EpisodeRef(EpisodeId("e1"), ONE, "fixture.story")
        val season = SeasonDef(SeasonId("s1"), "Fixture", listOf(entry))
        val manifest = TitleManifest(TitleId("fixture"), "Fixture", ONE, ONE, seasons = listOf(season))
        val player = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val thread = ThreadDef(ThreadId("practice"), "Practice", ThreadKind.CHAT, "Practice", manifest.apps.first().id)
        val cast = Cast(listOf(player), listOf(thread))
        val source = TitleSource(Path.of("fixture"), manifest, cast, emptyMap(), emptyList())
        val ast = assertNotNull(AstFixture.parse(fixture).getOrNull())
        val episodes = listOf(SeasonEpisode(entry, ast, emptyList()))
        val tree = SeasonAssembler.resolve(source, season, episodes, strict = false, pattern = null)
        val plain = tree.episodes.single()
        val episode = plain.copy(bindings = pairingBindings(plain))
        val bound = tree.copy(episodes = listOf(episode))
        val lowered = assertNotNull(Lowering.lower(source, bound, episode, history = null).getOrNull())
        val checked = CheckedSeason(bound, listOf(lowered), CheckReport(emptyList(), emptyList()), emptyList())
        val last = ast.items.filterIsInstance<Item.Message>().last()
        val real = AssetFile("image-e1-l${last.ref.line}-1.webp", "image", SIZE, "hash", AssetFacts())
        val assets = AssetManifest(listOf(real), emptySet(), emptyList())
        val pack = assertNotNull(Placeholders.resolve(source, checked, assets).getOrNull()).single()
        return pack.header.assetRefs.filter { it.kind == "image" }
    }

    private fun pairingBindings(episode: SeasonEpisode): EpisodeBindings {
        val items = assertNotNull(episode.ast).items
        val cards = items.filterIsInstance<Item.Pin>().associateBy { it.id }
        val direct = items.filterIsInstance<Item.Message>().single { it.time == "09:02" }
        val art = ArtBrief("Direct. A lamp! It burns.", items.last().ref, direct.ref)
        val wrong = pinSource(cards.getValue(PinId("P04")), """message(practice, 09:00, "[photo] First")""")
        val exact = pinSource(cards.getValue(PinId("P05")), """message(practice, 09:04, "[photo] Bound")""")
        val modeled = cards.getValue(PinId("P06"))
        val model =
            BoundModel(
                ModelBinding(
                    ModelSource(modeled.id, AssetId("fixture-model"), "fixed"),
                    CameraBinding(ZERO, ZERO, UNIT, UNIT..UNIT),
                    emptyList(),
                    listOf(STILL),
                ),
                mapOf(STILL to emptyList()),
                BindingBlock(JsonObject(emptyMap()), modeled.ref),
            )
        return episode.bindings.copy(
            notes = episode.notes.copy(art = episode.notes.art + art),
            overrides =
                Overrides(
                    pins = mapOf(wrong.pin.ref to wrong, exact.pin.ref to exact),
                    models = mapOf(modeled.ref to model),
                ),
        )
    }

    private fun pinSource(
        pin: Item.Pin,
        source: String,
    ): PinBinding = PinBinding(pin, GrantMode.AUTO, BindingBlock(buildJsonObject { put("source", source) }, pin.ref))

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val IMAGES = 6
        const val DIRECT = 2
        const val SIZE = 1L
        const val ZERO = 0.0
        const val UNIT = 1.0
        val STILL = AssetId("fixture-still")
        val work = Regex("""\b(episode|game)""", RegexOption.IGNORE_CASE)
        val PAIRING =
            """
            = EP 1 | Fixture | 1 Jan 2028 | Practice
            @ Practice
            09:00 ME: [photo] First
            + P01 | Card | First
            # ART: Inherited
            09:01 ME: [photo] With own note
            + P02 | Card | Has its own note
            # ART: Shadowed
            09:02 ME: [photo] Separate

            + P03 | Card | A separate row
            # ART: Distant
            09:03 ME: [photo] Other source
            + P04 | Card | Names a different picture
            # ART: Different source
            09:04 ME: [photo] Bound
            + P05 | Card | Names the adjacent picture
            # ART: Explicit
            + P06 | Model | Has a still
            + P07 | Card | Follows a model grant
            # ART: Not the still
            09:05 ME: [photo] Available
            + P08 | Card | Has a real image
            # ART: Real images do not need briefs
            ! 09:06 End
            """.trimIndent()
    }
}
