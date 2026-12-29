package studio.app

import studio.kernel.Lexicon
import studio.script.model.Lexicons

/** Spelling suggestions belong to the compiler. Installed packs can use newer vocabulary. */
internal fun titleLexicon(
    overrides: Map<String, String>?,
    base: Lexicon = Lexicons.defaults,
): Lexicon = if (overrides.isNullOrEmpty()) base else Lexicon.layered(base, Lexicon(overrides))
