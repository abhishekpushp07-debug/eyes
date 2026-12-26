# Release campaign

The release run is pending. Only the small control has run. Three carried mini seasons
finished normally. Repeating the same seeds with an impossible pin deadline still
finished every episode and reported three rule violations.

Run `:sim:finalCampaign` with the release selection that contains the reference title.
It reads the checksummed packs in `build/releaseTitles`, carries each ending into
the next episode and draws the standard random, cautious and weighted policies.
The 90-second limit covers all 24,000 seasons on four workers, including rule checks.
A fault, an exhausted input budget, a dead end, a missing lock or a broken rule fails
the run. Episode 5 must set exactly one of the three ending flags on every route.

Copy the measured table from `build/reports/campaign-final.md` here after the run.
It lists title and episode content hashes, elapsed time and ending counts in rule
order. Lines count distinct executable source locations reached. Options count
distinct choices accepted. Keep both raw reports, the unfiltered campaign JUnit output and the selected
compiler directory together. The [export](../release.md) verifies the exact
JSON bytes used for the limits, the table, revision and ordered pack digests.
The 51 synthetic reader and export cases at 0ec07044 measure these controls.
They supply no release timing or season count.
