# Delivery and episode access

This isolated JVM proposal extends the sealed EpisodeAccess in D P39.02 from `book2/work-d` at `5860654c891e3a85996fe8dac7199eab4b73d4f7`. Keep sibling P43.02 beside it. Use Bash, JDK 21 and the pinned Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Supply D's source directory directly. The test module compiles both proposals together without copying or editing D.

```bash
P39_02=/absolute/path/to/D/proposals/book2/D/P39.02 JARS=/absolute/path/to/jars bash check.sh
```

Three local methods include a twenty-row priority table. Seven unchanged AccessPolicyTest methods are separate D controls. No product build, app screen or service is involved.

## Inputs and order

Use the four-argument AccessPolicy.access overload after the engine supplies an authorized selection for this title, with ownership already checked. Use one trusted snapshot of selection, recorded completions, release status, app compatibility, storage and delivery. UnitId is a file key in P43.02. The coordinator must aggregate the entire chapter first, including exact version checks for every required file. Supply Installed only after all files pass local verification. The selected key must match the delivery key exactly. A single installed file cannot establish chapter readiness.

An opaque NoNext retains its original reason. A mismatched selection or missing recorded predecessor for the same title is unavailable. For a valid next chapter the order is app update, release, delivery, live wait and ready. An installed chapter needs no new space. A missing chapter with a positive space deficit reports the deficit in bytes. Pending or a zero-length transfer reports zero progress. Full progress still waits for verification. Failed reports the download size for display only. The transport retains the failure reason. An integrity failure still requires cleanup and explicit retry. Reading this policy never starts a transfer, changes completion or moves a deadline.

## Integration holds

A20 P35.07 exposes Next.None with SeasonComplete, PackMissing and EngineTooOld. D's NoNext reason is still opaque. Preserve it as terminal in this fixture until an approved engine mapping can distinguish these cases. The local AccessBlock reasons are provisional. The actual P35.07 restore and selection contract, D's updated handover, P26.04, chapter aggregation, and exhaustive hub and phone callers remain open. Retain Book 1 GO, P26.01 and P42.25 holds. This is partial evidence for P43.07.
