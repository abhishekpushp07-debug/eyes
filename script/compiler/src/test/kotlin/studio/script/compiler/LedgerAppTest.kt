package studio.script.compiler

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LedgerAppTest {
    private val notebook = AppDef(AppId("journal"), "ledger", "Notebook")

    @Test
    fun anAppNamedLedgerWithTheWrongKindCannotHostAPage() {
        assertRejected(listOf(AppDef(AppId("ledger"), "files", "Ledger")))
    }

    @Test
    fun twoLedgerAppsLeaveThePageHostAmbiguous() {
        assertRejected(listOf(notebook, AppDef(AppId("diary"), "ledger", "Diary")))
    }

    @Test
    fun oneRenamedLedgerAppPreservesBothLinesInOnePage() {
        val result = compile(listOf(notebook))
        val pack = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        assertEquals(listOf(Op.Page(PAGE_INDEX)), pack.ops.filterIsInstance<Op.Page>())
        val page = pack.pages.single()
        assertEquals(PAGE.lines().size, page.lines.size)
    }

    @Test
    fun anEpisodeWithoutAPageNeedsNoLedgerApp() {
        val result = compile(listOf(AppDef(AppId("chat"), "chat", "Chats")), "* Opening")
        val pack = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        assertTrue(pack.pages.isEmpty())
        assertTrue(pack.ops.none { it is Op.Page })
    }

    private fun assertRejected(apps: List<AppDef>) {
        val result = compile(apps)
        assertNull(result.getOrNull(), "Expected one ledger app to be required for the page")
        val problem = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_APP_UNKNOWN, problem.code)
        assertEquals(Severity.ERROR, problem.severity)
        assertEquals(FIRST_PAGE_LINE, problem.ref?.line)
    }

    private fun compile(
        apps: List<AppDef>,
        body: String = PAGE,
    ): Outcome<EpisodePack> {
        val entry = EpisodeRef(EpisodeId("e1"), FIRST, "probe.story")
        val season = SeasonDef(SeasonId("s1"), "Probe", listOf(entry))
        val manifest = TitleManifest(TitleId("probe"), "Probe", FIRST, FIRST, seasons = listOf(season), apps = apps)
        val player = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val source = TitleSource(Path.of("probe"), manifest, Cast(listOf(player)), emptyMap(), emptyList())
        val parsed = AstFixture.parse("= EP 1 | Opening | 1 Jan 2028 | Probe\n$body\n! End")
        val ast = assertNotNull(parsed.getOrNull(), parsed.problemsOrEmpty().toString())
        val episodes = listOf(SeasonEpisode(entry, ast, emptyList()))
        val tree = SeasonAssembler.resolve(source, season, episodes, strict = false, pattern = null)
        val lowered = Lowering.lower(source, tree, tree.episodes.single(), history = null)
        return lowered.map { assertNotNull(EpisodePack.decode(it.pack.encode()).getOrNull()) }
    }

    private companion object {
        const val PAGE_INDEX = 0
        const val FIRST = 1
        const val FIRST_PAGE_LINE = 2
        const val PAGE = "K | First [red]\nK | Second [blue]"
    }
}
