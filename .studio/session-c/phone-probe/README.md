# Private phone and chat checks

Use the local Session C package and a verified checkout containing P07 and the archive badge correction.
Keep this test bundle private. It contains Kotlin probes, a runner and aggregate counts. It contains no title
payload, screenshot, generated build, log, user identifier, or world digest.

## Running locally

Use the same JDK, Android SDK and dependency caches as the Session C checkout. On the shared machine,
load the build environment in the same shell before running the script.

```bash
source /workspace/tooling/env
session=/workspace/session-c
revision=$(git -C "$session/eyes" rev-parse HEAD)
./run "$session" --revision "$revision" --phase both --prepare-only
./run "$session" --revision "$revision" --phase phone
./run "$session" --revision "$revision" --phase bridge
```

The first argument is the directory containing `session.py`, `private-inputs.zip` and the local `eyes` checkout.
The runner defaults to its current checked-out commit. For repeatable checks, supply the full verified C SHA.
The runner uses only committed sources and installs the tests in a temporary clone. It calls the supplied
restore command there, holds a single build lock and removes the temporary checkout after use.
Pass `--lock PATH` to share a custom lock, `--allow-downloads` when Gradle dependencies need retrieval, and
`--out NEW_DIRECTORY` to save only verified numeric TSV counters. Dependencies default to offline mode.
Use `--phase both` for the two checks under one lock. Preparation alone performs no build.

## Phone replay

The phone mode calls `:compileTitles` followed by the six named unit-test classes in `:ui:phone`.
Each run checks the counters against the included aggregate files. The original measured run used the P07
integration snapshot plus its two-file badge correction. The later integrated checkout has been checked for
source installation only. It has not been rebuilt for this handoff.

- `seed-before.tsv` records the failing baseline on the generated miniature title. The two historical rows
  raised two unread badges and one read mark. The runner verifies the correction in `seed-after.tsv`.
- `episode-policy.tsv` counts engine actions and eligible deliveries. The private path selects the first
  reference title from the test catalog, sends through the real VM and chooses option zero when prompted.
  It admits incoming thread bubbles and group creation pills. It stops collecting after at least 50 eligible
  deliveries and uses the creation event in the second distinct group for the opening boundary.
- `opening-ui.tsv` records the six comparisons before and after each of the first incoming notice, entry
  into the first group, and creation of the second group. All 25 arrivals and reads were checked individually
  against an independent policy expectation. Robolectric clicks real lock and banner actions, checks the
  story clock, observes focus and verifies thread badges. The exposure policy receives the current row
  sequence and checks the boundary at 288 and 304 ms under the frame clock.
- `surface-ui.tsv` records 50 separate snapshots. Each renders the real lock stack, shade and banner from
  a shared selection. The probe checks raw lock text and count, grouped shade order, first-row actions,
  banner eligibility, clock, and totals for each thread and owning app.
- `phone-tests.tsv` records nine passing cases across the six selected classes, including the production
  badge and notice-consistency tests. The old failing baseline is excluded.

The hash comparison is between the VM step and an independent replay of its input journal. That step had
seven later item events after group creation. The UI comparison stops at group creation. This is not a
world hash taken midway through a VM step. Send and first-choice actions were supplied directly to the VM.
Director pacing, session-bot composer and choice taps, actual chat viewport exposure, persistence, and
a complete session-driven hash comparison remain unverified. The four probes never print private content.

## Private P16 bridge

The optional bridge mode copies only a debug host and three Kotlin test files. It uses the committed
`ChatPlugin`, `PhoneHost`, shell, `ReadTracking`, `ArrivalRouting`, production `live.VisitViewport`,
and the repository conversation test host. The historical staged production overlays are unnecessary.
The private helper in the test-only `thread` package is separate from the production viewport.

The bridge selects `PhoneChatBoundaryTest` and `LiveViewportBoundaryTest` in `:apps:chat`. The original
private proof passed seven synthetic routing, focus and disposal cases and one live viewport case with
the 299 and 300 ms boundary. It uses an in-memory intent sink with synthetic sequences. Signature compatibility
and installation of all four files were checked against the current C source. A new runtime pass for this
portable adaptation has not been performed. The original bridge proof directory remains untouched.
