package studio.script.cli

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PrintStream
import org.junit.Test
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset
import studio.script.compiler.report.VoiceWeight.Kind
import studio.script.compiler.report.VoiceWeight.Season
import studio.script.compiler.report.VoiceWeight.Speech

class SizeVoiceTest {
    private val command = arrayOf("size", "--voice")
    private val one = Speech("a", Kind.VOICE_NOTE, "0.38", lines = 2)
    private val call = Speech("d", Kind.CALL, profileMs = 250)
    private val empty = MediaBudget(mapOf(1 to emptyList()))
    private val single = Season(empty, mapOf(1 to listOf(one)))

    private fun run(seasons: Map<Int, Season>, args: Array<String> = command): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeVoice(args, seasons, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test fun writtenNotesAndAllProfileKindsExtendTheCast() {
        val episodes = mapOf(
            3 to listOf(Speech("b", Kind.VOICE_NOTE, "1.12"), Speech("a", Kind.STREAM, profileMs = 3000)),
            1 to listOf(one, Speech("b", Kind.RECORDING, profileMs = 1250), call),
            2 to listOf(Speech("c", Kind.VOICE_NOTE, "2.10"), Speech("d", Kind.SCENE, profileMs = 500)),
        )
        val report = Season(MediaBudget(episodes.mapValues { emptyList() }), episodes)
        val (code, text) = run(mapOf(1 to report))
        check(code == 0)
        check("1\tVOICE_NOTE\t38\t2\tscript\n" in text)
        check("3\tVOICE_NOTE\t72\t1\tscript\n" in text)
        check("2\tVOICE_NOTE\t130\t1\tscript\n" in text)
        check("1\tRECORDING\t1.25\t1\testimated (profile)\n" in text)
        check("1\tCALL\t0.25\t1\testimated (profile)\n" in text)
        check("2\tSCENE\t0.5\t1\testimated (profile)\n" in text)
        check("3\tSTREAM\t3\t1\testimated (profile)\n" in text)
        check("season\tNOTES\t240\t4\tscript\t40\t1200000\t0\t1200000\t24000000\tOK\n" in text)
        check("season\tEVERYTHING\t245\t8\testimated (profile + script)\t32\t980000" in text)
        check("season\tNOTHING\t0\t0\tno speech\t24\t0\t0\t0\t24000000\tOK\n" in text)
        val cast = text.substringAfter("speaker\tlevel").lines()
        check(cast.filter { "\tNOTES\t" in it } == listOf(
            "a\tNOTES\t38\t2\tscript", "b\tNOTES\t72\t1\tscript", "c\tNOTES\t130\t1\tscript",
        ))
        check("a\tEVERYTHING\t41\t3\testimated (profile + script)" in cast)
        check("d\tEVERYTHING\t0.75\t2\testimated (profile + script)" in cast)
        check(text.lines().filter { "\tEVERYTHING\t" in it }.all { "estimated" in it })
        check(text.lines().count { it.startsWith("episode ") } == 3 * 3 * 3)
    }

    @Test fun replaceOldVoiceAndCompareBothMediaCapsIncludingSilentEpisodes() {
        val media = MediaBudget(mapOf(
            1 to listOf(Asset("base", "audio", 11_999_997, "a".repeat(64)), Asset("v", "voice", 900, "b".repeat(64))),
            2 to listOf(Asset("other", "image", 4_000_000, "c".repeat(64))),
        ))
        val report = Season(media, mapOf(1 to listOf(call.copy(profileMs = 1)), 2 to emptyList()))
        val (code, text) = run(mapOf(1 to report))
        check(code == 0)
        check("2\tCALL\t0\t0\testimated (profile)\n" in text)
        check("\t24\t3\t11999997\t12000000\t12000000\tOK\n" in text)
        check("\t32\t4\t11999997\t12000001\t12000000\tOVER\n" in text)
        check("\t24\t3\t15999997\t16000000\t16000000\tOK\n" in text)
        check("\t32\t4\t15999997\t16000001\t16000000\tOVER\n" in text)
        check("\t40\t0\t11999997\t11999997\t12000000\tOK\n" in text)
    }

    @Test fun keepSharedNonvoiceBytesRegardlessOfTheMeasuredRepresentative() {
        val digest = "49b60ba51c99b2719aecbae3dbae05aa0a5128c48d648d69fe46efad93648ecf"
        val voice = Asset("assets/audio/voice/e1/tone.ogg", "voice", 47, digest)
        val bed = Asset("assets/audio/cue/hum.ogg", "cue", 47, digest)
        val distinct = bed.copy(sha256 = "8a6ad8fa1b82d9f2efb1900cba3f44588ef6f62b439315ed2e220fb7bc250824")
        // TitleWalker admits cue before voice only. These alternative paths exercise the budget API.
        val early = voice.copy(path = "assets/audio/alternate/tone.ogg")
        val audio = bed.copy(path = "assets/audio/wind.ogg", kind = "audio")
        val base = Asset("base", "image", 11_999_954, "a".repeat(64))
        val other = Asset("other", "image", 4_000_000, "b".repeat(64))
        val cases = listOf(
            listOf(voice) to 0L, listOf(bed) to 47L, listOf(voice, distinct) to 47L,
            listOf(voice, bed) to 47L, listOf(early, bed) to 47L,
            listOf(voice, audio) to 47L, listOf(voice, bed, audio) to 47L, listOf(voice, distinct, audio) to 94L,
        )
        for ((files, retained) in cases) {
            val media = MediaBudget(mapOf(1 to files + base, 2 to listOf(other, voice)))
            val season = Season(media, mapOf(1 to listOf(one, call), 2 to emptyList()))
            val (code, text) = run(mapOf(1 to season))
            val rows = text.lines()
            check(code == 0)
            for ((level, ms) in listOf("NOTHING" to 0, "NOTES" to 38_000, "EVERYTHING" to 38_250)) {
                for (rate in listOf(24, 32, 40)) {
                    fun verify(scope: String, projected: Int, measured: Long, limit: Long) {
                        val row = rows.single { it.startsWith("$scope\t$level\t") && it.split('\t')[5] == "$rate" }
                        val total = measured + projected
                        val status = if (total > limit) "OVER" else "OK"
                        check(row.endsWith("\t$projected\t$measured\t$total\t$limit\t$status")) { "$files: $row" }
                    }
                    val bytes = ms * rate / 8
                    verify("episode 1", bytes, 11_999_954 + retained, 12_000_000)
                    verify("episode 2", 0, 4_000_000, 12_000_000)
                    verify("season", bytes, 15_999_954 + retained, 16_000_000)
                }
            }
        }
    }

    @Test fun fractionalBytesRoundUpPerEpisodeAndOutputOrderIsStable() {
        val media = MediaBudget(mapOf(2 to emptyList(), 1 to emptyList()))
        val speech = listOf(call.copy(profileMs = 1))
        val report = Season(media, mapOf(2 to speech, 1 to speech), listOf(33, 25, 27))
        val (code, text) = run(mapOf(2 to single, 1 to report))
        check(code == 0 && text.startsWith("season 1\n"))
        check(text.indexOf("episode 1") < text.indexOf("episode 2"))
        check("\t25\t4\t0\t4\t12000000\tOK\n" in text)
        check("\t25\t8\t0\t8\t16000000\tOK\n" in text)
        check(text == run(mapOf(1 to report.copy(kbps = listOf(25, 27, 33)), 2 to single)).second)
    }

    @Test fun missingOrAmbiguousInputsAndOverflowCannotLookFree() {
        val bad = listOf(
            one.copy(noteTag = "0.60"), one.copy(noteTag = "0.00"), one.copy(noteTag = "1.2"),
            one.copy(lines = 0), one.copy(profileMs = 1), one.copy(speaker = "a\nb"), one.copy(noteTag = null),
            call.copy(profileMs = null), call.copy(noteTag = "0.01"), call.copy(profileMs = 0), call.copy(lines = 2),
        )
        for (line in bad) check(run(mapOf(1 to single.copy(episodes = mapOf(1 to listOf(line))))).first == 1)
        check(run(mapOf(1 to single.copy(episodes = emptyMap()))).first == 1)
        check(run(mapOf(1 to single.copy(kbps = listOf(1, 1, 2)))).first == 1)
        check(run(mapOf(1 to single.copy(kbps = listOf(-1, 2, 3)))).first == 1)
        val huge = MediaBudget(mapOf(1 to listOf(Asset("base", "image", Long.MAX_VALUE, "a".repeat(64)))))
        check(run(mapOf(1 to single.copy(media = huge))).first == 1)
    }

    @Test fun cliRejectsUnknownFlagsBadSeasonsAndWriteFailure() {
        check(run(mapOf(1 to single), command + "--release").first == 2)
        check(run(emptyMap()).first == 1)
        check(run(mapOf(0 to single)).first == 1)
        val broken = object : OutputStream() {
            override fun write(b: Int): Unit = throw IOException()
        }
        check(sizeVoice(command, mapOf(1 to single), PrintStream(broken)) == 1)
    }
}
