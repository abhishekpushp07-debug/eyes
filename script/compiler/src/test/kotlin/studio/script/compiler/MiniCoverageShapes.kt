package studio.script.compiler

import studio.kernel.Split
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.SpeakerResolver
import studio.script.compiler.resolve.ThreadTable
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest

internal class MiniCoverageShapes(
    private val manifest: TitleManifest,
    private val cast: Cast,
    private val threads: ThreadTable,
) {
    private val ledger = manifest.apps.single { it.kind == "ledger" }.label
    private val recorder = manifest.apps.single { it.kind == "recorder" }.label
    private val external = manifest.apps.filter { it.kind == "external" }.map { it.label }
    private val cards = manifest.cardSeries.map { Regex(it.pattern) }
    private val meters = manifest.meters.flatMap { listOf(it.up, it.down) }.toSet()

    fun eventKind(text: String): String {
        val body = text.replaceFirst(clockPrefix, "")
        return when {
            cards.any { it.matches(body) } -> "card"
            body == "$ledger · your day page" -> "ledger.open"
            body.startsWith("$ledger synced · ") -> "ledger.synced"
            body == "$recorder · on" || body.startsWith("$recorder · on · ") -> "recorder.on"
            body.startsWith("$recorder · stopped · ") -> "recorder.off"
            external.any { body.startsWith("$it · ") } -> "app.notice"
            else -> eventPatterns.entries.firstOrNull { it.value.matches(body) }?.key ?: "narration"
        }
    }

    fun choice(
        item: Item.Choice,
        context: Context,
    ): MiniChoiceShape {
        val proof = item.options.any { it.pins.isNotEmpty() }
        val tool = item.prompt.substringBefore(" · ").takeIf { manifest.vocab.toolFor(item.prompt) != null }
        val presented =
            when {
                proof -> "proof"
                tool != null -> "tool"
                context is Context.InThread && item.prompt in manifest.vocab.replyPrompts -> "reply"
                else -> "card"
            }
        val mode =
            if (commits(item.options, proof)) {
                "commit"
            } else if (proof) {
                "patience"
            } else {
                "retry"
            }
        val facts =
            buildSet {
                add("present.$presented")
                add("resolve.$mode")
                if (proof) add("proof.$mode")
                if (tool != null) add("tool.$tool")
            }
        return MiniChoiceShape(facts, presented == "reply")
    }

    private fun commits(
        options: List<Option>,
        proof: Boolean,
    ): Boolean =
        if (proof) {
            options.any { it.result != OptionResult.RIGHT && setsFlag(it) }
        } else {
            options.none { it.result == OptionResult.WRONG } ||
                options.any { it.result != OptionResult.WRONG && setsFlag(it) }
        }

    private fun setsFlag(option: Option): Boolean = option.tokens.any { it !in meters }

    fun outcome(
        option: Option,
        context: Context,
    ): Set<String> =
        buildSet {
            val beats = Split.outsideQuotes(option.outcome).value
            if (beats.size < option.outcome.split(" · ").count { it.isNotBlank() }) add("outcome.quoted-separator")
            for (beat in beats) add("outcome.${beatKind(beat, context)}")
        }

    private fun beatKind(
        beat: String,
        context: Context,
    ): String {
        val alias =
            spoken.matchEntire(beat)?.destructured?.component1()?.takeIf {
                it == "You" || SpeakerResolver.speaker(it, manifest, cast) != null
            }
        return when {
            alias == "You" -> "say.me"
            alias != null -> if (maySpeak(alias, context)) "say" else "narration.foreign"
            continuation.matches(beat) -> "say.cont"
            delayed.matches(beat) -> "say.led"
            eventKind(beat) in systemBeats -> "sys"
            else -> "narration"
        }
    }

    private fun maySpeak(
        alias: String,
        context: Context,
    ): Boolean {
        val member = SpeakerResolver.speaker(alias, manifest, cast) ?: return false
        val thread = (context as? Context.InThread)?.let { threads.threads[it.id] } ?: return false
        return thread.kind == ThreadKind.GROUP || member in thread.members
    }

    private companion object {
        val clockPrefix = Regex("""^\d{1,2}:\d{2} · """)
        val spoken = Regex("""([^:"]+): "[^"]*"(?: [^"]+)?""")
        val continuation = Regex(""""[^"]*"(?: [^"]+)?""")
        val delayed = Regex("""[^":]*\blater\b[^":]*: "[^"]*"""")
        val systemBeats =
            setOf(
                "typing.start",
                "typing.stop",
                "presence.seen",
                "presence.online",
                "ride.shared",
                "ride.update",
                "msg.deleted",
            )

        // These shapes cover the source forms exercised by the fixture. Event lowering follows this phase.
        val eventPatterns =
            mapOf(
                "typing.start" to "(?:.+ is|You are) typing…",
                "typing.stop" to "typing stopped",
                "presence.seen" to ".+ · last seen .+",
                "presence.online" to ".+ · online",
                "group.created" to ".+ created this group · .+",
                "group.joined" to ".+ joined using this group's invite link",
                "group.added" to ".+ added .+",
                "group.removed" to ".+ removed .+",
                "group.left" to ".+ left",
                "msg.deleted" to "This message was deleted",
                "msg.private" to ".+ sent you a private message",
                "msg.media" to ".+ sent a (?:photo|document)(?: · .+)?",
                "msg.delayed" to """\d+ message · typed [\d.]+ · sent now, .+""",
                "call.missed" to """(?:Missed voice call · .+ · [\d.]+|\d+ missed voice calls · .+)""",
                "call.dialing" to "Calling · .+ · ringing",
                "call.ended" to """.+ call ended · .+ · \d+ min \d+ sec(?: · .+)?""",
                "reminder" to "Reminder · \".+\"",
                "draft.deleted" to """Draft, deleted at [\d.]+ · ".+"""",
                "ride.shared" to """.+ shared a ride with you: ".+"\.?""",
                "ride.update" to "Ride shared by .+ · \".+\"",
                "perm.request" to ".+ wants permission · .+",
                "banners" to "Banners over whatever you have open: .+",
                "email" to """From \S+@\S+, [^·]+ · ".+"""",
                "location" to "You are at .+",
            ).mapValues { (_, pattern) -> Regex(pattern) }
    }
}

internal data class MiniChoiceShape(
    val facts: Set<String>,
    val reply: Boolean,
) {
    fun speech(option: Option): String =
        when {
            Regex(""": "[^"]+"""").containsMatchIn(option.label) -> "quoted"
            reply -> "label"
            else -> "none"
        }
}
