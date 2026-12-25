package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import studio.kernel.Lexicon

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

    fun format(event: PillEvent): PillContent = formatters[event.kind]?.format(event) ?: PillContent(event.rawText)

    companion object {
        private val icons =
            mapOf(
                PillKind.CALL to "phone",
                PillKind.DELAYED to "clock",
                PillKind.REMINDER to "clock",
            )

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
            return PillRegistry(entries)
        }
    }
}
