package studio.engine.query

import studio.engine.director.silent
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.membershipText

/** A notification and its eventual row use the same structured fields. Never quote a raw event. */
internal fun Cast.eventText(
    item: Item,
    labels: Map<String, String>,
): String? =
    when (item) {
        is Item.Pill -> pillText(item, labels)
        is Item.Deleted -> words(labels).text(LexKeys.CHAT_DELETED)
        is Item.PinDrop -> words(labels).text(LexKeys.EVIDENCE_TITLE)
        is Item.CardEarned -> item.text
        else -> null
    }

private fun Cast.pillText(
    item: Item.Pill,
    labels: Map<String, String>,
): String? {
    val event = item.event
    val fields = event.fields
    return when {
        event.kind.startsWith("group.") -> {
            membershipText(event, words(labels))
        }

        event.kind.startsWith("call.") -> {
            item.callText(words(labels))
        }

        event.kind == LexKeys.LIVE_DELAYED -> {
            item.delayText(words(labels))
        }

        event.kind == "draft.deleted" || item.silent -> {
            null
        }

        event.kind == "msg.deleted" -> {
            words(labels).text(LexKeys.CHAT_DELETED)
        }

        event.kind == "msg.media" -> {
            fields["desc"] ?: words(labels).text(LexKeys.NOTICE_MEDIA)
        }

        else -> {
            item.registeredText(labels)
        }
    }
}

private fun Item.Pill.registeredText(labels: Map<String, String>): String? {
    val fields = event.fields
    val name = if (event.kind == "msg.private") "private" else event.kind
    val key = "chat.event.$name"
    val raw = fields["label"] ?: fields["text"]
    if (key !in labels && name !in builtInEvents) return raw
    return words(labels).text(key, *fields.toList().toTypedArray())
}

private val builtInEvents = setOf("private", "recorder.on", "recorder.off")

internal fun words(labels: Map<String, String>): Lexicon =
    if (labels.isEmpty()) Lexicons.defaults else Lexicon.layered(Lexicons.defaults, Lexicon(labels))

private fun Item.Pill.delayText(lexicon: Lexicon): String? {
    val fields = event.fields
    val typed = StoryClock.parse(fields["typed"].orEmpty()).getOrNull() ?: return fields["text"]
    val sent = at?.clock ?: return fields["text"]
    return lexicon.text(
        LexKeys.LIVE_DELAYED,
        "count" to (fields["n"]?.toIntOrNull()?.coerceAtLeast(ONE) ?: ONE).toString(),
        "typed" to typed.format(),
        "sent" to sent.format(),
    )
}

private fun Item.Pill.callText(lexicon: Lexicon): String? {
    val fields = event.fields
    val detail =
        when (event.kind) {
            "call.missed" -> {
                val count = fields["n"]?.toIntOrNull() ?: ONE
                val key = if (count > ONE) LexKeys.CALL_MISSED_COUNT else LexKeys.CALL_MISSED
                lexicon.text(key, "count" to count.toString())
            }

            "call.dialing" -> {
                lexicon.text(LexKeys.CALL_DIALING)
            }

            "call.ended" -> {
                callLength(fields["dur"]) ?: return fields["label"]
            }

            else -> {
                return fields["label"]
            }
        }
    val time = at?.clock ?: return detail
    return "$detail · ${time.format()}"
}

private fun callLength(duration: String?): String? {
    if (duration == null || !duration.endsWith(" sec")) return null
    val minutes = duration.substringBefore(" min ").toIntOrNull() ?: return null
    val seconds = duration.substringAfter(" min ").removeSuffix(" sec").toIntOrNull() ?: return null
    val total = (minutes.toLong() * MINUTE + seconds).coerceAtLeast(MIN_DURATION)
    return "${total / MINUTE}:${(total % MINUTE).toString().padStart(DIGITS, '0')}"
}

private const val MIN_DURATION = 0L
private const val ONE = 1
private const val MINUTE = 60L
private const val DIGITS = 2
