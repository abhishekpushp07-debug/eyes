# P35.10 · Notebook memory

Isolated JVM proposal for `:apps:ledger`. Supply one trusted, committed history for the current profile, title, season and route. For each signed page, supply its original printed runs and the exact words resolved at signing, including the original unknown token. Exclude drafts, answer keys, result objects, unsent actions and episodes without a page. The P22.15 signing rule requires a nonempty, complete set of words. Each blank position must appear once. Missing, blank or extra words, malformed dates, ambiguous keys and future episodes reject the snapshot.

Pages retain the P22.16 `NotebookPage` rendering. They sort by story date newest first, then newer episode, then ID. The same local ID can occur in different episodes. `open` takes both values. Pass the currently displayed P35.05 chip through its existing visit guard and use the resulting target with `fromChip`. Only the preceding episode of that opening can match. Never fall back to a different page.

Search uses the kernel fold on rendered text and individual entries. A punctuation-only query matches literal text. Display text and signed words stay unchanged. A reflection test walks fields and method return types from the selector, including generic list elements, and rejects unreviewed members or types.

## Reproduce

Run in Bash from the repository root with this proposal plus P35.05. Baseline inputs are from `1cf92e9a907fb828cc7dd5709eec35ccd75275c8`. Set `G` to the absolute path of `proposals/book2/G` at `906d74f13fbe629b68e2cdd2b7a05f4019005714`. Use JDK 21 and point `LIB` at the Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
ledger=apps/ledger/src/main/kotlin/studio/apps/ledger
p=proposals/book2/A
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
awk '!/^import androidx.compose.runtime.Immutable$/ && !/^@Immutable$/' \
  "$ledger/book/Notebook.kt" > "$out/Notebook.kt"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$cp" -d "$out/test.jar" \
  kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime,Fold}.kt \
  "$ledger/page/PageLayout.kt" "$out/Notebook.kt" \
  "$p/P35.05/src/main/kotlin/studio/ui/phone/lock/EpisodeOpening.kt" \
  "$G/P32.12/src/main/kotlin/studio/apps/ledger/page/LongPage.kt" "$p/P35.10/src"
java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.apps.ledger.NotebookMemoryTest
```

The temporary source omits only the Compose annotation and import. Tests compile internal collaborators together. Product code uses ledger-local types and public kernel APIs. Actual history reconstruction, original vocabulary binding, integrated selector reflection, live chip routing, the real six-episode JVM check and Android behavior remain open. P25.25, owner GO, approved P26.01 and Chapter I review still apply.
