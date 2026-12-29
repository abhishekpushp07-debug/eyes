# P35.10 · Retire the previous notebook

Use one NotebookHost per writer. Call begin before requesting any readings and publish once on that visit
with the verified inputs from CORRECTED.md. Include focus, selection, installation and removal in current.
Call withdraw before any change or pending operation. Clear rendered rows and require fresh readings,
handles and gestures after settlement. A delayed close calls withdraw on its own visit only.

The bridge uses real proposed history, ledger and chat code with synthetic pack, decoder and writer inputs.
One fitted day belongs to one publication. Never reuse it after reinstall. A closed thread cannot offer media.
Keep independent pin and signature checks. Live wiring, replay proof, storage, exact removal acknowledgement,
production modules, six bound episodes, Android and device evidence remain open. No integration or ledger.

Run Bash here with JDK 21 and absolute BASE, LIB and empty RUN as in CORRECTED.md. Use its reduced fixtures
and technical base with A c43bcc6a5e449b808751de171f94c22f29d2cd44, G 63faa2af16abf5972d52adf9e4d87ea14600172a,
J 2c30e8fa84923fa1df4bcebaa81dfe21e4666f43 and H 7fa796127fd907b6b2c20179513bba2461300b77.

```bash
set -euo pipefail
host="$PWD"
find . -type f -print0 | sort -z | xargs -0 sha256sum
cd "$BASE/proposals/book2/A/P35.10"
source <(awk '/^...bash$/{p=1;next} /^"\$\{compiler/{exit} p' CORRECTED.md)
sources+=("$BASE"/proposals/book2/H/P36.05/src/main "$BASE"/proposals/book2/J/P43.13/apps/chat/src)
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$RUN/base.jar"
cp="$RUN/base.jar:$cp"
"${jvm[@]}" -cp "$cp" org.junit.runner.JUnitCore studio.apps.ledger.SignedNotebookTest studio.engine.BridgeTest \
    studio.apps.ledger.LinkTest studio.apps.ledger.NotebookMemoryTest studio.apps.ledger.LongPageTest \
    studio.ui.phone.EpisodeOpeningTest studio.engine.HistoryCorrectionTest studio.apps.chat.AwayMediaTest
"${compiler[@]}" -Xfriend-paths="$RUN/base.jar" -cp "$cp" -d "$RUN/host.jar" "$host/src" "$host/bridge"
run=("${jvm[@]}" -cp "$RUN/host.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.apps.ledger.NotebookHostTest
"${run[@]}" studio.engine.WithdrawalTest
```
