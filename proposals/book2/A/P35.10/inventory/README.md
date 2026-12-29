# P35.10 · Withdraw the notebook before delivery

Keep one NotebookInventory on the serialized writer across shell changes. Run select synchronously on a
fresh, complete verified inventory. Revoke the selection before any change in authority, focus or retained
history. Bind the current selection by identity to each corrected reading and each fitted day. Use visit
to request a notebook. Clear previously drawn rows, results and gestures on withdrawal.

Reserve against the current selection before dispatch. Carry that exact child on the original operation.
Accept a terminal only from that operation. Acknowledge only after an authoritative rescan confirms its
outcome. A busy or failed scan keeps the hold. Successful acknowledgement merely allows a new selection.
Rebuild the readings and require a fresh press, even after a byte-identical reinstall. Retain the signed
copies and pin sources independently. Delivery owns permission, provider receipts and verification.

The bridge exercises J48 StoragePage, Room, FakeDelivery, ForegroundAttempts and AwayMedia with one
synthetic catalogue and a retained P35.08 reading. Test-only inputs include the pack, decoder, terminal
notifications and measures. The writer must supply trusted observations and maintain the child association.
No live binding, durable recovery, Android, production module or six-episode evidence. Preserve CAST-01,
LOG_ROW, level-zero 2D and all integration, review and owner gates.

## Reproduce

From this folder use Bash and JDK 21 with absolute LIB, empty RUN and BASE as in ../CORRECTED.md.
Keep its reduced declarations. Use these revisions under BASE.

- Technical 5318a2bce38e7d2a08aaed51390d89613e977155
- A aff5294580ebe41201d51452aa545840fe47c094
- G e91006a010f5699b0e3a9b5c18799b897810b06f
- H 119e0344b31e5e3fbb68a83d51225b83ae719ae6
- J 4d3408c2eec30306c830296ae7e103e34c655342

```bash
set -euo pipefail
inv="$PWD"
find . -type f -print0 | sort -z | xargs -0 sha256sum
cd "$BASE/proposals/book2/A/P35.10"
host="$PWD/host"
j="$BASE/proposals/book2/J"
source <(awk '/^...bash$/{p=1;next} /^"\$\{compiler/{exit} p' CORRECTED.md)
sources+=("$BASE"/proposals/book2/H/P36.05/src/main "$j/P43.13/apps/chat/src" "$host/src" "$host/bridge"
  "$j/P43.02/services/core/src/main" "$j/P43.06/services/play/src/main"
  "$j/P43.10/platform/src/main" "$j/P43.12/ui/hub/src/main")
find "$host" "$j"/P43.{02,06,10,12} -type f -print0 | sort -z | xargs -0 sha256sum
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$RUN/base.jar"
regression=(studio.apps.ledger.SignedNotebookTest studio.engine.BridgeTest studio.apps.ledger.LinkTest
  studio.apps.ledger.NotebookMemoryTest studio.apps.ledger.LongPageTest studio.ui.phone.EpisodeOpeningTest
  studio.engine.HistoryCorrectionTest studio.apps.chat.AwayMediaTest studio.apps.ledger.NotebookHostTest
  studio.engine.WithdrawalTest)
echo "${regression[@]}"
"${jvm[@]}" -cp "$RUN/base.jar:$cp" org.junit.runner.JUnitCore "${regression[@]}"
cp="$RUN/base.jar:$cp"
"${compiler[@]}" -Xfriend-paths="$RUN/base.jar" -cp "$cp" -d "$RUN/inventory.jar" "$inv/src" "$inv/bridge"
for suite in studio.apps.ledger.NotebookInventoryTest studio.engine.InventoryBridgeTest; do
  "${jvm[@]}" -cp "$RUN/inventory.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
```
