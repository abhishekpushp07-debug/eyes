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
For the linked JVM test use Bash, G at the G proposal tree at 9b9dd4c,
BASE at the technical reference 5318a2b and CORE at the existing kotlinx
serialization core jar. Compile together for the internal controls and sealed targets.

The host binding in host/PaperTargets.kt maps script targets through openPaper.
Supply the selected directory file and its current Document instance to
page.answerScan independently of the visible scan. Rebind on a document
revision. A different file or a stale transcript has no answer action.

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
the directory AssetId. The document block ID is separate. A LogRowTarget
with the same number is a miss. It replaces the controller immediately
and after a pause with line three or a close prompt for P26.05 Nothing
pending. Each path exercises FinalAnswer with a
399/400 ms hold and with the two-press screen-reader mode. It checks the
wrong file, equal replacement document, direct Nothing taps, a file target
and stale actions cannot submit or change the bar. The selected host consumes
exactly one receipt.
The mini title, tool policy, lexicon, module integration and Android
lifecycle remain open.
