# Phase 10 · Save and recovery review

This is staged implementation evidence for Session A. The shared branch already contains the pack source and cache. P09.25 remains open. Episode 1 at NORMAL finished in 665,161 ms, below the 840,000 ms lower bound. Its longest wait was composition. The fresh-clone gate with this draft reached 235 engine tests with 234 passing and the timing test failing. The pause interrupted the remaining tasks. The thresholds are unchanged.

| Check | Observed result |
| --- | --- |
| Interrupted store operations | 420 interruptions across 30 saves, 0 recoveries outside the latest or previous complete save |
| Codec integrity | All 638 single-byte flips and all 638 strict prefixes rejected |
| Episode 1 best route | 36 inputs, 739 bytes against a 65,536 byte limit |
| Size stress vector | 300 inputs, 819 bytes. Repeats the input vector because the episode ends after 36. |
| Late Episode 1 load | Median 17,345 microseconds over 11 samples against a 40,000 microsecond budget |
| Episode 1 history | Median 5,577 microseconds over 11 fresh histories after warmup, below 10,000 |
| Mini compaction | 664 to 619 bytes at the first episode boundary |
| Burst and flush | 50 accepted inputs in 1 second, 3 writes, 50 inputs present after flush. Reveal interval at least 2 seconds. |
| Failed writes | Five failures followed by a successful retry. Delays 1, 5, 30, 60 and 60 seconds. |
| Two-title isolation | 0 crossed paths and 0 changed bytes in the other slot. A closing session retains the writer lease while its IO drains. |
| Uninterrupted comparison | 200/200 matching reopens with 246 writes. With every tenth write failing, 200/200 matching reopens and 267 write attempts. Both final hashes match the uninterrupted run. |
| Save inspection | 12 fields, corrupted file exits 1 |
| Android | Debug build succeeded. Backup-related lint warnings 0. Mini assets verified against all 3 indexed digests. |

The last acknowledged journal prefix is durable. An abrupt kill can lose inputs displayed while a write is pending. The coalesced writer can acknowledge them after a successful flush. A separate synchronous journal would require a review of the three-write budget.

## Physical phone checks

No phone was available. P10.06 still needs the file contract on Android. P10.18 needs backup, clearing a disposable installation and restoring it. P10.25 needs 20 force-stop and resume rounds on the device, with 0 device rounds recorded so far. The shell simulation is only preparation. The device script checks the dedicated test application ID and mini digests before installation.
