package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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

@Serializable public data class PageDef(
    val lines: List<List<PagePart>>,
    val bank: List<String>,
)
