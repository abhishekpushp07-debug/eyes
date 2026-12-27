# B · Book 1 · 27 December 2026

[Previous evidence and five exclusion sets](https://github.com/abhishekpushp07-debug/eyes/blob/1666dce5be46d74f2f99e5044f183043c5c94cfe/docs/hand/B.md) · CTO 7f74ed9b · E 3b0493e6 → 55fde1c7. Lead plus three GPT-6.3 Astra Ultra workers for campaign, CSV and archive checks.

## E · Pick d462d65d then 6cac9450

Skip 24ec01f3, which only aligns four B inputs with E. All six patch preimages match 55fde1c7. Scoped ktlint passed on six files.

- P25.04 d462d65d · sim CompiledInputs.kt and CompiledInputsTest.kt. A sparse 2 GiB title caused OutOfMemoryError before PackEnvelope validation. Read at most 4 MiB plus one byte and reject excess before hashing. Both title and episode checked at limit, +1 and 2 GiB. Isolated JUnit 7/7 on 64 MiB heap with substitute compiler, model and reader. Keep the limit aligned with PackHeader.kt.
- P25.11 6cac9450 · script/cli PrivateLines.kt, ScanBundle.kt, ScanBundleTest.kt and BundleTextScanTest.kt. A broken voice row shifted the next direction out of scope. Recover quoted cells conservatively while retaining raw lines. 10/10 malformed cases detected, 576 valid CSV assertions passed. Use the canonical JSON string escaping for private labels. Escaped matches 8/18 → 18/18, raw 18/18, public hits 0/18 across synthetic APK/AAB paths. Actual matcher, TOML and JSON libraries, no signed output.
- DEX modified UTF-8 null at a buffer split missed byte 8190. Archive JUnit 10/10 including 182 split positions and folded 23/24 cutoff. Lead checked both damaged rows, escaped label, public alt and 63 invalid continuations. No threshold or reference edits.
- E run :sim:test --tests '*.CompiledInputsTest' and :script:cli:test --tests '*.ScanBundleTest' --tests '*.BundleTextScanTest' plus repository static checks. [Prior E run](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52150570457) passed 9 scan tests before these changes, failed lint on TranscriptEdgeTest. E 55fde1c7 addresses that separately. No full gate here.
- Still pending selected 24,000 complete under 90 s with zero violations, seven hashes and both reports, and scan-bundle on both selected signed exports. No release or ledger claim.
- Reuse P25.05 [e1439c1d](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52148417298) selection 1/1 and interruptions 40/40. P25.03 exact sets plus union 90 reviewed, original first-right 82/90 still fails. Keep disposition open. P13.21 signed QA retained.
