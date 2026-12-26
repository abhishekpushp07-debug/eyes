package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class OpeningTimeTest {
    private val openingDay = assertNotNull(StoryDate.parse("1 Jan 2028").getOrNull())

    @Test
    fun openingDayStaysTheHeaderDayWhenArchiveTimeAdvancesThePlaybackDate() {
        val pack = compile("$PROLOGUE\n02:05 ME: First live line\n02:00 ME: Later line")
        val nextDay = assertNotNull(StoryDate.parse("2 Jan 2028").getOrNull())
        assertEquals(
            StoryInstant(openingDay, clock("00:00")),
            pack.ops
                .filterIsInstance<Op.Narrate>()
                .first()
                .at,
        )
        val live = pack.ops.filterIsInstance<Op.Say>().single { it.body == Body.Text("First live line") }
        assertEquals(StoryInstant(nextDay, clock("02:05")), live.at)
        assertEquals(openingDay, pack.header.date)
        assertEquals(StoryInstant(openingDay, clock("02:05")), pack.firstAuthoredTime)
    }

    @Test
    fun privateAndInheritedTimesLeaveTheOpeningClockAbsent() {
        val pack = compile(PROLOGUE)
        assertEquals(openingDay, pack.header.date)
        assertNull(pack.firstAuthoredTime)
    }

    @Test
    fun aLocationLeavesTheArchiveBeforeItsClockIsConsidered() {
        val pack = compile("@ ARCHIVE · Prior\n* 09:00 · You are at Hall")
        assertEquals(StoryInstant(openingDay, clock("09:00")), pack.firstAuthoredTime)
    }

    @Test
    fun anAuthoredMidnightSurvivesTheRoundTrip() {
        val pack = compile("* 00:00 · Opening")
        assertEquals(StoryInstant(openingDay, clock("00:00")), pack.firstAuthoredTime)
    }

    @Test
    fun anOpeningMissedCallUsesItsPrefixOrElseItsWrittenTime() {
        val call = "Missed voice call · Alex · 05.40"
        assertEquals(StoryInstant(openingDay, clock("05:40")), compile("* $call").firstAuthoredTime)
        assertEquals(StoryInstant(openingDay, clock("06:05")), compile("* 06:05 · $call").firstAuthoredTime)
    }

    private fun compile(body: String): EpisodePack {
        val entry = EpisodeRef(EpisodeId("e1"), FIRST, "fixture.story")
        val season = SeasonDef(SeasonId("s1"), "Fixture", listOf(entry))
        val manifest = TitleManifest(TitleId("fixture"), "Fixture", FIRST, FIRST, seasons = listOf(season))
        val player = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val host = manifest.apps.first().id
        val archive = ThreadDef(ThreadId("prior"), "ARCHIVE · Prior", ThreadKind.ARCHIVE, "Prior", host)
        val practice = ThreadDef(ThreadId("practice"), "Practice", ThreadKind.CHAT, "Practice", host)
        val cast = Cast(listOf(player), listOf(archive, practice))
        val source = TitleSource(Path.of("fixture"), manifest, cast, emptyMap(), emptyList())
        val script = "= EP 1 | Opening | 1 Jan 2028 | Fixture\n" + body.trimIndent() + "\n! End"
        val parsed = AstFixture.parse(script)
        val ast = assertNotNull(parsed.getOrNull(), parsed.problemsOrEmpty().toString())
        val episodes = listOf(SeasonEpisode(entry, ast, emptyList()))
        val tree = SeasonAssembler.resolve(source, season, episodes, strict = false, pattern = null)
        val lowered = Lowering.lower(source, tree, tree.episodes.single(), history = null)
        val pack = assertNotNull(lowered.getOrNull(), lowered.problemsOrEmpty().toString()).pack
        return assertNotNull(EpisodePack.decode(pack.encode()).getOrNull())
    }

    private fun clock(value: String): StoryClock = assertNotNull(StoryClock.parse(value).getOrNull())

    private companion object {
        const val FIRST = 1
        val PROLOGUE =
            """
            # 00:07 · Private note
            * Quiet opening
            @ ARCHIVE · Prior
            1 Jan 2026 ME: Old entry
            * 22:15 · Archived scene
            ! 22:16 · Archived notice
            @ Practice
            1 Jan 2028 ME: Dated entry
            % IF A | Alternate
            00:20 ME: Conditional
            % END
            """.trimIndent()
    }
}
