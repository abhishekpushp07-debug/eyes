package studio.script.compiler

import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertNotNull

/** A title of one episode with three recordings and a question of each form, in the empty folder [root]. */
@Suppress("MagicNumber")
internal class SoundTitle(
    private val root: Path,
) {
    /** As it stands in the repository, without a recording. */
    fun plain(): TitleSource {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        check(mini.toFile().copyRecursively(root.toFile(), true))
        return read()
    }

    fun write(
        script: String,
        binding: String,
        breaks: List<Long>,
        voices: List<Triple<Int, Int, String>> = VOICES,
    ): TitleSource {
        plain()
        val manifest = root.resolve("title.toml")
        val whole = manifest.readText().replace("tools = {", "tools = { TAPE=\"bench\", UNLOCK=\"unlock\",")
        manifest.writeText(whole.lineSequence().filterNot { "e2.story" in it }.joinToString("\n"))
        for (second in listOf("e2.story", "e2.bind.toml")) root.resolve("seasons/s1/$second").deleteExisting()
        root.resolve("seasons/s1/e1.story").writeText(script)
        root.resolve("seasons/s1/e1.bind.toml").writeText(binding)
        BenchFixture(root, "attic", sides = voices).write()
        BenchFixture(root, "stair", OVER_A_MINUTE).write(breaks)
        BenchFixture(root, "porch").write()
        return read()
    }

    private fun read(): TitleSource = assertNotNull(ManifestReader.read(root).getOrNull())

    companion object {
        /** When the tool hears which side of the first recording as the louder one. */
        val VOICES = listOf(Triple(500, 5_900, "LEFT"), Triple(6_600, 13_000, "RIGHT"))

        fun season(
            source: TitleSource,
            rules: SeasonRules = SeasonRules.all,
        ): CheckedSeason {
            val tree = bindSeason(source, source.manifest.seasons.single(), false)
            val checked = checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)))
            return finishSeasons(source, listOf(checked), rules = rules).single()
        }

        const val ATTIC = "16:21 Nell: [voice note, 0.14]\n16:21 Nell: \"I am up here.\""
        const val GONG = "from = 9.5\nto = 12.7"

        val SCRIPT =
            """
            = EP 1 | Due Tonight | 28 Feb 2028 | Three notes were sent from the same old house.
            * 16:00 · You are at West Library
            @ Nell
            16:20 Nell: The gong goes at 16:12.
            16:21 Nell: [voice note, 0.14]
            16:21 Nell: "I am up here."
            16:22 Nell: [voice note, 0.14]
            16:22 Nell: "I am down here."
            16:23 Nell: [voice note, 0.14]
            16:23 Nell: "Nobody is here."
            ? TAPE · Where does the tone begin?
            - [ok] Near the end => Yes.
            - [x] At once => No.
            ? TAPE · From which side does the low one speak?
            - [ok] Left => Yes.
            - [x] Right => No.
            ? TAPE · When did the second note begin?
            - [ok] 16.11 => Yes.
            - [x] 16.12 => No.
            ? TAPE · Which one has the same hum?
            - [ok] The second => Yes.
            - [x] The third => No.
            K | The slot was [ten minutes fast].
            ! 16:40 · Catalogue · One more note is waiting.
            """.trimIndent() + "\n"

        val BINDING =
            """
            [[art]]
            at = 'message(nell, 16:21, "[voice note")'
            assets = ["attic"]
            [[art]]
            at = 'message(nell, 16:22, "[voice note")'
            assets = ["stair"]
            [[art]]
            at = 'message(nell, 16:23, "[voice note")'
            assets = ["porch"]

            [[bench]]
            note = "attic"
            [[bench.mark]]
            id = "low"
            from = 0.5
            to = 6.1
            layer = "VOICE"
            side = "LEFT"
            text = "A low voice"
            [[bench.mark]]
            id = "high"
            from = 6.6
            to = 13.0
            layer = "VOICE"
            side = "RIGHT"
            text = "A high voice"
            [[bench.mark]]
            id = "hum"
            from = 0
            to = 14
            layer = "ROOM"
            text = "A deep hum with a ring in it"
            [[bench.mark]]
            id = "whistle"
            from = 8.2
            to = 11.0
            layer = "BEHIND"
            text = "A long high tone, then a short one"

            [[bench]]
            note = "stair"
            [[bench.mark]]
            id = "talk"
            from = 0.5
            to = 13.2
            layer = "VOICE"
            side = "LEFT"
            text = "Somebody talks fast"
            [[bench.mark]]
            id = "hum"
            from = 0
            to = 6.4
            layer = "ROOM"
            text = "A deep hum with a ring in it"
            [[bench.mark]]
            id = "jump"
            from = 6.4
            to = 14
            layer = "ROOM"
            text = "The hum trips and goes on"
            [[bench.mark]]
            id = "gong"
            from = 9.5
            to = 12.7
            layer = "BEHIND"
            text = "One deep stroke that swells away"

            [[bench]]
            note = "porch"
            [[bench.mark]]
            id = "talk"
            from = 1
            to = 13
            layer = "VOICE"
            side = "RIGHT"
            text = "Somebody reads aloud"
            [[bench.mark]]
            id = "hum"
            from = 0
            to = 14
            layer = "ROOM"
            text = "Only a thin hiss"
            [[bench.mark]]
            id = "rain"
            from = 0
            to = 14
            layer = "BEHIND"
            text = "Small taps, all the time"

            [[hour]]
            id = "gong"
            text = "The gong on the wall"
            clock = "16.12"
            source = 'message(nell, "The gong")'

            [[choice]]
            at = "TAPE · Where does"
            present = "tool"
            tool = "bench"
            reference = "attic"
            form = "moment"
            [[choice.option]]
            at = "Near the end"
            targets = ["heard(attic, 8.2)"]
            [[choice.option]]
            at = "At once"
            targets = ["heard(attic, 0.5)"]

            [[choice]]
            at = "TAPE · From which"
            present = "tool"
            tool = "bench"
            reference = "attic"
            form = "side"
            [[choice.option]]
            at = "Left"
            targets = ["side(attic, left)"]
            [[choice.option]]
            at = "Right"
            targets = ["side(attic, right)"]

            [[choice]]
            at = "TAPE · When did"
            present = "tool"
            tool = "bench"
            reference = "stair"
            form = "clock"
            [[choice.option]]
            at = "16.11"
            targets = ["time(16.11, 16.11)"]
            [[choice.option]]
            at = "16.12"
            targets = ["time(16.12, 16.12)"]

            [[choice]]
            at = "TAPE · Which one"
            present = "tool"
            tool = "bench"
            reference = "attic"
            form = "rooms"
            [[choice.option]]
            at = "The second"
            targets = ["recording(stair)"]
            [[choice.option]]
            at = "The third"
            targets = ["recording(porch)"]
            """.trimIndent() + "\n"
    }
}

private const val OVER_A_MINUTE = 70_000L
