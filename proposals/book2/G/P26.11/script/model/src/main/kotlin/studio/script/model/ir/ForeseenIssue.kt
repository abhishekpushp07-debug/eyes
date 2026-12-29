package studio.script.model.ir

/**
 * A single successful lowering, shared by identity inside a private process.
 * The host pins this object independently of any proposed cache hit. Never
 * deserialize it, infer it from pack bytes, or publish it on a failed lowering.
 * Identical rules issued again still represent a new publication.
 */
public class ForeseenIssue(
    public val contentHash: String,
    links: List<Link>,
    public val publication: String? = null,
) {
    public data class Pick(val interaction: Int, val option: Int)
    public data class Link(val earlier: Pick, val implied: Pick)

    public val links: List<Link> = java.util.Collections.unmodifiableList(links.toList())
}
