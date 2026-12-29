package studio.services.core

import java.nio.ByteBuffer
import java.util.HexFormat
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.platform.exit.*
import studio.script.model.Skill
import studio.services.core.config.Config
import studio.services.core.consent.*
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.*
import studio.services.net.telemetry.*
import studio.ui.hub.first.*

// The fixture encoders bridge absent production codecs. Expected bytes below never invoke these encoders.
private fun BatchId.hex(): String =
    HexFormat.of().formatHex(ByteBuffer.allocate(16).putLong(high).putLong(low).array())

private fun usageBytes(batch: Batch) = with(batch) {
    val rows = events.joinToString(",", transform = EventJson::encode)
    ("""{"id":"${id.hex()}","day":$day,"appVersion":$appVersion,"titleVersion":$titleVersion,""" +
        """"language":"$language","events":[$rows]}""").encodeToByteArray()
}

private fun crashBytes(report: CrashReport, id: BatchId, day: Int) = with(report.context) {
    val frames = report.frames.joinToString(",") { "\"$it\"" }
    ("""{"id":"${id.hex()}","day":$day,"appVersion":$appVersion,"buildId":$buildId,"model":"$model",""" +
        """"systemVersion":$systemVersion,"tier":"$tier","safeMode":$safeMode,"kind":"${report.kind}",""" +
        """"exception":"${report.exception}","frames":[$frames],"otherFrames":${report.otherFrames},""" +
        """"title":"$title","episode":$episode}""").encodeToByteArray()
}

class PrivacyGateTest {
    private val tables = listOf("xxMockLineABCDefyy", "zzMockCastABCDefqq", "Synthetic🌱Table")
    private val fragments = tables.flatMap { text ->
        text.codePoints().toArray().asList().windowed(12).map { String(it.toIntArray(), 0, 12) }
    }.toSet()

    private fun verify(bytes: ByteArray, expected: String, player: String) {
        require(bytes.size in 1..32768) { "size" }
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        require(player !in text) { "player" }
        require(fragments.none { it in text }) { "table" }
        require(text == expected) { "wire" }
    }

    @Test fun syntheticSeasons() {
        repeat(1000) { seed ->
            season(seed, ImproveCard(true, true, AgeAnswer.Adult))
            season(seed, ImproveCard(false, false, AgeAnswer.Adult))
            season(seed, ImproveCard(true, true, AgeAnswer.Under18))
        }
    }

    @Test fun purposesAreIndependentAndSamplingNeverGrantsPermission() {
        season(7, ImproveCard(true, false, AgeAnswer.Adult))
        season(7, ImproveCard(false, true, AgeAnswer.Adult))
        season(7, ImproveCard(true, true, AgeAnswer.Adult), sampling = 0f)
    }

