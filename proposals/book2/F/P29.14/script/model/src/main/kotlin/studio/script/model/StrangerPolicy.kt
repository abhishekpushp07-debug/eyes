package studio.script.model

/** Decoded phone policy. Only the refusal variant carries title text. */
public sealed interface StrangerPolicy {
    public data object Disabled : StrangerPolicy
    public data object Hidden : StrangerPolicy

    public class Refused private constructor(public val line: String) : StrangerPolicy {
        public companion object {
            public fun from(line: String?): Refused? {
                if (line.isNullOrBlank() || line.any { it.isISOControl() || it in "\u2028\u2029" }) return null
                return Refused(line)
            }
        }
    }
}
