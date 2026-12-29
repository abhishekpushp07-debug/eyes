# Delivery and episode access

This isolated JVM proposal extends the sealed EpisodeAccess in D P39.02 from `book2/work-d` at `5860654c891e3a85996fe8dac7199eab4b73d4f7`. Keep sibling P43.02 beside it. Use Bash, JDK 21 and the pinned Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Supply D's source directory directly. The test module compiles both proposals together without copying or editing D.

```bash
P39_02=/absolute/path/to/D/proposals/book2/D/P39.02 JARS=/absolute/path/to/jars bash check.sh
```

Seven local methods include a twenty-row priority table. Seven unchanged AccessPolicyTest methods are separate D controls. No product build, app screen or service is involved.

## Inputs and order

Use the ChapterDelivery overload for the engine's authorized selection. The caller supplies one trusted snapshot of the selected pack, the ordered manifest, transport observations, local verification markers, completion, ownership, release, compatibility and storage. The selected pack must appear in the manifest. Every required file must match the selected title, chapter and release version. Reject duplicate names, inconsistent transfer totals, negative sizes and totals outside Long. A marker is valid only for the exact current contents of that versioned file. The verifier must invalidate it on removal or replacement.

An opaque NoNext keeps its reason. Reject a selection mismatch or missing recorded predecessor for this title. A valid next chapter checks app compatibility and release, then ownership, delivery, live wait and readiness. The first unverified or absent file in manifest order sets the displayed state. Progress weights bytes across all required files. Download sizes exclude bytes already present. A positive deficit matters only before installation and verification of every file. Even 100% or an Installed transport observation without verification leaves access pending. Failed shows the remaining download size. Integrity cleanup and explicit retry stay with the writer. This policy performs no transport, completion or deadline writes.

The older AccessDelivery overload remains available for trusted, already aggregated answers. Never pass a raw transport state to it for a chapter.

## Integration holds

A21 P35.07 now distinguishes Available(key), PackMissing(key), SeasonComplete and EngineTooOld. D17 still exposes opaque NoNext. Do not reinterpret it or derive a key from a missing file. An approved mapping must preserve profile, title, season, checkpoint and revision, then recheck the handover after restore or installation. Only a fresh available key can authorize a start. This synthetic proposal has no production session binding, disk verifier, P26.04 integration or exhaustive hub and phone callers. Retain Book 1 GO, P26.01 and P42.25 holds. This is partial evidence for P43.07.
