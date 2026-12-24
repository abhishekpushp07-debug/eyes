# P19.04 late receipt follow-up

This incremental overlay contains one production file and two test files. It follows the media and conversation overlays on a disposable checkout of 0897fab. Confirm that the staged conversation owner supplies `Receipts.observe`, `Receipts.release` and the snapshot-backed `TickLayer.hasReceipt`. This follow-up changes no timeline source. Source digests identify the exact input revisions used by the scoped run.

An outgoing photo observes a receipt even if the sender registration or the first director publication is late. The existing text stamp is kept until a real status arrives. A rewind restores the fallback. An obsolete node releases only its own layer. Receipt updates do not require a new image composition or extra prefetch in the checked scene.

Use a private temporary checkout with matching restored inputs. Apply the media and conversation overlays and verify their digests using `sha256sum -c` on the supplied input lists. Copy this overlay onto that temporary checkout and run the focused suite.

```bash
source /workspace/tooling/env
flock /workspace/tooling/build.lock ./gradlew --offline :apps:chat:testDebugUnitTest \
  --tests studio.apps.chat.PhotoLateReceiptTest --tests studio.apps.chat.PhotoReceiptTest \
  --tests studio.apps.chat.SessionPhotoBubbleTest --tests studio.apps.chat.PhotoBubbleTest
```

Only the two cases in PhotoLateReceiptTest are new. The other suites overlap earlier evidence. The mounted comparison checks the first tick against an early registration in the same runtime. It does not measure GPU redraws or provide approved screenshot references.
