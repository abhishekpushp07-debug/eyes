package studio.platform.settings

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Local stand-in for the platform identifier.
internal val titlePattern = Regex("[A-Za-z0-9_.-]+")

data class TitleId(val value: String) {
    init { require(titlePattern.matches(value)) }
}

enum class Scope { App, PerTitle }
enum class Follow { System, On, Off }

sealed interface Setting<T> {
    val key: String
    val default: T
    val scope: Scope
    fun parse(raw: String): T?
    fun encode(value: T): String
}

sealed class Preference(
    override val key: String,
    override val scope: Scope = Scope.App,
    val fallback: Boolean = false
) : Setting<Follow> {
    override val default = Follow.System
    override fun parse(raw: String) = Follow.entries.firstOrNull { it.name == raw }
    override fun encode(value: Follow) = value.name
}

object Captions : Preference("captions", Scope.PerTitle)
object ReduceMotion : Preference("reduceMotion")
object BoldText : Preference("boldText")
object HighContrast : Preference("highContrast")
object TwoPress : Preference("twoPress")

enum class SpacingChoice { Standard, Roomy, Wide, Widest }
enum class PaceChoice { Slow, Normal, Fast }

sealed class ReadingSetting<T>(
    override val key: String, override val default: T, private val values: List<T>
) : Setting<T> {
    override val scope = Scope.App
    override fun parse(raw: String) = values.firstOrNull { encode(it) == raw }
    override fun encode(value: T) = value.toString()
}

object LineSpacing : ReadingSetting<SpacingChoice>("lineSpacing", SpacingChoice.Standard, SpacingChoice.entries)
object PlainBubbles : ReadingSetting<Boolean>("plainBubbles", false, listOf(false, true))
object AlwaysShowTime : ReadingSetting<Boolean>("alwaysShowTime", false, listOf(false, true))
object ReadingPace : ReadingSetting<PaceChoice>("readingPace", PaceChoice.Normal, PaceChoice.entries)

object TextScale : Setting<Float> {
    override val key = "textScale"
    override val default = 1f
    override val scope = Scope.App
    override fun parse(raw: String) = raw.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
    override fun encode(value: Float) = value.toString().also { require(parse(it) != null) }
}

interface SettingsStore {
    fun <T> get(setting: Setting<T>, title: TitleId? = null): T
    fun <T> set(setting: Setting<T>, value: T, title: TitleId? = null)
    val changes: StateFlow<Long>
}

/** One owner per file. Atomic moves must be supported by the destination filesystem. */
class SettingsV2(
    private val file: Path,
    private val writeCheckpoint: ((Int) -> Unit)? = null
) : SettingsStore {
    private val revision = MutableStateFlow(0L)
    override val changes = revision.asStateFlow()
    private fun read() = if (Files.notExists(file)) null else Files.readAllBytes(file).toString(Charsets.ISO_8859_1)
    private var committed = read()
    private var data: SettingsDocument

    init {
        val old = committed ?: "schema=2\n"
        data = SettingsDocument.open(old)
        if (data.text != old) commit(data)
    }

    @Synchronized
    override fun <T> get(setting: Setting<T>, title: TitleId?): T {
        if (title != null && setting.scope == Scope.PerTitle) {
            data["${title.value}/${setting.key}"]?.let(setting::parse)?.let { return it }
        }
        return data[setting.key]?.let(setting::parse) ?: setting.default
    }

    @Synchronized
    override fun <T> set(setting: Setting<T>, value: T, title: TitleId?) {
        require(title == null || setting.scope == Scope.PerTitle)
        val key = if (title == null) setting.key else "${title.value}/${setting.key}"
        edit(key, setting.encode(value))
    }

    /** A missing title override follows the app, even when the app later changes. */
    @Synchronized
    fun inherit(setting: Setting<*>, title: TitleId) {
        require(setting.scope == Scope.PerTitle)
        edit("${title.value}/${setting.key}", null)
    }

    private fun edit(key: String, encoded: String?) {
        check(read() == committed) { "Settings file changed. Reopen before editing." }
        if (data[key] == encoded) return
        val next = if (encoded == null) data.without(key) else data.with(key, encoded)
        commit(next)
        data = next
        revision.value++
    }

    private fun commit(next: SettingsDocument) {
        val expected = committed
        val bytes = next.text.toByteArray(Charsets.ISO_8859_1)
        val temp = Files.createTempFile(file.toAbsolutePath().parent, "settings", ".tmp")
        try {
            temp.toFile().outputStream().use { stream ->
                val checkpoint = writeCheckpoint
                if (checkpoint == null) stream.write(bytes)
                else {
                    for ((index, byte) in bytes.withIndex()) {
                        checkpoint(index)
                        stream.write(byte.toInt())
                    }
                }
                stream.fd.sync()
            }
            writeCheckpoint?.invoke(bytes.size)
            check(read() == expected) { "Settings changed during write" }
            Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING)
            committed = next.text
        } finally {
            Files.deleteIfExists(temp)
        }
    }
}

enum class ClockChoice { Standard, Extended, Untimed }

object ClockTiming : Setting<ClockChoice> {
    override val key = "clockTiming"
    override val default = ClockChoice.Standard
    override val scope = Scope.App
    override fun parse(raw: String) = ClockChoice.entries.firstOrNull { it.name == raw }
    override fun encode(value: ClockChoice) = value.name
}
