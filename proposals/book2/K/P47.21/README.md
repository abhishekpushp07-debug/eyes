# P47.21 · Phones that should not try 3D

Isolated JVM proposal for `:render:scene3d`. At each viewer open, take one snapshot before
creating any layer. Use the P47.02 Lite flag and P47.03 screen mode, P24.03 Probe and process
ban, P46.18 validated model veto and the two facts about the same last exit. Host code owns
these inputs. The pinned module has no platform, effects or services dependency. Probe retains
the OpenGL ES 3.0 floor, title-specific Floor override and governor decision.

Pass `liveAllowed` to P37.16 at open. Keep the decision unchanged for that viewer. Thermal
and memory limits can still require a downgrade at a safe point. Retain the pickable same-state
still and its charge, observe P36.17 pins and P47.05 reservations, and skip P37.17 preloads on
stills. P24.20 keeps control of terminal cleanup, logging and the ban for this process.

Use one serialized writer. Load the version and one-or-two failure state before opening. A new
version drops the old record, even if a separate veto still applies. Keep `history` on success.
Commit `onStartFailure()` only for a failed native load or engine creation by this opening.
Reject stale callbacks. Commit once atomically before another start. Preserve the process ban
after the first failure. An unreadable store cannot prove a clean history. Keep stills until
recovery. Real storage, exit correlation, config and host wiring, resource release, pressure,
rendering and device behavior remain open.

## Reproduce

With JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars, from the checkpoint root run

```bash
bash K/P47.21/run.sh lib build-policy \
  "$REF/render/scene3d/src/main/kotlin/studio/render/scene3d/filament/Probe.kt"
```

Use a fresh output directory and the exact reference 5318a2bce38e7d2a08aaed51390d89613e977155.
Eight synthetic methods include file round trips into fresh policy instances. P25.25, Book 1 GO,
approved immutable P26.01 and P42.25 GO remain open. Preserve CAST-01, LOG_ROW, level 0 and
2D fallback. No integration, ledger or acceptance claim.
