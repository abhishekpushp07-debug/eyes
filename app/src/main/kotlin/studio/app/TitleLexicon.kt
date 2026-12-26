package studio.app

import studio.kernel.Lexicon
import studio.script.model.Lexicons

/** Spelling suggestions belong to the compiler. Installed packs can use newer vocabulary. */
internal fun titleLexicon(overrides: Map<String, String>?): Lexicon =
    if (overrides.isNullOrEmpty()) Lexicons.defaults else Lexicon.layered(Lexicons.defaults, Lexicon(overrides))
