package studio.script.cli

import org.junit.Test
import studio.script.cli.ArtStatus.Picture
import studio.script.cli.ArtStatus.State
import studio.script.compiler.check.StatusFixture

class VisibleArtStatusTest {
    @Test fun rejectedSelectorsNeverResolveTranslations() {
        val fixture = StatusFixture()
        val picture = Picture("sample", State.APPROVED_PLACEHOLDER, emptySet(), null)
        val season = mapOf(1 to listOf(picture), 2 to emptyList())
        val files = season.mapValues { emptyList<Nothing>() }
        val selectors = listOf(
            "--episode", "--episode 01", "--episode 3", "--episode 2 --episode 2", "--release --release",
        )
        val calls = selectors.associateWith { selector ->
            val text = StringBuilder()
            val json = StringBuilder()
            val before = fixture.calls
            val code = ArtStatus.runCurrent(
                "art status $selector".split(" ").toTypedArray(), files, season, text, json,
                emptyMap(), emptyMap(), fixture.current,
            )
            check(code == 2 && json.isEmpty())
            check(text.toString() == "Usage: studioc art status [--episode N] [--release]\n")
            fixture.calls - before
        }
        check(calls.values.all { it == 0 }) { "Resolver calls per rejected selector: $calls" }
    }

    @Test fun reportFollowsTheSecondFrenchTranslationEvenWhenShowingAnEmptyEpisode() {
        val fixture = StatusFixture()
        val picture = Picture("sample", State.APPROVED_PLACEHOLDER, emptySet(), null)
        val season = mapOf(1 to listOf(picture), 2 to emptyList())
        val files = season.mapValues { emptyList<Nothing>() }
        for (release in listOf(false, true)) for (filtered in listOf(false, true)) {
            var args = arrayOf("art", "status")
            if (release) args += "--release"
            if (filtered) args += arrayOf("--episode", "2")
            for (step in listOf("ready", "missing", "crossed", "restored")) {
                fixture.translated = step != "missing"
                fixture.crossed = step == "crossed"
                val text = StringBuilder()
                val json = StringBuilder()
                val before = fixture.calls
                val code = ArtStatus.runCurrent(
                    args, files, season, text, json, emptyMap(), emptyMap(), fixture.current,
                )
                check(fixture.calls == before + 4)
                if (fixture.crossed) {
                    check(code == 1 && json.isEmpty() && text.toString() == "Invalid episode or picture inventory\n")
                    continue
                }
                val total = if (fixture.translated) 0 else 1
                check(code == if (release) total else 0)
                check("Season problems: $total (showing ${if (filtered) 0 else total})" in text)
                check("\"seasonProblems\":$total,\"exitCode\":$code" in json)
                check(("sample" in json) == (!filtered && total == 1))
            }
        }
    }

    @Test fun hiddenEpisodeStillRequiresTheBoundHotspotInBothModes() {
        val fixture = StatusFixture()
        val current = fixture.withQuestion()
        val picture = Picture("sample", State.APPROVED_PLACEHOLDER, emptySet(), null)
        val season = mapOf(1 to listOf(picture), 2 to emptyList())
        val files = season.mapValues { emptyList<Nothing>() }
        for (release in listOf(false, true)) {
            var args = arrayOf("art", "status", "--episode", "2")
            if (release) args += "--release"
            for (omit in listOf(false, true, false)) {
                fixture.omitTarget = omit
                val text = StringBuilder()
                val json = StringBuilder()
                val code = ArtStatus.runCurrent(args, files, season, text, json, emptyMap(), emptyMap(), current)
                if (omit) {
                    check(code == 1 && json.isEmpty())
                    check(text.toString() == "Invalid episode or picture inventory\n")
                } else {
                    check(code == 0 && "Season problems: 0 (showing 0)" in text)
                    check("\"episode\":2" in json && "\"episode\":1" !in json)
                    check("\"seasonProblems\":0,\"exitCode\":0" in json)
                }
            }
        }
    }
}
