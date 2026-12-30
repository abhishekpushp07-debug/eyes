# P35.18 · Choice fields with no search key

Compare complementary branches with the same context, options and effects. Change only the first
option label from “+” to “-”. Both labels produce an empty search key. Using that key for the whole
field creates an IDENTICAL warning even though the player can distinguish the choices.

For prompts, labels and outcomes, keep the trimmed text only if folding would erase the entire field.
Ordinary word folding, whitespace equivalence, flag effects, item order and option boundaries stay
unchanged. This is a proposal for interpreting visible punctuation. Kernel search remains unchanged.

## Reproduce

Use technical 5318a2bce38e7d2a08aaed51390d89613e977155 and layer the P35.02 and P35.18 proposals
from A fa5e6ff8bbdd25a686800b3d5207dfea63007a1a at their repository paths. Use the local jars and
compile commands in COMPILER.md. First replace only CompilerConsequencesTest.kt with this candidate.
The three new adapter tests should report a false match for “+” versus “-” on the old implementation.
Then replace CompilerConsequences.kt and repeat. Each field is tested independently for distinct symbols,
trimmed equal symbols, whitespace, a symbol versus whitespace, equal folded words and different words.

The narrower bash choice-check.sh takes absolute BASE, LIB and RUN directories and exercises only
the extracted choiceField function, kernel Fold and DeadConsequence. Its 17 retained tests and 4 controls
include the original key collision. Do not add the repeated 17 to the compiler run count.

All evidence uses synthetic inputs. Complete module integration, actual parser and lowering behavior,
the authorized six-episode count and private writer review remain open. No ledger or acceptance credit.
