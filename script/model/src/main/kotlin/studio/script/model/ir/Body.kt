@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import java.text.Normalizer
import java.util.Locale

@Serializable
public sealed interface Body {
    @Serializable
    @SerialName("text")
    public data class Text(
        val text: String,
    ) : Body

    @Serializable
    @SerialName("media")
    @ConsistentCopyVisibility
    @Suppress("LongParameterList")
    public data class Media private constructor(
        val kind: String,
        val count: Int = 1,
        val seconds: Int? = null,
        val caption: String = "",
        val transcript: String? = null,
        @Serializable(with = FrozenListSerializer::class)
        val assets: List<AssetId> = emptyList(),
    ) : Body {
        @Suppress("LongParameterList")
        public constructor(
            kind: String,
            count: Int = 1,
            seconds: Int? = null,
            caption: String = "",
            transcript: String? = null,
            assets: Collection<AssetId> = emptyList(),
        ) : this(kind, count, seconds, caption, transcript, assets.frozenList())
    }

    @Serializable
    @SerialName("forward")
    public data class Forward(
        val what: String,
    ) : Body

    @Serializable
    @SerialName("doc")
    public data class Doc(
        val name: String,
        val asset: AssetId? = null,
    ) : Body
}

/** Every word of a bubble: what it shows, how long a voice note is, and what is said in it. */
public fun Body.words(): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Forward -> what
        is Body.Media -> listOfNotNull(described(), caption, transcript).joinToString(" ")
    }

/**
 * Words on a screen, ready to be compared. Only capitals and spaces are levelled: a vowel sign or a currency sign makes
 * another word. The fold that drops such signs is for typed search.
 */
public fun String.asItStands(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .trim()
        .replace(spaces, " ")

private fun Body.Media.described(): String {
    val duration = seconds.takeIf { kind == "voice" } ?: return kind
    return "voice note ${duration / MINUTE}:${(duration % MINUTE).toString().padStart(DIGITS, '0')}"
}

private val spaces = Regex("\\s+")
private const val MINUTE = 60
private const val DIGITS = 2
