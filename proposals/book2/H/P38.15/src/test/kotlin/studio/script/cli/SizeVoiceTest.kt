package studio.script.cli

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PrintStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset
import studio.script.compiler.report.VoiceWeight
import studio.script.compiler.report.VoiceWeight.EpisodeMedia
import studio.script.compiler.report.VoiceWeight.Kind
import studio.script.compiler.report.VoiceWeight.Season
import studio.script.compiler.report.VoiceWeight.Speech

class SizeVoiceTest {
    @get:Rule val temp = TemporaryFolder()
    private val command = arrayOf("size", "--voice")
    private val one = Speech("a", Kind.VOICE_NOTE, "0.38", lines = 2)
    private val call = Speech("d", Kind.CALL, profileMs = 250)
    private val empty = MediaBudget(mapOf(1 to emptyList()))
    private val single = Season(empty, mapOf(1 to listOf(one)))

    private fun write(path: String, body: String) {
        val file = temp.root.toPath().resolve(path)
        Files.createDirectories(file.parent)
        Files.writeString(file, body.trimIndent())
    }

    private fun fixture() {
        write("title.toml", """
            id="sample"
            name="Sample"
            version=7
            engineApi=1
            [[seasons]]
            id="z"
            name="First"
            episodes=[{id="intro",number=1,file="e1.story"},{id="quiet",number=2,file="e2.story"}]
            [[seasons]]
            id="a"
            name="Next"
            episodes=[{id="close",number=1,file="e1.story"}]
        """)
        write("cast.toml", """
            contacts=[{id="me",name="Me",kind="ME"},{id="speaker",name="A"}]
            threads=[{id="a",written="A",kind="CHAT",title="A",host="chat",members=["me","speaker"]}]
        """)
        val relative = "audio/voice/e1/note.ogg"
        val file = temp.root.toPath().resolve("assets/$relative")
        Files.createDirectories(file.parent)
        // Synthetic Ogg header, sufficient for the compiler's measurements.
        Files.write(file, ByteBuffer.allocate(47).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("OggS".encodeToByteArray())
            putLong(6, 5000L * 48)
            put(26, 1)
            put(27, 19)
            put(28, "OpusHead".encodeToByteArray())
            put(37, 1)
        }.array())
        write("sounds.toml", """
            [bed.fog]
            file="$relative"
            loopEndMs=5000
            overlapMs=300
        """)
        fun story(season: String, n: Int, lines: String) {
            val header = "= EP $n | E$n | $n Jan 2026 | 1 2 3 4 5 6 7 8"
            write("seasons/$season/e$n.story", "$header\n@ A\n$lines\n! $n\n")
        }
        story("z", 1, "10:00 A: [voice note, 0.05]\n10:00 A: \"one\"\n10:01 A: next")
        story("z", 2, "10:02 A: quiet")
        story("a", 1, "10:00 A: [voice note, 1.12]\n10:00 A: \"two\"")
        write("seasons/z/e1.bind.toml", """
            [[art]]
            at='message(a,10:00,"[voice note, 0.05]")'
            assets=["note"]
            [[stage]]
            at='message(a,10:01,"next")'
            ambient="fog"
        """)
    }

    private fun read(): TitleSource {
        val read = ManifestReader.read(temp.root.toPath())
        return checkNotNull(read.getOrNull()) { read.problemsOrEmpty() }
    }

    private fun emit(
        source: TitleSource,
        misplaced: Int? = null,
        inspect: (List<Problem>) -> Unit = {},
    ): Map<String, ByteArray> {
        val emitted = Emitter.emit(source, temp.root.toPath().resolve("out"))
        val root = checkNotNull(emitted.getOrNull()) { emitted.problemsOrEmpty() }
        inspect(emitted.problemsOrEmpty())
        if (misplaced != null) {
            val warnings = emitted.problemsOrEmpty().filter { it.code == ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD }
            check(warnings.size == misplaced && warnings.all { it.severity == Severity.WARNING }) { warnings }
        }
        return Files.walk(root).use { paths ->
            paths.filter { it.toString().endsWith(".pack") }.toList().associate { path ->
                root.relativize(path).joinToString("/") to Files.readAllBytes(path)
            }
        }
    }

    private fun checked(
        selected: TitleSource,
        files: Map<String, ByteArray>,
        args: Array<String> = command,
    ): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeVoice(args, selected, files, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test fun checkedTitlePricesEachWrittenNoteAndKeepsSharedBedsAndSilence() {
        fixture()
        val source = read()
        val files = emit(source)
        check(files.keys == setOf("title.pack", "z/e01.pack", "z/e02.pack", "a/e01.pack"))
        val (exit, text) = checked(source, files)
        check(exit == 0) { text }
        val first = text.substringBefore("season 2\n")
        val second = text.substringAfter("season 2\n")
        check(first.startsWith("season 1\n") && "speaker\tNOTES\t5\t1\tscript\n" in first)
        check("speaker\tNOTES\t72\t1\tscript\n" in second)
        check("episode 1\tNOTES\t5\t1\tscript\t24\t15000\t47\t15047\t12000000\tOK\n" in first)
        check("episode 2\tNOTHING\t0\t0\tno speech\t40\t0\t0\t0\t12000000\tOK\n" in first)
        check("season\tNOTHING\t0\t0\tno speech\t24\t0\t47\t47\t16000000\tOK\n" in first)
        check("season\tNOTES\t72\t1\tscript\t40\t360000\t0\t360000\t8000000\tOK\n" in second)
        check(text.lines().count { it.startsWith("episode ") } == 27)
        check(checked(source, emptyMap(), command + "--release").first == 2)
    }

    @Test fun rejectVoiceFilesUsedAsVisualAssetsBeforePricing() {
        fixture()
        val root = temp.root.toPath()
        val title = Files.readString(root.resolve("title.toml"))
        val cast = Files.readString(root.resolve("cast.toml"))
        val binding = "seasons/z/e1.bind.toml"
        write(binding, Files.readString(root.resolve(binding)).substringBefore("[[stage]]"))
        fun price(): Pair<Int, String> {
            val source = read()
            return checked(source, emit(source))
        }
        write("title.toml", "phone.indicators=[{icon=\"status-microphone\",label=\"Mic\"}]\n$title")
        val (code, text) = price()
        check(code == 0 && "episode 1\tNOTHING\t0\t0\tno speech\t24\t0\t0\t0\t12000000\tOK" in text)
        write("title.toml", "cover=\"note\"\n$title")
        val cover = price()
        write("title.toml", title)
        write("cast.toml", cast.replace("name=\"A\"", "name=\"A\",avatar=\"note\""))
        val avatar = price()
        for ((exit, output) in listOf(cover, avatar)) {
            check(exit == 1 && output.startsWith("Invalid") && output.lineSequence().count { it.isNotBlank() } == 1) {
                listOf(cover, avatar).map { (status, report) ->
                    status to report.lineSequence().firstOrNull { it.startsWith("episode 1\tNOTHING") }
                }
            }
        }
    }

    @Test fun rejectVoiceFromOutsideDeclaredChatBeforeQuotingAnySeason() {
        fixture()
        val root = temp.root.toPath()
        val story = "seasons/a/e1.story"
        val lines = Files.readString(root.resolve(story))
        val cast = Files.readString(root.resolve("cast.toml"))
            .replace("name=\"A\"}", "name=\"A\"},{id=\"other\",name=\"B\"}")
        fun price(sender: String, members: String, misplaced: Int, extra: String = ""): Pair<Int, String> {
            write("cast.toml", cast.replace("[\"me\",\"speaker\"]", members))
            write(story, lines.replace("10:00 A:", "10:00 $sender:").replace("! 1", "$extra! 1"))
            val source = read()
            return checked(source, emit(source, misplaced))
        }
        val (player, own) = price("ME", "[\"speaker\"]", 0)
        check(player == 0 && "me\tNOTES\t72\t1\tscript\n" in own)
        val (open, known) = price("B", "[]", 0)
        check(open == 0 && "other\tNOTES\t72\t1\tscript\n" in known)
        val members = "[\"me\",\"speaker\"]"
        val (plain, allowed) = price("A", members, 1, "10:01 B: next\n")
        check(plain == 0 && "speaker\tNOTES\t72\t1\tscript\n" in allowed)
        val (exit, text) = price("B", members, 2)
        check(exit == 1 && text.startsWith("Invalid") && text.lineSequence().count { it.isNotBlank() } == 1) {
            exit to text.lineSequence().filter { it.startsWith("season ") || it.startsWith("other\tNOTES") }.toList()
        }
    }

    @Test fun laterVoiceAndTranscriptWarningsDoNotBlameTheFirstSeason() {
        fixture()
        val root = temp.root.toPath()
        val path = "seasons/a/e1.story"
        val header = Files.readString(root.resolve(path)).substringBefore("10:00")
        write("cast.toml", Files.readString(root.resolve("cast.toml"))
            .replace("name=\"A\"}", "name=\"A\"},{id=\"other\",name=\"B\"}"))
        val outside = ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD
        val unpaired = ProblemCode.SEMANTIC_VOICE_NO_TRANSCRIPT
        fun price(sender: String, quote: String, vararg sites: Pair<Int, ProblemCode>): Pair<Int, String> {
            write(path, "${header}10:00 $sender: [voice note, 1.12]\n# gap\n10:00 $quote: \"two\"\n! 1\n")
            val source = read()
            val files = emit(source) { problems ->
                val warnings = problems.filter { it.code == outside || it.code == unpaired }
                val expected = sites.map { (line, code) -> SourceRef(path, line) to code }
                check(warnings.all { it.severity == Severity.WARNING } && warnings.size == expected.size &&
                    warnings.map { it.ref to it.code }.toSet() == expected.toSet()) { warnings }
            }
            return checked(source, files)
        }
        val (code, report) = price("A", "A")
        check(code == 0 && "speaker\tNOTES\t72\t1\tscript\n" in report.substringAfter("season 2\n", ""))
        val mismatched = price("A", "B", 3 to unpaired, 5 to outside)
        val excluded = price("B", "B", 3 to outside, 5 to outside)
        for ((status, message) in listOf(mismatched, excluded)) {
            check(status == 1 && message.lines().filter { it.isNotBlank() } ==
                listOf("Invalid speech or media inventory for selected title")) { listOf(mismatched, excluded) }
        }
    }

    @Test fun selectedRosterAndFreshBuildRejectCoOmissionsAndUnsupportedRolesBeforeOutput() {
        fixture()
        val source = read()
        val files = emit(source)
        fun invalid(input: Map<String, ByteArray>, title: TitleSource = source) {
            val (exit, text) = checked(title, input)
            check(exit == 1 && text.lines().count { it.isNotEmpty() } == 1 && '\t' !in text)
        }
        for (key in files.keys) invalid(files - key)
        val bytes = files.getValue("z/e01.pack")
        invalid(files + ("z/e03.pack" to bytes))
        invalid(files + ("a/e01.pack" to bytes))
        invalid(files + ("z/e01.pack" to bytes.copyOf(11)))
        invalid(files + ("z/e01.pack" to bytes.copyOf().apply { this[4] = (this[4].toInt() xor 1).toByte() }))
        val title = temp.root.toPath().resolve("title.toml")
        val original = Files.readString(title)
        write("title.toml", original.replace("version=7", "version=8"))
        invalid(files)
        invalid(files, read())
        write("title.toml", original.replace("id=\"sample\"", "id=\"other\""))
        invalid(files, read())
        write("title.toml", original)
        write("sounds.toml", Files.readString(temp.root.toPath().resolve("sounds.toml")) +
            "\n[tension]\nfile=\"audio/voice/e1/note.ogg\"\n")
        invalid(emit(read()))
    }

    private fun run(seasons: Map<Int, Season>, args: Array<String> = command): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeVoice(args, seasons, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    private fun checked(
        season: Season,
        selected: Map<Int, Set<Asset>>,
        expected: Map<Int, EpisodeMedia>,
    ): Pair<Int, String> {
        val binding = VoiceBinding("sample", 1, "intro", 1, expected.keys.associateWith { it.toString().repeat(64) })
        val bytes = ByteArrayOutputStream()
        val packs = mapOf(1 to VoicePack(binding, season, selected))
        val sources = mapOf(1 to VoiceSource(binding.copy(), expected))
        val code = PrintStream(bytes).use { sizeVoice(command, packs, sources, it) }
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
        val base = Asset("base", "audio", 11_999_997, "a".repeat(64))
        val voice = Asset("v", "voice", 900, "b".repeat(64))
        val other = Asset("other", "image", 4_000_000, "c".repeat(64))
        val media = MediaBudget(mapOf(1 to listOf(base, voice), 2 to listOf(other)))
        val report = Season(media, mapOf(1 to listOf(call.copy(profileMs = 1)), 2 to emptyList()))
        val source = mapOf(1 to EpisodeMedia(setOf(base, voice), setOf(base)), 2 to EpisodeMedia(setOf(other), emptySet()))
        val (code, text) = checked(report, mapOf(1 to setOf(base), 2 to emptySet()), source)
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
            // This fixture assigns every cue and generic audio path to background use, every voice to speech.
            val background = files.filter { it == bed || it == distinct || it == audio }.toSet()
            val source = mapOf(
                1 to EpisodeMedia(files.toSet() + base, files.filter { it.kind != "voice" }.toSet()),
                2 to EpisodeMedia(setOf(other, voice), emptySet()),
            )
            val (code, text) = checked(season, mapOf(1 to background, 2 to emptySet()), source)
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

    @Test fun retainOneMeasuredBedOnlyInEpisodesThatSelectIt() {
        val tone = Asset("assets/audio/voice/e1/tone.ogg", "voice", 47,
            "e7f86d3f77270e4c052531f123075a01091833a54d0e401f85e2fa22202b467f")
        val bed = setOf(tone)
        val none = emptySet<Asset>()
        val heard = listOf(one.copy(noteTag = "0.01", lines = 1))
        val media = MediaBudget(mapOf(
            1 to listOf(tone, tone), 2 to listOf(tone), 3 to listOf(tone), 4 to emptyList(),
        ))
        val season = Season(media, mapOf(1 to heard, 2 to emptyList(), 3 to heard, 4 to emptyList()))
        val selected = mapOf(1 to bed, 2 to bed, 3 to none, 4 to none)
        val source = mapOf(
            1 to EpisodeMedia(bed, bed), 2 to EpisodeMedia(bed, bed),
            3 to EpisodeMedia(bed, none), 4 to EpisodeMedia(none, none),
        )
        val report = checkNotNull(VoiceWeight.report(season, selected, source))
        val costs = report.lineSequence().map { it.split('\t') }.filter { it.size == 11 && it[0] != "scope" }.toList()
        check(costs.size == 45)
        val base = mapOf("episode 1" to 47L, "episode 2" to 47L, "episode 3" to 0L, "episode 4" to 0L, "season" to 94L)
        for (row in costs) {
            val seconds = when {
                row[1] == "NOTHING" -> 0
                row[0] == "season" -> 2
                row[0] == "episode 1" || row[0] == "episode 3" -> 1
                else -> 0
            }
            val projected = seconds * 125L * row[5].toLong()
            val kept = base.getValue(row[0])
            check(row[6].toLong() == projected && row[7].toLong() == kept && row[8].toLong() == kept + projected)
        }
        check(media.total == 141L)
        val legacy = checkNotNull(VoiceWeight.report(season))
        check(run(mapOf(1 to season)).first == 1)
        check(checked(season, selected, source) == (0 to "season 1\n$report"))
        check("season\tNOTHING\t0\t0\tno speech\t24\t0\t0\t0\t32000000\tOK" in legacy)
    }

    @Test fun rejectWrongEpisodeRolesAndIncompleteMeasuredRosters() {
        val clip = Asset("voice", "voice", 1, "a".repeat(64))
        val image = Asset("still", "image", 2, "b".repeat(64), 1)
        val files = listOf(clip, image)
        val budget = MediaBudget(mapOf(1 to files, 2 to files, 3 to emptyList()))
        val season = Season(budget, mapOf(1 to emptyList(), 2 to emptyList(), 3 to emptyList()))
        val none = emptySet<Asset>()
        val audio = setOf(clip)
        val selected = mapOf(1 to audio, 2 to none, 3 to none)
        val first = EpisodeMedia(files.toSet(), audio)
        val source = mapOf(1 to first, 2 to first.copy(retainedAudio = none), 3 to EpisodeMedia(none, none))
        check(VoiceWeight.report(season, selected, source) != null)
        check(VoiceWeight.report(season, selected + mapOf(1 to none, 2 to audio), source) == null)
        check(VoiceWeight.report(season, selected - 3, source) == null)
        check(VoiceWeight.report(season, selected, source - 3 + (4 to EpisodeMedia(none, none))) == null)
        check(VoiceWeight.report(season, selected, source + (1 to first.copy(uses = audio))) == null)
        for (wrong in listOf(image, clip.copy(path = "alias"), clip.copy(size = 2), clip.copy(kind = "cue"))) {
            val bad = setOf(wrong)
            val declared = source + (1 to first.copy(retainedAudio = bad))
            check(VoiceWeight.report(season, selected + (1 to bad), declared) == null)
        }
    }

    @Test fun requireMatchingIdentityAndCompleteRolesBeforePrinting() {
        val clip = Asset("bed", "voice", 47, "c".repeat(64))
        val season = single.copy(media = MediaBudget(mapOf(1 to listOf(clip))))
        val id = VoiceBinding("sample", 1, "intro", 1, mapOf(1 to "a".repeat(64)))
        val next = id.copy(season = "next", number = 2, digests = mapOf(1 to "b".repeat(64)))
        val start = VoicePack(id, single, mapOf(1 to emptySet()))
        val end = VoicePack(next, season, mapOf(1 to setOf(clip)))
        val first = VoiceSource(id, mapOf(1 to EpisodeMedia(emptySet(), emptySet())))
        val last = VoiceSource(next, mapOf(1 to EpisodeMedia(setOf(clip), setOf(clip))))
        fun invalid(pack: VoicePack, source: VoiceSource?) {
            val bytes = ByteArrayOutputStream()
            val sources = if (source == null) mapOf(1 to first) else mapOf(1 to first, 2 to source)
            val code = sizeVoice(command, mapOf(2 to pack, 1 to start), sources, PrintStream(bytes))
            check(code == 1 && bytes.toString(Charsets.UTF_8).lines().filter { it.isNotEmpty() }.single()
                .startsWith("Invalid"))
        }
        invalid(end, null)
        invalid(end.copy(retainedAudio = emptyMap()), last)
        invalid(end.copy(retainedAudio = mapOf(1 to emptySet())), last)
        invalid(end, last.copy(expected = emptyMap()))
        invalid(end.copy(season = season.copy(episodes = mapOf(1 to listOf(call.copy(profileMs = null))))), last)
        for (wrong in listOf(
            next.copy(title = "other"), next.copy(edition = 2), next.copy(season = "other"), next.copy(number = 1),
            next.copy(digests = id.digests),
        )) invalid(end, last.copy(binding = wrong))
        for (wrong in listOf(
            next.copy(title = "other"), next.copy(edition = 2), next.copy(season = "intro"),
            next.copy(digests = emptyMap()), next.copy(digests = mapOf(1 to "bad")),
        )) invalid(end.copy(binding = wrong), last.copy(binding = wrong))
        val (exit, text) = run(mapOf(2 to season, 1 to single))
        check(exit == 1 && "OK" !in text && !text.startsWith("season"))
    }

    @Test fun profileMillisecondsStayExactOrRejectTheEntireQuote() {
        // Two words at 150 wpm with two Int.MAX_VALUE stop pauses. Narrowing would leave just 798 ms.
        val duration = 4_294_968_094L
        fun quote(vararg lines: Speech) = run(mapOf(1 to single, 2 to Season(empty, mapOf(1 to lines.toList()))))
        val (code, text) = quote(Speech("d", Kind.CALL, profileMs = duration))
        check(code == 0)
        check("1\tCALL\t4294968.094\t1\testimated (profile)\n" in text)
        check("d\tEVERYTHING\t4294968.094\t1\testimated (profile + script)\n" in text)
        check("episode 1\tEVERYTHING\t4294968.094\t1\testimated (profile + script)\t24\t" +
            "12884904282\t0\t12884904282\t12000000\tOVER\n" in text)
        val rejected = 1 to "Invalid speech or media inventory or rates for season 2\n"
        for (ms in listOf(Long.MIN_VALUE, -1L, 0L, Long.MAX_VALUE)) {
            check(quote(call.copy(profileMs = ms)) == rejected)
        }
        check(quote(call, call.copy(profileMs = Long.MAX_VALUE)) == rejected)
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
