# Episode 1 list and host checks

Use a local Session C checkout with SessionPhoneHost and a session directory containing the original helper and archive. The runner reads the selected checkout through a temporary clone and installs two reviewed list adapter files there if they are absent. The first-right policy and existing test fixtures come from the selected checkout. No production API is added.

```sh
source /workspace/tooling/env
./run /workspace/session-c --revision 510acab9aae60d06d500b7d2b264c24e994f6c31
```

For the earlier baseline at 1fac47bfd1a796844ef2e75fde64028443de1083 the runner accepts --template /workspace/integrate10 to supply the equivalent phone sources and existing synthetic media fixture. Use --prepare-only to verify the inputs. The default is offline Gradle with the workspace build lock.

## What is compared

The private engine adapter builds an independent best-route replay using the project's FirstRight policy. The live TitleSession accepts the same input journal at the same actor boundaries. The two accepted journals and final world hashes must match. The route records the first two distinct group appearances followed by the episode end.

The live Selectors.conversationRows stream supplies the immutable snapshots. Each is filtered by the first group's app host, converted to ConversationCells and mounted with the production threadList and threadRow. The viewport is deliberately tall enough to check the semantics of all rows. The checks compare thread ordering, per-row preview category, displayed grapheme length, per-thread unread and app totals. Expected rows come from an independent VM history projection. The expected and live views share the production localized media formatter, so this is not an independent test of the media vocabulary.

The deterministic read policy presents the newest revealed row in the focused thread to VisitViewport and the real trackReadExposure dwell timer. This makes the read assumption explicit while keeping the list snapshot independent of device dimensions. These are list checkpoints and do not claim full chat-body visibility or end-to-end accessibility coverage.

The public-source candidate in overlay has a lifecycle-aware selector subscription, lexicon-backed row descriptions and typing phrases, plugin-owned navigation, row menus and keyed list motion. Its synthetic tests cover revealed-only rendering, row and menu taps, pause/resume, replacing a session host and rejection of detached navigation. No private title source, test outputs, pack files or captures belong in the overlay.

## Reproduce the combined path

Keep the sibling folders next to this directory. The following command installs the 15 source files from phone11-reviewed into an isolated checkout, runs the private episode checks with both phone sizes and verifies the anonymous notification policy.

```sh
python3 list11/run /workspace/session-c --revision 510acab9aae60d06d500b7d2b264c24e994f6c31 --integrated-ui --viewports
```

The command above starts at the archive root. The setup uses a local checkout and the original session helper. Restore files only through that helper. If the local Gradle cache is cold, supply --allow-downloads. The archive contains no title inputs. With --prepare-only the command checks source assembly and fixture restoration and exits before Gradle.

Without --integrated-ui, the two-file list-only overlay can run independently on the baseline. The combined overlay replaces that adapter with its automatic avatar wiring and also covers the header, live read flow and unknown-number protections. The --viewports switch adds ephemeral screen rendering. The phone and list tests use the original testkit for frame delivery.

## Numeric evidence

The values in cases.tsv are drawn from the mounted observations. Each LIST_CHECK line gives the zero-based moment, total rows, text previews, media previews, pill previews, empty previews, total preview graphemes, total unread, row compositions for the update and row recompositions for an identical update. All three repeated updates produced zero recompositions. GROUP_CREATION records whether the first item of each distinct group was an explicit group creation pill. Only the second group had that pill at its first observed appearance. LIST_ROUTE gives the accepted first-right input count and agreement with the replayed journal and final world hash.

The local goldens.tsv file stores the order of the observed numeric tuples by checkpoint. Each tuple contains the thread ordinal in the cast, the category ordinal (text 0, media 1, pill 2, empty -1), grapheme length and unread. It is a provisional regression baseline derived from the run after the independent comparison passed. It does not represent owner approval. The runner checks that baseline separately from the VM comparison. No thread name, text, sender, action journal or media asset appears in the TSVs.

The total unread at these three moments was zero under the defined focused read policy. Positive unread was independently observed in the mounted opening, and the live two-conversation test exercises the boundary at 299 and 300 milliseconds. The viewport checks report the width, height, text scale as a percentage, dark theme flag, number of checkpoints and total checked row occurrences across them.

## Observed comparison

The mounted first-right replay accepted 35 inputs and matched the independent journal and final world hash. The first group, second group and ending lists contained 6, 7 and 16 rows. The 29 ordered observations matched on repeat with the combined UI wiring. The six viewport configurations covered 18 in-memory list frames and 174 checked row occurrences. One early host-switch test incorrectly invoked a Compose click after its node had detached. The final test closes the writer while the control is attached, verifies the tap has no effect, then separately checks the old navigator after remount. The combined chat run passed all eleven tests in seven suites. The offline build took one minute and 41 seconds.
