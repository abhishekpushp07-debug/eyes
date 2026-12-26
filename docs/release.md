# Internal release

Run on a clean, tagged checkout with full history, the approved application ID and launcher icon, Python 3.11 or newer and the Android build environment. Keep the output directory, mapping and any signing material private and outside the checkout. The tag supplies the version name and the reachable commit count supplies the version code.

Set `STUDIO_TITLES` to the approved comma-separated title IDs. The selection must include the first ID in `script/model/src/test/fixtures/catalog-ids.txt` because the campaign loads that release. A missing campaign title or shallow history stops the script before Gradle. From the repository root run the following with an unused destination in an existing private folder.

```sh
tools/release/build-internal.sh "$HOME/private-builds/internal"
```

Signing uses the four Phase 1 environment variables `STUDIO_KEYSTORE`, `STUDIO_KEYSTORE_PASSWORD`, `STUDIO_KEY_ALIAS` and `STUDIO_KEY_PASSWORD`. Keep them out of shell history and logs. A partial set fails. With all four absent, this command explicitly requests an unsigned release through `studio.internalUnsigned`. Ordinary release tasks still require signing. An unsigned APK cannot be installed. The script never substitutes the debug key.

The full gate runs with its usual test fixtures. Release assembly uses only the approved titles. The final campaign, size check, release audit, spoiler scans on both archives and slice check must all pass before the script exports anything. Gradle intermediates stay in the local build directories on failure.

The private folder contains the AAB, the single unfiltered release APK, the R8 mapping and `provenance.json`. Provenance records SHA-256 for each packaged episode, the commit, version, signing status, UTC date and pinned tool versions. The script scans private copies of both archives and verifies those copies and the originals again before delivery, including the mapping. Both sets of pack paths and hashes must also match the compiler indexes in `build/releaseTitles`. Agreement between the archives alone would miss a shared omission. Repeat to a fresh destination and compare the two JSON `packs` objects for reproducibility. Keep the mapping with its matching build. Use `tools/device/first-run.sh` on the signed APK for installation and launch checks.

## Evidence for a fresh checkout

Use one clean checkout with full history on the private runner. The script runs
the reference-only debug test first, then the ordinary gate with the complete
debug catalog. For a manual run, prepare the solo result before the gate.

```sh
reference=$(head -n 1 script/model/src/test/fixtures/catalog-ids.txt)
./gradlew --no-build-cache "-Pstudio.solo=$reference" :app:testDebugUnitTest --tests studio.app.SecondTitleTest
```

Keep both JUnit directories. The solo run writes
`app/build/reports/slice/soloDebugUnitTest` outside the ordinary test search
path. The gate writes `app/build/test-results/testDebugUnitTest` and restores
the full catalog. The reader requires one passing `shippedCatalogAndSaves` in each
directory with its actual mode and the current Git revision. Do not switch
revisions, clean outputs or filter the hub results before reading them.
Select the approved titles for the release tasks only.
Keep the dedicated JUnit result from `:sim:finalCampaign`, both
`build/reports/campaign-final.json` and `build/reports/campaign-final.md`,
and the selected compiler output in `build/releaseTitles` together until
the slice reader finishes. Keep them local. The reader checks the single
passing campaign against the checkout revision, the title pack, six
episode packs in manifest order and both raw report hashes. The export
must also match both archive inventories to that same compiler index.
Keep the full output, including the one campaign proof line.
The export calls the reader once with a fresh private receipt location.
It checks the budget against the same JSON bytes used for the campaign
proof. After the reader succeeds, delivery requires the recorded revision
and all seven reference pack paths and hashes to match the staged archives.
The temporary receipt stays outside the delivery directory. Keep a dedicated
checkout for this run. Other reports still require stable build outputs.

The final verification can also run `gate sliceCheck` after preparing that
release evidence on the same checkout. Leave the release selection unset for
this invocation. The two-title test needs both titles, and the miniature test
fixture must never be selected for release. Do not run the campaign twice.

## Review media

For an internal playtest only, set `STUDIO_REVIEW_MEDIA` to an absolute, private directory outside the checkout. Each selected title gets a subdirectory named by its ID. Put only approved additions under `assets/img/eN/*.webp` or `assets/audio/voice/eN/*.ogg` there, optionally with a matching `.peaks.json`. Use the same media IDs the bindings or compiled pack expect.

The staging task copies the normal allow-listed sources into `build/internal-review/titles` and adds those files. Name collisions fail. The original titles stay unchanged. Both strict and release compiler modes, the identity check, spoiler scans, budget and release audits remain active. Provenance marks these handoffs with `reviewMedia`. Never distribute a review handoff publicly. Unset the variable for normal release inputs.
