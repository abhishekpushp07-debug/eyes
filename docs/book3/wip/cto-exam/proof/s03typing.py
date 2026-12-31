from after import *
run = runner(); R = 'd55887903'; C = 'apps/chat/src/main/kotlin/studio/apps/chat'
breaks(run, 'P53.15', R, ':apps:chat', ['StoppedWordsTest', 'ChannelComposerTest', 'SignLabelTest'],
    ('X1 while the words have stopped the button sends only what is typed', [(f'{C}/composer/ComposerState.kt', 'ComposerField(visible, words.message(text), words.finish, text, Caret(rest))', 'ComposerField(visible, words.message(text), words.finish, visible, Caret(rest))')]),
    ('X2 the pale rest cannot be reached: the page shows its end first and does not scroll', [(f'{C}/composer/Composer.kt', 'enabled = rest != null, reverseScrolling = rest == null', 'enabled = false, reverseScrolling = true')]),
    ('X3 whoever asked for less motion sees the words stop at nothing', [(f'{C}/composer/ChannelState.kt', 'if (signed && !still) NONE else goal', 'if (signed) NONE else goal'), (f'{C}/composer/ChannelState.kt', 'if (still) typed.intValue = maxOf(typed.intValue, goal)', 'if (still) return@LaunchedEffect')]))
breaks(run, 'P53.17', R, ':apps:chat', ['SignLabelTest', 'SignSessionTest'],
    ('X1 the line of the sign lies over the first row of the talk', [(f'{C}/thread/SignLabel.kt', 'rows.place(NOTHING, taken)', 'rows.place(NOTHING, NOTHING)')]),
    ('X2 her quick answer takes the word away before its four seconds', [(f'{C}/thread/SignState.kt', 'delay(from + SIGN_STAYS_MS - clock())', 'delay(from - clock())')]),
    ('X3 the header is read as "online" alone while the second one stands', [(f'{C}/thread/SignState.kt', 'return PresenceLine(line, where, spoken)', 'return PresenceLine(line, where)')]), clean=False)
proof.clean()
