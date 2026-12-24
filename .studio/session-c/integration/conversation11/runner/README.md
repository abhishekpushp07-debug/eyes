# Private conversation runner

Extract this folder outside the application repository. Use the locally authorized Session C workspace and its installed JDK, Android SDK and offline Gradle caches. All Gradle jobs acquire the shared build lock. Do not copy any generated test files or restored titles into Git.

```bash
source /workspace/tooling/env
sha256sum --status -c manifest.sha256
mkdir -p local
TMPDIR="$PWD/local" ./frozen/run-integrated /workspace/session-c
```

Use the private workspace printed by that command as `result`. Each command below runs on the disposable checkout. The opening runner archives its own XML and comparison data before the subsequent named suites use the checkout.

```bash
python3 check-negative.py "$result/evidence"
./search/run "$result/host"
./storm/run "$result/host"
./pace/run "$result/host"
./body/run "$result/host"
```

The simulation source is pinned to P11.14. The reference build uses C09 plus the seven archived phone surfaces. An optional second full commit argument to `run-integrated` can select a newer checkout that already contains those services. The source command verifies both exchange hashes, the independent input-40 prefix, actual semantic coverage, and every recorded checkpoint.

To regenerate the metrics run `python3 analytics.py "$result" "$storm_receipt" "$pace_receipt" "$body_receipt"` with the receipt paths printed by the three corresponding scripts. Omit suites not run. Keep generated workspaces, logs, XML validation data and all title-specific artifacts private. Share only the allowlisted aggregate receipts.
