package studio.script.compiler.check

import java.util.Locale

/** Synthetic repeated photo with one independently editable translation. */
public class StatusFixture {
    public var translated: Boolean = true
    public var crossed: Boolean = false
    public var calls: Int = 0
        private set

    public val current: VisibleArt = VisibleArt(
        setOf("en", "fr"),
        mapOf(1 to listOf("sample", "sample"), 2 to emptyList()),
        mapOf(
            "en" to AltText(Locale.ENGLISH, "image of", "picture of"),
            "fr" to AltText(Locale.FRENCH, "image de", "photo de"),
        ),
    ) { _, id, ordinal, language ->
        calls++
        val target = ordinal == 1 && language == "fr"
        if (crossed && target) AltText.Image(id, AltText.Kind.AVATAR, null, decorative = true)
        else AltText.Image(id, AltText.Kind.CHAT_PHOTOGRAPH, null, if (!translated && target) null else "X")
    }
}
