package studio.script.compiler.hint

import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord

/** P40.08 owns HintKind in the compiler. Keep the model independent of that module. */
public val HintKind.word: KindWord
    get() = when (this) {
        HintKind.WrittenOption -> KindWord.WrittenOption
        HintKind.WrittenLine -> KindWord.WrittenLine
        HintKind.File -> KindWord.File
        HintKind.Pin -> KindWord.Pin
        HintKind.PictureSpot -> KindWord.PictureSpot
        HintKind.Time -> KindWord.Time
        HintKind.Pair -> KindWord.Pair
        HintKind.Words -> KindWord.Words
        HintKind.Group -> KindWord.Group
        HintKind.Details -> KindWord.Details
        HintKind.Control -> KindWord.Control
        HintKind.Sequence -> KindWord.Sequence
    }

public fun ShapeHint.kindText(words: HintWords): String = words.kind(kind.word, count)

/** Resolve only a visible container that passed the compiler's candidate check. */
public fun ShapeHint.placeText(
    words: HintWords,
    resolve: (PlaceRef) -> Pair<PlaceWord, String>?,
): String? {
    val (word, name) = resolve(place ?: return null) ?: return null
    return if (name.isBlank()) null else words.place(word, name)
}
