package studio.script.compiler.parse

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Compiler diagnostics only. Callers supply the wire label used by a legacy reference parser. */
public object RawJson {
    public fun dump(
        rawEpisode: RawEpisode,
        ledgerKind: String = "ledger",
    ): String =
        buildJsonObject {
            put("n", rawEpisode.n)
            put("title", rawEpisode.title)
            put("date", rawEpisode.date)
            put("logline", rawEpisode.logline)
            put("items", JsonArray(rawEpisode.items.map { item(it, ledgerKind) }))
        }.toString()

    private fun item(
        raw: RawItem,
        ledgerKind: String,
    ): JsonObject =
        buildJsonObject {
            put("line", raw.line)
            when (raw) {
                is RawItem.ThreadSwitch -> {
                    put("t", "thread")
                    put("name", raw.name)
                    put("branch", raw.branch)
                }

                is RawItem.BranchOpen -> {
                    put("t", "branch")
                    put("name", raw.name)
                    put("desc", raw.desc)
                }

                is RawItem.BranchClose -> {
                    put("t", "branch_end")
                    put("name", raw.name)
                }

                else -> {
                    put("thread", raw.thread)
                    put("branch", raw.branch)
                    content(raw, ledgerKind)
                }
            }
        }

    private fun JsonObjectBuilder.content(
        raw: RawItem,
        ledgerKind: String,
    ) {
        when (raw) {
            is RawItem.Message -> {
                text("msg", raw.text)
                put("time", raw.time)
                put("who", raw.who)
                put("me", raw.me)
            }

            is RawItem.Event -> {
                text("event", raw.text)
            }

            is RawItem.Note -> {
                text("note", raw.text)
            }

            is RawItem.Notif -> {
                text("notif", raw.text)
            }

            is RawItem.Pin -> {
                put("t", "pin")
                put("id", raw.id)
                put("title", raw.title)
                put("desc", raw.desc)
            }

            is RawItem.Choice -> {
                put("t", "choice")
                put("prompt", raw.prompt)
                put("options", JsonArray(raw.options.map(::option)))
            }

            is RawItem.LedgerLine -> {
                text(ledgerKind, raw.text)
                put("answers", strings(raw.answers))
            }

            is RawItem.ThreadSwitch, is RawItem.BranchOpen, is RawItem.BranchClose -> {
                return
            }
        }
    }

    private fun JsonObjectBuilder.text(
        kind: String,
        value: String,
    ) {
        put("t", kind)
        put("text", value)
    }

    private fun option(raw: RawOption): JsonObject =
        buildJsonObject {
            put("kind", raw.kind.name.lowercase())
            put("pins", strings(raw.pins))
            put("result", raw.result.name.lowercase())
            put("label", raw.label)
            put("outcome", raw.outcome)
            put("flags", strings(raw.flags))
        }

    private fun strings(values: List<String>): JsonArray = JsonArray(values.map { JsonPrimitive(it) })
}
