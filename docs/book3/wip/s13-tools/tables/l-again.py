"""The line for an answer given twice, on the glass."""
MODULE = ':ui:phone'
TESTS = ['studio.ui.phone.AnswerMissTest', 'studio.ui.phone.EarnedOptionsTest']
M = 'ui/phone/src/main/kotlin/studio/ui/phone/shell/AnswerMiss.kt'
BREAKS = [
    ('24-lie-comes-back', M, 'Hint(prompt.index, prompt.tool, frame.toolMissLine, pressedAt.takeIf { justNow }, other)', 'Hint(prompt.index, prompt.tool, frame.toolMissLine, pressedAt.takeIf { justNow })'),
    ('24-line-of-author-first', M, 'other?.let { words.text(it) } ?: line', 'line ?: other?.let { words.text(it) }'),
    ('24-again-not-counted', M, 'also(frame).also { report(frame, P68Words.ANSWERED) }', 'report(frame, P68Words.ANSWERED)'),
]
