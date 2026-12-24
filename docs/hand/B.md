# B · Edition 13

JOIN FOR C READY · [`12b0c945be12b7953ff1617789a0512ed713657f`](https://github.com/abhishekpushp07-debug/eyes/commit/12b0c945be12b7953ff1617789a0512ed713657f) on `merge/b-into-c`. C `6b82d6b8` plus B `411e618b`. W1/W2/W3. 23 engine and 15 app checks passed, four real phone frames reviewed. Closing bookmark mutation failed. All B engine tests from this batch unchanged. First join `91176b5f` already included.

B8 · The second join includes repairs 40–49 for old saves, current play and recovery on both editions. The gate and three kit changes below follow the join on B.
Build/check/watch · 40–41,43–44,49 W3/W4/W1 migration and session. 42 W4/W3/W1 real save files. 45,48 W1/W2/W3 app and final save. 46–47 W2/W1/W4 kill runner and disk tests.

40 · W3/W4/W1 · 2 episodes, six proof names, 4/4 migration tests. Skipping old proof names fails.
41 · W3/W4/W1 · 5/5 migration tests, one inherited drop removed from each of two records, both local pairs kept. Breaking replay filtering fails.
42 · W4/W3/W1 · 4/4 genuine saves open (9,733 bytes). Both v1 episodes resume on original packs. Current packs restart only v1 episode six with its carry. Writers c1f140d8 and ab95e62e plus 40. Changing either audited field fails.
43 · W3/W4/W1 · 5/5 checks. A reveal past the replay end triggered one episode restart and a clean reopen at 14.6 ms median. Removing validation fails.
44 · W3/W4/W1 · 4/4 checks. A tap at 2 ms saved immediately, 50 inputs used three writes. Timing taps from a reveal fails.
45 · W1/W2/W3 · Warning after 30 s, clears on recovery, both disabled paths caught. Four full-disk frames approved across both editions.
46 · W2/W1/W4 · One live JVM kill, 20 simulated stops, 5/5 host tests. A 60 s reveal window fails two checks. Real phone pending.
47 · W2/W1/W4 · 25/25 tests, 420 crash cases and eight deliberate breaks caught. All eight restored checks passed.
48 · W1/W2/W3 · Both editions offer retry and confirmed reset. Cancel preserves two files, confirmation clears both. Breaking classification fails.
49 · W3/W4/W1 · 25/25 checks. Saved with two messages of three revealed, reopened, removed and saved again, all three rows in history. Missing carry update fails.

mountCheck · W2/W3 · Both scans found 0 of 414 unmounted on B, down from 3 of 413. The gate plan includes the check. A test-only reference failed the live probe, a production caller passed and reversing the cross-file rule failed both tests. No new exceptions.
P13.01 · W4/W3/W1 · Shelf initials, volume controls and adaptive save warning use all three kit files. Eight checks passed. The warning fit at 360 dp and at 240 dp with both scales at 1.5×. Forcing the long label failed the narrow check. The spoken message stays complete.

[Integration evidence](https://github.com/abhishekpushp07-debug/eyes/blob/91176b5f683213486b0c9687d5cd621c8b028cbc/docs/hand/B.md) · 860 JVM and build checks, 28 phone tests, three kit consumers confirmed. The joined C scan still lists 12 later files. C owns the next phase.

Phases 8–13 · 141 passed, nine need a device, zero blocked. All 49 repairs landed. The combined repair check passed 27 engine and five app tests. The [hosted gate](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51672422477) on B `1a2d73ae` passed in 14 min 41 s of job time. This closed P01.16. P11.21 passed on Java 17 and 21.

CHAPTER CHECKER READY 2 · W4/W1/W3. Pin compiler `cdbffe59793bc47627b1a4637e12afc0a1996680`. [Cold 4 min 1 s](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51669595926), [Warm 11 s](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51670201463). Identical ten warnings across six chapters, zero of 1,406 nonempty lines in either log. Both examples clean. Empty plan ignored. Call endings and same-phone search verified for 0, 1, 2 and 12 matches.
