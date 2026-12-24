package studio.script.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinDef
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackEnvelope
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Clock values and the reveal index are fixed synthetic inputs.
@Suppress("MagicNumber")
internal class InfoPackReaderTest {
    private val header = PackHeader(TitleId("test"), SeasonId("s1"), 1, "First", StoryDate(2025, 1, 1), "Sample")
    private val person = ContactId("one")
    private val thread = ThreadId("room")
    private val pin = PinDef(PinId("P1"), "Title", "Description")
    private val entry = PinnedEntry("first", "Different wording", pin.id)
    private val member = PastMember("previous", person, StoryInstant(1), StoryInstant(2))
    private val expected =
        PackExpectation(header.title, header.season, header.episode, Cast(listOf(Contact(person, "One"))))

    private fun page(
        creator: ContactId = person,
        pinned: PinnedEntry = entry,
        former: PastMember = member,
        reveal: Long = 6L,
    ) = InfoPage(thread, creator, StoryInstant(0), "", listOf(pinned), listOf(former), reveal)

    private fun read(
        pages: List<InfoPage>,
        target: Target = InfoTarget(thread, "created"),
    ): Outcome<EpisodePack> {
        val option = OptionDef("Pick", targets = listOf(Target.Sequence(listOf(target))))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Choose", null, listOf(option))
        val ops = listOf(Op.Enter(OpContext.InScene), Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(header, ops, listOf(ask), pins = listOf(pin), infoPages = pages)
        return PackReader.read(PackCodec.V1.encode(pack), expected)
    }

    @Test
    fun rowReferencesAreScopedAndCheckedInsideSequences() {
        val pages = listOf(page())
        for (row in listOf("created", "first", "previous")) {
            val valid = read(pages, InfoTarget(thread, row))
            assertEquals(pages, assertNotNull(valid.getOrNull()).infoPages)
        }
        for (row in listOf("missing", "description", "event-3")) {
            assertEquals(
                ProblemCode.PACK_INVARIANT,
                read(pages, InfoTarget(thread, row)).problemsOrEmpty().single().code,
            )
        }
        assertNull(read(pages, InfoTarget(ThreadId("other"), "created")).getOrNull())
        assertNull(read(emptyList()).getOrNull())
    }

    @Test
    fun onlyConsistentAuthoredRowsReachTheReader() {
        val broken =
            listOf(
                page(creator = ContactId("unknown")),
                page(reveal = -1),
                page(pinned = entry.copy(row = "created")),
                page(pinned = entry.copy(row = "event-2")),
                page(pinned = entry.copy(row = "Invalid Row")),
                page(pinned = entry.copy(pin = PinId("P2"))),
                page(pinned = entry.copy(text = " ")),
                page(former = member.copy(row = entry.row)),
                page(former = member.copy(member = ContactId("unknown"))),
                page(former = member.copy(removed = StoryInstant(0))),
            )
        for (invalid in broken) {
            assertEquals(ProblemCode.PACK_INVARIANT, read(listOf(invalid)).problemsOrEmpty().single().code)
        }
        assertNull(read(listOf(page(), page())).getOrNull())
    }

    @Test
    fun v1PacksWithoutHistoryOrInfoKeepTheirOriginalFieldSets() {
        val title = TitleManifest(header.title, "Sample", 1, 1, seasons = emptyList())
        val catalog = CatalogEntry.from(title)
        val bytes = TitlePack(title, expected.cast, emptyMap(), catalog, emptyMap(), emptyMap(), false).encode()
        val raw = Json.parseToJsonElement(PackEnvelope.inflate(bytes).decodeToString()).jsonObject
        assertFalse("seeds" in raw)
        val decoded = assertNotNull(TitlePack.decode(bytes).getOrNull())
        assertNull(decoded.seeds)
        assertContentEquals(bytes, decoded.encode())
        val legacy = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), Op.Lock("End", true)))
        val encoded = PackCodec.V1.encode(legacy)
        val fields = Json.parseToJsonElement(PackEnvelope.inflate(encoded).decodeToString()).jsonObject
        assertFalse("infoPages" in fields)
        val restored = assertNotNull(PackReader.read(encoded, expected).getOrNull())
        assertTrue(restored.infoPages.isEmpty())
        assertContentEquals(encoded, PackCodec.V1.encode(restored))
    }
}
