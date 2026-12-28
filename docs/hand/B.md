# B · Book 1 · 28 December 2026 IST

[Previous B](https://github.com/abhishekpushp07-debug/eyes/blob/004ad8804d36bae5d166c39bb74dc72f88adf27c/docs/hand/B.md) · A 0ffa36b4 · E 392d4a7c.
One lead (model and effort unknown), three gpt-6.3-astra ultra workers. No integration or ledger credit.

## P25.18 · E on authorized release integration

- [f1a127f0](https://github.com/abhishekpushp07-debug/eyes/commit/f1a127f0b017b9fadd38c7329caa81b1aae64a0e) changes tools/release/build-internal.sh and tools/release/test_build_internal.py.
- B 004ad880 exported all six bad cases. Changed same-length library bytes with matching audit hashes and unchanged packs, stale budget or native header, duplicate header or JSON field and changed native bytes now stop before scans and slice. No output or staging residue.
- bash -n and python3 -m unittest discover -s tools/release -p test_build_internal.py passed (13/13 synthetic). Independent staging and rehash checks 21/21 + 7/7 before final single-header guard, then duplicate LF and CR cases rejected 2/2. Producer fields checked against NativeReport and SizeBudget.
- Keep E's staged audit hashes. In that same copy loop check the AAB against size-budget.json bundleSha256 and the sole native.txt header, binding nativeSha256 to all native bytes. Preserve solo, history, baseline, compiler and canonical pack checks, both reports, campaign receipt, scans and slice. Do not retry blocked E writes 634eb179 or da3211d2.
- Include test_library_changed_after_measurement_with_matching_audit_prevents_delivery and test_measurements_must_identify_staged_bundle_and_native_report. Preserve 0cb0339d and 33493ce5 requirements in prior hand.
- No Gradle, SDK or device run. Need selected signed build with actual STUDIO_BASELINE_BUNDLE, paired AAB hashes, matching settings, ART and packs, both ARM sizes and headroom, eight alignment checks, sizeBudget and releaseAudit. Verify twin exports, forced scan failure, mapping, provenance, install and start.

## Unchanged

- P19.24 D/E measure fallback slots 0/1/3. Explicit 2/4/5 page 0, one logical line each. Six of 22 comparisons red at 0.001, four historical inputs unresolved.
- P24.06–08 await E from .01. Preserve sparse normals and 2D fallback. P25.03 first-right 82/90 remains red. No accepted fixture or full gate rerun.
