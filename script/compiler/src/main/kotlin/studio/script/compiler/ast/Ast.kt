package studio.script.compiler.ast

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult

public data class EpisodeAst(
    val number: Int,
    val title: String,
    val date: StoryDate,
    val logline: String,
    val items: List<Item>,
)

/** Keep the full token sequence until title-defined meter controls can be separated from flags. */
@Suppress("LongParameterList")
public data class Option(
    val kind: OptionKind,
    val pins: List<PinId>,
    val result: OptionResult,
    val label: String,
    val outcome: String,
    val tokens: List<String>,
    val ref: SourceRef,
) {
    public val flags: List<FlagId> = tokens.mapNotNull { FlagId.of(it).getOrNull() }
}

public sealed interface Item {
    public val ref: SourceRef

    public data class Message(
        val time: String,
        val who: String,
        val text: String,
        val me: Boolean,
        override val ref: SourceRef,
    ) : Item

    public data class Event(
        val text: String,
        override val ref: SourceRef,
    ) : Item

    public data class Note(
        val text: String,
        val isArt: Boolean,
        override val ref: SourceRef,
    ) : Item

    public data class Pin(
        val id: PinId,
        val title: String,
        val description: String,
        override val ref: SourceRef,
    ) : Item

    public data class Choice(
        val prompt: String,
        val options: List<Option>,
        override val ref: SourceRef,
    ) : Item

    public data class LedgerLine(
        val text: String,
        val answers: List<String>,
        override val ref: SourceRef,
    ) : Item

    public data class Notif(
        val text: String,
        override val ref: SourceRef,
    ) : Item

    public data class ThreadSwitch(
        val name: String,
        override val ref: SourceRef,
    ) : Item

    public data class BranchOpen(
        val expr: FlagExpr,
        val description: String,
        override val ref: SourceRef,
    ) : Item

    public data class BranchClose(
        override val ref: SourceRef,
    ) : Item
}
