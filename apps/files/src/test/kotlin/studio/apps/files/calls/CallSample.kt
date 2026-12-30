package studio.apps.files.calls

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.words.P67Words
import java.time.LocalTime

internal const val ONE = 1
internal const val NUMBER_CELL = 1
internal const val TOWER = 3
private const val CALLS = 60
internal const val FIRST = 7
internal const val LAST = 59
internal const val SHOP = "40114"
internal const val FAR = "Mill"
internal const val BELL = "bell"
internal const val WHO = "Harriet Bell"
internal const val HINDI = "मीनाकुमारी"
private const val QUARTER = 15L
private val shopCalls = rowNumbers("7 18 41 59")
private val farCalls = rowNumbers("12 33 59")
internal val FILE = AssetId("calls")
internal val words =
    Lexicon(
        mapOf(
            P67Words.CALL_ROW to "Row {number}",
            P67Words.CALL_WAY to "Call",
            P67Words.CALL_NUMBER to "Number",
            P67Words.CALL_LASTS to "Length",
            P67Words.CALL_TOWER to "Tower",
            P67Words.CALL_OUT to "Out",
            P67Words.CALL_IN to "In",
            P67Words.CALL_MISSED to "Missed",
            P67Words.CALL_MINUTES to "{minutes} min {seconds} sec",
            P67Words.CALL_SECONDS to "{seconds} sec",
            P67Words.CALL_ONLY to "Only {value}",
            P67Words.CALL_OFF to "Take off {value}",
            P67Words.CALL_LEFT_ONE to "One row left",
            P67Words.CALL_LEFT to "{count} rows left",
            LexKeys.EVIDENCE_USE to "Use",
            P67Words.KEEP to "Keep",
            P67Words.KEPT to "Kept",
            P67Words.LET_GO to "Let go",
            P67Words.KEEP_ALL to "Keep these {count}",
            P67Words.LET_ALL_GO to "Let these {count} go",
        ),
    )

/** One call every quarter of an hour. */
internal val sixtyCalls =
    record(
        *Array(CALLS) { index ->
            val row = index.inc()
            val number = if (row in shopCalls) SHOP else "4020${row % TOWER}"
            "out $number 0:41 ${if (row in farCalls) FAR else "Canal"}"
        },
    )

private fun rowNumbers(list: String) = list.split(' ').map { it.toInt() }

/** The shop and another number of one person are saved in the phone. Two rows have what is hard to print. */
internal val savedCalls by lazy { callsWith(WHO) }

internal fun callsWith(name: String): CallRecord {
    val lines = sixtyCalls.rows.mapTo(mutableListOf()) { "out ${it.cells[NUMBER_CELL]} 0:41 ${it.cells[TOWER]}" }
    lines[ONE] = "missed 40202 – –"
    lines[TOWER] = "in +44_7700_900123 1:02:41 Old_Canal_Road"
    val paper = json(lines, SHOP to BELL, "40201" to BELL)
    return checkNotNull(CallRecord.read(FILE, paper, words, mapOf(BELL to name)))
}

internal fun record(vararg rows: String): CallRecord = checkNotNull(CallRecord.read(FILE, json(rows.toList()), words))

internal fun json(
    rows: List<String>,
    vararg saved: Pair<String, String>,
): JsonObject =
    buildJsonObject {
        put("form", "calls")
        if (saved.isNotEmpty()) putJsonObject("saved") { for ((number, whom) in saved) put(number, whom) }
        putJsonArray("columns") { listOf("Number", "Length", "Tower").forEach { add(it) } }
        putJsonArray("rows") {
            rows.map { it.split(' ') }.forEachIndexed { index, cells ->
                addJsonObject {
                    put("time", "${LocalTime.MIN.plusMinutes(index * QUARTER)}")
                    put("text", cells.first())
                    putJsonArray("cells") { cells.drop(ONE).forEach { add(it.replace('_', ' ')) } }
                }
            }
        }
    }