    private fun season(seed: Int, card: ImproveCard, sampling: Float = 1f) {
        val rng = Random(seed)
        val player = "fixture-player-$seed"
        val title = if (seed % 2 == 0) "SampleA" else "SampleB"
        val language = if (seed % 3 == 0) "Hi" else "En"
        val usage = card.usage && card.age == AgeAnswer.Adult
        val diagnostics = card.diagnostics && card.age == AgeAnswer.Adult
        val config = Config(1, emptyMap(), sampling, emptyMap(), null)
        val day = 17
        val disk = object : QueueFile {
            var data = byteArrayOf()
            override fun read() = data.copyOf()
            override fun replace(bytes: ByteArray) { data = bytes.copyOf() }
            override fun reportCorruptSnapshot() = error("corrupt queue")
        }
        val settings = JournaledForgetSettings({ false }, {})
        val queue = settings.queue(disk) { day }
        val consent = AppConsentStore(ConsentSettings(), { 1 }, { day }, queue::clear)
        val captured = mutableListOf<Pair<String, ByteArray>>()
        val expected = mutableListOf<Pair<String, String>>()
        val references = mutableListOf<String>()
        fun nextId() = BatchId(rng.nextLong(), rng.nextLong())
        fun reference(id: BatchId): String = String.format(Locale.ROOT, "%016x%016x", id.high, id.low)
        fun capture(route: String, body: ByteArray): Int {
            captured += route to body.copyOf()
            return 204
        }
        var clock = 0L
        fun window() = SendWindow(clock, true, false, true, settings.deletionPending)
        val gate = UsageGate { it() }
        val sender = BatchSender(queue, consent, ::window, gate, { capture("/usage", it) })
        var quota = CrashQuota()
        val crash = CrashSender(CrashBuild.Release, queue, consent, { day }, ::window, { quota }, { quota = it },
            { purpose ->
                check(purpose == Diagnostics)
                gate
            }, ::crashBytes, { capture("/crash", it) })
        var page = ShareWindow(TitleId.valueOf(title), 2, 1, day, true, true, true, true, false)
        val shares = ChoiceShares(consent, { page }) {
            capture("GET", it.encodeToByteArray())
            null
        }
        var id = BatchId(0, 0)
        val mapper = EventMapper(DailySample(), Random(seed + 1000)::nextFloat) { id }
        var asked = false
        for (episode in 1..4) {
            val prompt = FirstQuestions().next(title, true, false, consent.minor) { question, _ ->
                if (question != FirstQuestion.Improve || asked) AskResult.AlreadyAsked else {
                    asked = true
                    AskResult.Recorded
                }
            }
            if (episode == 1) {
                check(prompt == FirstQuestion.Improve)
                when (val answer = checkNotNull(card.answer(true))) {
                    ImproveAnswer.Minor -> consent.answerMinor()
                    is ImproveAnswer.Choices -> {
                        if (answer.usage) consent.grant(Usage, answer.adult) else consent.decline(Usage)
                        if (answer.diagnostics) consent.grant(Diagnostics, answer.adult)
                        else consent.decline(Diagnostics)
                    }
                }
                crash.start(1)
            } else check(prompt == null)
            val choice = rng.nextInt(2)
            val missed = rng.nextInt(8)
            val hints = rng.nextInt(16)
            val options = rng.nextBoolean()
            val skill = if (rng.nextBoolean()) "Choose" else "Proof"
            val question = PackQuestion(907, Skill.valueOf(skill), listOf(701, 906))
            val answer = Answer(907, missed, hints, options, 25, question.optionKeys[choice])
            val record = EpisodeRecord(page.title, episode, listOf(question), listOf(answer),
                setOf(Comfort.Captions), 60)
            id = nextId()
            if (consent.state(Usage) is ConsentState.Granted) {
                val batch = mapper.map(record, day, config.sampling, 1, 2, ReportLanguage.valueOf(language))
                if (batch != null) check(queue.append(Usage, batch.id, usageBytes(batch)))
            }
            clock += 300_000
            sender.trigger()
            if (usage && sampling == 1f) {
                val ref = reference(id)
                references += ref
                val common = """{"title":"$title","episode":$episode,"kind":"""
                expected += "/usage" to ("""{"id":"$ref","day":17,"appVersion":1,"titleVersion":2,""" +
                    """"language":"$language","events":[$common"began"},$common"answered","ordinal":1,""" +
                    """"skill":"$skill","missBucket":${minOf(missed, 3)},"hintSteps":$hints,""" +
                    """"usedOptions":$options,"timeBucket":2},$common"decision","ordinal":1,"option":$choice},""" +
                    """$common"comfort","setting":"Captions"},$common"ended","lengthBucket":4}]}""")
            }
            page = page.copy(episode = episode)
            shares.percentage(DecisionMade(page.title, episode, 1, choice))
            if (usage) expected += "GET" to "/shares/$title/2/$episode.json"
        }
        val context = CrashContext(1, 2, CrashModel.SampleModel, 34, CrashTier.Low, false, CrashTitle.valueOf(title), 4)
        val stack = listOf(
            StackTraceElement("studio.sample.Main", "run", "$player/${tables[0]}", 19),
            StackTraceElement("foreign.Class", tables[1], player, 21)
        )
        val exit = ExitRecord(ExitKind.Crash, day, tables)
        val scrubbed = checkNotNull(CrashReport.scrub(context, exit, "SampleException", stack))
        val reportId = nextId()
        assertEquals(diagnostics, crash.incident(1, reportId, scrubbed))
        // Simulate old bytes reappearing after refusal. Neither sender may trust the queue as permission.
        if (!usage) {
            check(queue.append(Usage, nextId(), byteArrayOf(1)))
            clock += 300_000
            sender.trigger()
        }
        if (!diagnostics) check(queue.append(Diagnostics, nextId(), byteArrayOf(2)))
        crash.start(2)
        if (diagnostics) {
            val ref = reference(reportId)
            references += ref
            expected += "/crash" to ("""{"id":"$ref","day":17,"appVersion":1,"buildId":2,"model":"SampleModel",""" +
                """"systemVersion":34,"tier":"Low","safeMode":false,"kind":"Crash","exception":"SampleException",""" +
                """"frames":["studio.sample.Main.run"],"otherFrames":1,"title":"$title","episode":4}""")
        }
        ForgetRequest(queue, settings, consent, { true }) { capture("/delete", encodeDeletion(it)) == 204 }.request()
        if (references.isNotEmpty()) {
            val ids = references.joinToString(",") { "\"$it\"" }
            expected += "/delete" to """{"ids":[$ids]}"""
        }
        assertEquals("seed $seed", expected.map { it.first }, captured.map { it.first })
        for (i in captured.indices) verify(captured[i].second, expected[i].second, player)
        check(disk.data.isEmpty())
    }

    @Test fun mutationControls() {
        val valid = """{"kind":"began"}"""
        fun rejected(reason: String, payload: String, expected: String = payload) {
            val failure = assertThrows(IllegalArgumentException::class.java) {
                verify(payload.encodeToByteArray(), expected, "player-ref")
            }
            assertEquals(reason, failure.message)
        }
        rejected("wire", """{"kind":"began","extra":1}""", valid)
        rejected("wire", """{"kind":"free"}""", valid)
        rejected("wire", """{"kind":"began","kind":"began"}""", valid)
        rejected("player", "xxplayer-refxx")
        rejected("table", "MockLineABCDef".takeLast(12))
        rejected("table", "MockCastABCDef".take(12))
        rejected("table", "nthetic🌱Tabl")
        verify("x".repeat(32768).encodeToByteArray(), "x".repeat(32768), "player-ref")
        rejected("size", "x".repeat(32767) + "é")
    }
}
