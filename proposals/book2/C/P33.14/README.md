# P33.14 · Paper answers

From this directory with Kotlin/JVM 2.x and a JDK

```sh
kotlinc *.kt -include-runtime -d /tmp/paper-answer.jar
java -cp /tmp/paper-answer.jar studio.surfaces.PaperAnswerTestKt
```

Pass all option targets, the canonical Nothing, the localized close question
and a document key function for rows and lines only. A null result leaves
navigation unchanged. Otherwise open the returned document with its question
bar. Retain one PaperAnswer per question on the UI thread. Bind a page on each
foreground attachment and pause it on departure. Dispose it on question exit.

Route typed taps and scan ANSWER dispatch through tap using the same file and
original line index. Allow unbound taps through to the tool policy. Close and
back both call requestClose. Render a single prompt from bar.prompt, with
cancelClose for dismissal. Bind the shared final-answer control to each new
bar identity, including the close prompt. Cancel the previous gesture on any
change. Only the shared control's successful confirmation calls onConfirmed.
Rebinding preserves selection or prompt and invalidates old confirmations.

The standalone test uses synthetic targets and drives confirmation at 400 ms.
It does not exercise the real mini title, P26.05 targets, P31.07 scan adapter,
tool policy, lexicon, or P32.11 gesture, retry and accessibility controls.
Those integrations and Android lifecycle wiring remain open.
