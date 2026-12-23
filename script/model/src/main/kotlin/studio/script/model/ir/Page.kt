package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.SnapshotSerializer
import studio.script.model.frozenList

@Serializable
public sealed interface PagePart {
    @Serializable
    @SerialName("text")
    public data class Text(
        val text: String,
    ) : PagePart

    @Serializable
    @SerialName("blank")
    public data class Blank(
        val answer: String,
    ) : PagePart
}

@Serializable
@ConsistentCopyVisibility
public data class PageDef private constructor(
    @Serializable(with = PageLinesSerializer::class)
    val lines: List<List<PagePart>>,
    @Serializable(with = FrozenListSerializer::class)
    val bank: List<String>,
) {
    public constructor(lines: Collection<List<PagePart>>, bank: Collection<String>) :
        this(lines.map { it.frozenList() }.frozenList(), bank.frozenList())
}

internal class PageLinesSerializer :
    SnapshotSerializer<List<List<PagePart>>>(
        ListSerializer(FrozenListSerializer(PagePart.serializer())),
        { it.frozenList() },
    )
