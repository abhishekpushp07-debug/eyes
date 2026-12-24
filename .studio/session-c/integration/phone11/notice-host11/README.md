# Opening through the phone host

Run this check with a local Session C checkout containing the session host, playback navigation, notice surfaces and the original session helper. The default revision is the local C checkout's HEAD. The source of SessionBot, Bot and RunTrace is pinned together at B 5fee90a99298d0113ed64c2c87d90310d7b3f87f. Later simulation reports add dependencies to RunTrace outside the opening test.

```sh
source /workspace/tooling/env
./run /workspace/session-c
```

For the original C 1fac47b rehearsal, the P10 host sources came from the private integration template. The files are read from the template without changing it.

```sh
./run /workspace/session-c --revision 1fac47bfd1a796844ef2e75fde64028443de1083 --template /workspace/integrate10
```

Use --prepare-only to verify the source setup, --repo to supply a different local checkout and --allow-downloads to use a cold Gradle cache. The script runs offline by default, serializes Gradle under the shared lock and discards its temporary clone. The only cross-module helper is SessionDigest from the engine test source set. It exposes an input count and the final world hash to the test. The hash, source data and action labels are kept out of the receipt.

The test mounts the production lock, banner, persistent alert and home pill with the real SessionPhoneHost, SessionNavigation and bindNavigation. Phone actions go through the mounted host. The bot drives semantics and the controller reports focus over the lifecycle. The route-specific count and input controls are the opening placeholders described by P15.18.

Three pairs of observations check the first notice, the first group and the creation of the second group. The checks cover the semantic action, visible lock stack, banner, previous or next focused context, story time and unread totals per app and thread. Separate comparisons include positive unread observations between checkpoints. The read policy qualifies displayed live keys after the 300 ms dwell. The final VM hash comparison uses the matching accepted inputs even when the VM has generated more pending rows than the visible boundary.

The current receipt includes two bot visits to Home through the mounted home pill. These visits interrupt exposure and account for the difference in dwell-mark totals from the earlier opening-only runner. A positive badge observation samples the current publication and can include the same unread messages more than once. The private test mounts the navigation bindings directly. Full-screen layout and restart ownership have separate SessionShell tests.

## Portable checkout

The local Git object database must contain both the selected C revision and the B simulation object. A normal full clone including the B branch satisfies this. A single-branch shallow clone may lack the simulation object. The helper reads existing objects and never contacts GitHub. The archive supplies no secrets or title files. Verify the receipt by comparing the successful command's numeric output with cases.tsv. The parent archive README lists the pinned reproduction command.
