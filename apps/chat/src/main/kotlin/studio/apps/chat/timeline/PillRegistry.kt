package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import studio.apps.chat.media.RIDE_UPDATE
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.Lexicons

internal enum class PillKind(
    val wire: String,
) {
    MEMBERSHIP("membership"),
    DELETED("deleted"),
    THIRD_PARTY_MEDIA("media"),
    DELAYED("delayed"),
    CALL("call"),
    REMINDER("reminder"),
    RIDE("ride"),
    LEDGER_OPEN("ledger.open"),
    LEDGER_SYNC("ledger.sync"),
    PERMISSION("permission"),
    RECORDER_ON("recorder.on"),
    RECORDER_OFF("recorder.off"),
    NOTICE("notice"),
    CARD("card"),
    PRIVATE_MESSAGE("private"),
}

internal data class PillEvent(
    val kind: String,
    val rawText: String,
    val fields: Map<String, String> = emptyMap(),
)

@Immutable
internal data class PillContent(
    val text: String,
    val glyph: String? = null,
    val generic: Boolean = false,
)

internal fun interface PillFormatter {
    fun format(event: PillEvent): PillContent
}

/** Scoped to a title. Registration returns a new registry so a different title cannot inherit overrides. */
@Stable
internal class PillRegistry private constructor(
    private val formatters: Map<String, PillFormatter>,
) {
    fun register(
        kind: String,
        formatter: PillFormatter,
    ): PillRegistry = PillRegistry(formatters + (kind to formatter))

    fun format(event: PillEvent): PillContent =
        formatters[event.kind]?.format(event) ?: PillContent(event.rawText, generic = true)

    companion object {
        private data class EventDefault(
            val text: String,
            val kind: PillKind? = null,
            val detailField: String? = null,
        )

        private val icons =
            mapOf(
                PillKind.CALL to "phone",
                PillKind.DELAYED to "clock",
                PillKind.REMINDER to "clock",
            )

        private val defaults =
            mapOf(
                "perm.request" to EventDefault("Access requested", PillKind.PERMISSION),
                "recorder.on" to EventDefault("Recording started", PillKind.RECORDER_ON),
                "recorder.off" to EventDefault("Recording stopped", PillKind.RECORDER_OFF),
                "msg.deleted" to EventDefault(Lexicons.defaults.text(LexKeys.CHAT_DELETED), PillKind.DELETED),
                "msg.private" to EventDefault("Private message", PillKind.PRIVATE_MESSAGE),
                "email" to EventDefault("Email received", detailField = "body"),
                RIDE_UPDATE to EventDefault("Ride updated", PillKind.RIDE, "status"),
            )
        private val field = Regex("""\{([^{}]+)\}""")
        private const val FIELD_NAME = 1

        fun standard(
            lexicon: Lexicon,
            glyphs: Map<PillKind, String> = icons,
        ): PillRegistry {
            val entries =
                PillKind.entries.associate { kind ->
                    val key = "chat.event.${kind.wire}"
                    val glyph = glyphs[kind]
                    kind.wire to
                        PillFormatter { event ->
                            val label = lexicon.text(key, *event.fields.toList().toTypedArray())
                            if (label == "<$key>") PillContent(event.rawText) else PillContent(label, glyph)
                        }
                }
            return PillRegistry(entries + wireFormatters(lexicon, glyphs))
        }

        private fun wireFormatters(
            lexicon: Lexicon,
            glyphs: Map<PillKind, String>,
        ): Map<String, PillFormatter> {
            val terms = lexicon.snapshot()
            return defaults.mapValues { (wire, words) ->
                val kind = words.kind
                val templates =
                    listOfNotNull(
                        "chat.event.$wire",
                        kind?.let { "chat.event.${it.wire}" },
                        LexKeys.CHAT_DELETED.takeIf { kind == PillKind.DELETED },
                    ).mapNotNull { key ->
                        terms[key]?.takeIf { it.isNotBlank() }?.let { template ->
                            key to field.findAll(template).map { it.groupValues[FIELD_NAME] }.toSet()
                        }
                    }
                val glyph = kind?.let(glyphs::get)
                PillFormatter { event ->
                    val label =
                        event.rawText
                            .ifBlank { event.fields["text"].orEmpty() }
                            .ifBlank { words.detailField?.let(event.fields::get).orEmpty() }
                            .ifBlank {
                                val template =
                                    templates.firstOrNull { (_, required) ->
                                        required.all { !event.fields[it].isNullOrBlank() }
                                    }
                                template?.let { lexicon.text(it.first, *event.fields.toList().toTypedArray()) }
                                    ?: words.text
                            }
                    PillContent(label, glyph)
                }
            }
        }
    }
}
