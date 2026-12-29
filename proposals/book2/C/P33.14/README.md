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
A closed, transferred or submitting controller returns null. To replace the
foreground host with unchanged writers use bind.

Keep one director throughout a timed visit. Pause it with the paper.
Restore its checkpoint after the recap, resume notice and heading. Then
replace and bind. Submit Nothing as its bound option index. A null option
means timeout. The synthetic probe uses the P33.04 director with a rate edit
and checks six receipt paths across immediate and paused replacements.

The standalone test uses synthetic targets and drives confirmation at 400 ms.
For the linked JVM test use Bash, G at the G proposal tree at 9b9dd4c,
BASE at the technical reference 5318a2b and CORE at the existing kotlinx
serialization core jar. Compile together for the internal controls and sealed targets.

The directory owner keeps one PaperEntry per AssetId on the UI thread.
Use entry.openPaper for script options. Call page.answerScan(entry, lines,
image, development) once on attaching each visible scan, including the
text fallback. Reuse the viewer across frames. Even for identical lines,
attaching a new viewer revokes the previous dispatcher and renews the
bar for the same selection or close prompt. Capture the new bar for a
fresh hold or two presses. An invalid scan leaves the current viewer live.
On actual dismissal always call page.pause(), even when the next scan
is unavailable. Bind again on return.

Call entry.publish(document) before replacing the file, even when the
contents compare equal. Call entry.publish(null) on removal.
This revokes the original and replacement controllers, including any pending
hold or close prompt. Open a fresh question view against the new transcript
with no selection. Keep the same director and consume its exact receipt once
on the selected host.

```bash
model="$BASE/script/model/src/main/kotlin/studio/script/model"
kotlinc -classpath "$CORE" ../P33.04/RealtimeRun.kt PaperAnswer.kt host/PaperTargets.kt PaperScanTest.kt \
  "$BASE"/kernel/src/main/kotlin/studio/kernel/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
  "$model"/{FrozenCollections,IdSerializers}.kt \
  "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
  "$G"/P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt \
  "$G"/P31.02/src/main/kotlin/studio/script/model/ir/Document.kt \
  "$G"/P31.05/src/main/kotlin/studio/apps/files/doc/DocTemplates.kt \
  "$G"/P31.07/src/main/kotlin/studio/apps/files/scan/*.kt \
  "$G"/P32.11/src/main/kotlin/studio/surfaces/answer/FinalAnswer.kt \
  -include-runtime -d /tmp/paper-scan.jar
java -cp "/tmp/paper-scan.jar:$CORE" studio.surfaces.PaperScanTestKt
```

The linked test maps the scan's original line number to Target.Line using
the directory AssetId. A same-number LogRowTarget is a miss. Thirty-two cases
cover Line and Nothing, immediate and paused host transfer, a 399/400 ms
hold and two-press reader input. Eight republish the same file while armed.
Sixteen turn the page after a speed change. In eight of those, the new
confirmation lands exactly at expiry. Only the timeout receipt survives.
Each case checks one receipt. Removal and reinstatement also revoke input.
The mini title, tool policy, lexicon, module integration and Android
lifecycle remain open.
