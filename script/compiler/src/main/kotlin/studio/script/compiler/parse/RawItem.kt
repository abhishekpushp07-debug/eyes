package studio.script.compiler.parse

import studio.kernel.FlagExpr

// Keep the reference fields and source file together in the parser API.
@Suppress("LongParameterList")
public data class RawEpisode(
    val n: Int,
    val title: String,
    val date: String,
    val logline: String,
    val items: List<RawItem>,
    val file: String,
)

/** The reference records thread changes without the old thread, and branch markers without either register. */
public sealed interface RawItem {
    public val line: Int
    public val thread: String? get() = null
    public val branch: String? get() = null

    public data class ThreadSwitch(
        val name: String,
        override val line: Int,
        override val branch: String?,
    ) : RawItem

    public data class Message(
        val value: RawMessage,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem {
        override val line: Int get() = value.line
        public val time: String get() = value.time
        public val who: String get() = value.who
        public val text: String get() = value.text
        public val me: Boolean get() = value.me
    }

    public data class Note(
        val text: String,
        val isArt: Boolean,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    public data class Event(
        val text: String,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    // Three pin fields plus the same source and register fields as every other item.
    @Suppress("LongParameterList")
    public data class Pin(
        val id: String,
        val title: String,
        val desc: String,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    public data class Choice(
        val prompt: String,
        val options: List<RawOption>,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    public data class LedgerLine(
        val text: String,
        val answers: List<String>,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    public data class Notif(
        val text: String,
        override val line: Int,
        override val thread: String?,
        override val branch: String?,
    ) : RawItem

    public data class BranchOpen(
        val name: String,
        val desc: String,
        val expr: FlagExpr,
        override val line: Int,
    ) : RawItem

    public data class BranchClose(
        val name: String,
        override val line: Int,
    ) : RawItem
}
