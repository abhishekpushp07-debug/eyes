FAULTS: 4

## P04.12 · script/compiler/src/main/kotlin/studio/script/compiler/parse/EpisodeParser.kt:124
What is wrong: a prompt without any option goes through the whole compiler without a word and becomes a question that nobody can answer. The game stops there for every player. It happens easily: a `?` line whose options are not written yet, or whose option lines were deleted. The same silence holds for a tool question whose options are all marked `[x]`: it waits for a right answer that does not exist.
Seen by: the mini title copied to a scratch folder with one extra line `? Answer. What now?`: `check` reports nothing, `doctor` 0 errors, `compile` writes the packs. The simulator then ends 50 of 50 runs in a soft lock. The same with `[ok]` changed to `[x]` in the last CROSS question: 50 of 50. So `simTitles` would stop the gate for a shipped title, but only with a number, without file and line; the writer's own `check` says all is well.
Smallest repair: in `finishChoice` report an error at the prompt's line when `options` is empty (a new code with its fixture), and in the lowering an error when a choice resolves as retry and has no right option. Both titles have neither case today.

## P04.12 · script/compiler/src/main/kotlin/studio/script/compiler/ast/AstBuilder.kt:84
What is wrong: a flag with a small slip is neither a flag nor a warning. `{LOCKED }`, `{LOCKED, M-}` and `{LOCKED` do not match the look-alike pattern, which wants a closed pair with no space or comma. The player reads the braces on the screen and the flag is never set, so the story takes the wrong branch. `SEMANTIC_FLAG_NEVER_SET` helps only when no other option sets the same flag.
Seen by: the mini title with `{LOCKED }` in Episode 2: `check` and `compile` report nothing; the compiled option has no flag and its narration contains the text `{LOCKED }`.
Smallest repair: warn about any brace that is left in an outcome: `Regex("[{}]")`. Tried: all three slips are reported, Tareekh and mini get 0 new warnings.

## P04.15 · script/compiler/src/main/kotlin/studio/script/compiler/resolve/SpeakerResolver.kt:67
What is wrong: the order wants a warning when somebody speaks in a one-to-one chat who does not belong there, because that catches a forgotten `@` line; only groups are free. The code checks only threads of the kind `CHAT`. SMS threads and unknown numbers are one-to-one too and are skipped, so the messages of another person land there unnoticed.
Seen by: a message of Nell placed in `@ SMS · Kit` and one in the unknown number's thread of the mini title: no warning. The same slip in a normal chat is reported.
Smallest repair: `kind in setOf(CHAT, SMS, UNKNOWN_NUMBER)`, and one SMS case in `SpeakerResolverTest`. Tried with every kind except groups: both slips are reported, Tareekh and mini stay at 0 warnings of this kind.

## P04.05 · script/compiler/src/main/kotlin/studio/script/compiler/parse/OptionParser.kt:46
What is wrong: the lexer trims each line, so an option whose outcome is still empty ends in ` =>` without the space that the parser looks for. The arrow then becomes part of the label, and the player sees a button "A bell =>". For messages this same trap is handled (`MessageParser.kt:21`), for options not. An option without any label (`- [x]`) gives an empty button, also without a word.
Seen by: the mini title with `- [x] A bell =>`: `check` reports nothing, the label in the compiled episode is `A bell =>`.
Smallest repair: take a trailing ` =>` as an empty outcome, and warn about an empty label. The owner's own parser keeps the arrow too, but no option of the six episodes or of mini has this form, so the parity test is not touched.

Looked at: P04.02, P04.05, P04.12, P04.15, P04.16, P04.25, and P04.08, P04.09, P04.13, P04.21 and P04.22 on the way. 17 breaks on purpose: 13 were seen. Not seen: the wider speaker check above (a repair, not a fault); `- ` for `- [` in the lexer (such a line is an error either way); the start time of a branch (`TimeResolver.kt:85`), seen only by the season digest in `CrossJvmTest`; a time in the middle of an event instead of at its start (`TimeResolver.kt:93`), which no script contains. The parser was compared with the owner's Python parser on 14,000 random scripts: 8,412 were accepted by both and all 8,412 trees are equal. Front end for six episodes: median 17 ms (limit 150). 16,000 messages or 1,600 choices in one episode are checked in 3 seconds.
Not run here: `gate` and `ledgerCheck` as Gradle tasks.
