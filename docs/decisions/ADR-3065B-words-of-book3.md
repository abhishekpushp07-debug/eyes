# ADR-3065B · Words of Book 3 live in the engine, one file per phase

Accepted 2026-12-29 for P65.03

## Context

Fifteen crews add interface words in three languages. All words so far stand in two
shared files, in English only. The compiler writes every default word into every
`title.pack`, and the story state starts from that copy. A new default there would
change the bytes of all packs with each word. The manifest has carried a `locale` since
Book 1 (`en` when absent, `hi-Latn-IN` in the first title), and nothing read it.

## Decision

Each phase owns `words/PnnWords.kt`: its keys and one line per key with the Hinglish, Hindi
and English form. `Words.of(tag)` puts them over the Book 1 defaults in the language of
the tag. The phone calls it with the title's `locale`, then lays the title's own
`lexicon.toml` on top. So a Hinglish title gets Hinglish without repeating a word.

`Lexicons.defaults` stays as it was. Therefore the new words are in no pack, save, story
state or structure hash, and a pack made before a word existed still shows it.
`Lexicons.layered` knows the new keys only to spare a title a false warning.

The tags are those of Book 2's Phase 42. When a reader may choose a language, his tag goes
into the same function.

The package `studio.script.model.words` is left out of the model's API dump. The dump guards
contracts; a word is data with its own test, and crews add some every day. `Words.of` is
guarded.

`checkGenericity` refused "se" and "ke", because the first title lists the commonest words of
its dialogue (`vocab.saidWords`). Decision 11 of Book 3: the check is not loosened. The 46 that are
plain grammar stand in `config/genericity/hinglish.txt` and pass only in `words/P*Words.kt`, not in
other code and not in a test. In those files, too, a word is refused when it is a name, a tool, a
label or other vocabulary of a title, even if it is one of the 46.

Rejected: TOML resources per language, because three files per phase drift apart and need a
parser on the phone; defaults in three languages inside the pack, because every word would
rebuild every title; the 46 words in `allow.txt`, as it was for some hours, because then a title word
among them would pass everywhere unseen.

## Consequences

`WordsTest` holds the rules over all phases. The words of Book 1 stay English in every
language until Phase 42 translates them, so a Hinglish title shows both for now. The engine
cannot phrase a Book 3 word: it passes key and values to the phone. A title's override of
such a word enters its story state like any override today; the state is never saved.

## Reversal

Move the lines into the tables of Phase 42 and let `Words.of` read those. Keys, packs and
saves do not change. Compile all titles before and after, and compare the sums.
