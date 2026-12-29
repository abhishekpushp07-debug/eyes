# P33.14 · Paper answers

From this directory with Kotlin/JVM 2.x and a JDK

```sh
kotlinc ../P33.04/RealtimeRun.kt PaperAnswer.kt PaperAnswerTest.kt -include-runtime -d /tmp/paper-answer.jar
java -cp /tmp/paper-answer.jar studio.surfaces.PaperAnswerTestKt
```

Pass all option targets, the canonical Nothing, the localized close question
and a document key function for rows and lines only. A null result leaves
navigation unchanged. Otherwise open the returned document with its question
bar. Retain one PaperAnswer per question on the UI thread. Bind a page on each
foreground attachment and pause it on departure. Dispose it on question exit.

Route typed taps and scan ANSWER dispatch through tap using the same file and
original line index. A handled tap includes an unbound row sent to the tool
policy. Close and back both call requestClose. Show one prompt from bar.prompt.
Capture that bar in the dismissal callback and call cancelClose(capturedBar).
A delayed dismissal cannot cancel a newer prompt.

Give the shared final-answer control the current page.bar as its live preview.
Pass the captured bar and bar.onConfirmed to press or down. Cancel any gesture
on a preview change and depart on pause. A definite false from submit keeps
the same bar for retry. Return true only for an accepted write. A thrown write
blocks further attempts until the host reconciles the outcome. Retire the
page on an external decision. Rebinding restores the selection or prompt
with fresh callbacks.

When replacing the controller, the lifecycle writer calls replace with fresh
miss and submit callbacks for the selected host. Keep documentOf pure and
independent of the host. This transfers the selection and any close prompt
once, invalidates the old page, and requires a new bind and a fresh hold.
A closed, transferred or submitting controller returns null. A page-only
change with unchanged writers still uses bind.

Keep one director throughout a timed visit. Pause it with the paper.
Restore its checkpoint after the recap, resume notice and heading. Then
replace and bind. Submit Nothing as its bound option index. A null option
means timeout. The synthetic probe uses the P33.04 director with a rate edit
and checks six receipt paths across immediate and paused replacements.

The standalone test uses synthetic targets and drives confirmation at 400 ms.
For the linked JVM test point G at the verified G proposal tree at dea74ad
and CORE at the existing kotlinx serialization core jar. Compile the sources
together so the test can see the internal scanner and answer control.

```sh
kotlinc -classpath "$CORE" ../P33.04/RealtimeRun.kt PaperAnswer.kt PaperScanTest.kt \
  "$G"/P31.02/src/main/kotlin/studio/script/model/ir/Document.kt \
  "$G"/P31.05/src/main/kotlin/studio/apps/files/doc/DocTemplates.kt \
  "$G"/P31.07/src/main/kotlin/studio/apps/files/scan/*.kt \
  "$G"/P32.11/src/main/kotlin/studio/surfaces/answer/FinalAnswer.kt \
  -include-runtime -d /tmp/paper-scan.jar
java -cp "/tmp/paper-scan.jar:$CORE" studio.surfaces.PaperScanTestKt
```

The linked test taps a miss and row three on page two through ScanPage.
It replaces the controller with a row or a close prompt pending, both
immediately and after a pause. Each path exercises FinalAnswer with a
399/400 ms hold and with the two-press screen-reader mode. It checks the
old actions cannot submit and the selected host consumes exactly one receipt.
The close option is a neutral sentinel. The mini title, P26.05 targets,
tool policy, lexicon, module integration and Android lifecycle remain open.
