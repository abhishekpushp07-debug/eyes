# P44.06 · Inspecting a cloud download

A standalone JVM draft for the app's read-only check. Hand over one exclusively
owned download for the selected title. The caller must keep the array unchanged
until the call returns. The verifier keeps no copy or local writer. Verification
uses the default worker dispatcher. It checks cancellation between stages. The
synchronous codec itself must finish before it can observe cancellation.

- Below 256 KiB means at most 262,143 bytes in this draft. Check the byte count
  before decoding. Only the codec can identify a newer version after integrity
  checks. Map UpdateRequired to the app update message.
- Supply a private quarantine writer on an IO dispatcher. A normal return means
  the full original bytes were set aside. Report false on write failure and
  preserve the refusal. Keep the quarantine separate from all local save slots.
  The host still owns quota, cleanup, permissions and crash safety.
- The replay callback needs a verified pack selection, the original starting
  facts, all applicable inputs and the claimed resulting season. Return Mismatch
  for failed replay, restart or a different result. Return Unavailable if the
  proof cannot be made. Missing proof or an exception postpones the decision.
  Cancellation propagates. Matched records only the callback's answer.
- No result permits installation by itself. Keep the original P44.04 offer,
  selected title, client, sign-in, permission and local revision. Retire all
  pending work on replacement. Recheck under the single writer before any
  subsequent decision. Do not infer a successful replay from a session opening.

## Reproduction

From this directory use the JDK and jars named by P44.04. Point CHECKOUT at
revision `5318a2bce38e7d2a08aaed51390d89613e977155` and use absolute paths.

```bash
export KERNEL="$CHECKOUT/kernel/src/main/kotlin/studio/kernel"
export CODEC="$CHECKOUT/engine/src/main/kotlin/studio/engine/save/SaveCodec.kt"
JARS=/absolute/path/to/jars bash check.sh
```

The runner checks the exact codec and version source hashes. Its temporary
codec keeps the pinned envelope, checksum, version, inflation and UTF-8 checks.
It omits serialization and notice pruning. The synthetic fixture supplies an
intentionally small payload reader and test helpers. Keep this standalone test
and fixture out of the product graph until the real engine fixtures are available.

Four standalone methods cover twenty distinct refusals, suspended cancellation at both
callbacks, a failed quarantine write and unavailable or successful synthetic
replay. Each refusal checks the original bytes in a temporary quarantine file
and a separate local file before and after. The local file is never given to
the verifier. This isolates the verifier and cannot establish writer safety
during actual installation. Real SaveFile decoding, migration, trusted pack
replay, app update UI, storage policy and all production evidence remain open.

## Reviewing an offer

Use `inspectOffer` with the adjacent P44.02 and P44.04 drafts. Run it on the
serialized owner and keep the exact observed offer. Supply a synchronous local
predicate tied to the original title visit, local save revision and session
state. Once retired, that selection must stay retired even after reopening the
same title. Check all three conditions before the call, after download and
after verification. A fresh install can review an offer without upload consent.

An absent slot, failed download or expired observation yields Pending. A stale
result cannot replace the current presentation. An already started quarantine
can finish for the original bytes. Keep that writer and the read-only replay
bound to the original inputs on their worker dispatcher. On departure cancel
the job as well. Never retry on a newer offer or use a successful result for
an installation. Keep any later action under the original writer with fresh
evidence. The provider's conditional operations remain open.

Four additional tests exercise eligibility, changed local progress during
download, five changes during suspended replay and a replacement during
quarantine. They use synthetic inputs with the in-memory phone and store.
