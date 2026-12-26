# Add the next episode

Use [the demo manifest](../../titles/demo-two/title.toml) and
[its second binding](../../titles/demo-two/seasons/s1/e2.bind.toml) as a pair.
Run the commands from the repository root with [studioc installed](add-a-title.md).

1. In `title.toml`, append the next entry to the season, keeping earlier
   entries intact. For episode two, use `e2`, `2` and `e2.txt`. Number from
   1 in each season. Keep episode IDs unique across the title.
2. Put the writer's approved file at `seasons/s1/e2.txt`. Check the header
   number, the first conversation or scene, and a final lock notification.
   Resolve new speakers in `cast.toml` and deadlines in `rules.toml`.
3. Run the first four commands to check carried evidence, meters and flags.
4. Add `seasons/s1/e2.bind.toml` for targeting, staging or media. Match a
   unique prompt prefix with `[[choice]]` and its option labels with
   `[[choice.option]]`. See [anchors and target syntax](../bindings.md).
   Keep every option usable through the fallback card. Rerun the checks
   after binding, then generate the three reports.

```sh
studioc check demo-two
studioc compile demo-two
studioc doctor demo-two
studioc sim demo-two --runs 8 --seed 1
studioc art-brief demo-two
studioc voice-brief demo-two
studioc writing-brief demo-two
```

Read `build/reports/titles/demo-two/checks.md` and the brief files next to it.
In `build/reports/sim/demo-two/index.md`, both episodes should have eight
endings, zero faults, zero locks that strand the player and no rule failures.
Review missed choices. Finish episode one in the library and try **Continue**.

**Skipped-step check.** Omitting the second file produced
`SEMANTIC_SCRIPT_MISSING` and exit 1. First run the title guide’s skipped-step
check. Stay in that shell and use only its fresh temporary `$probe`.

```sh
test -n "${probe:-}" && test -f "$probe/title.toml" &&
caseDir="$probe/episode" && mkdir "$caseDir" &&
mkdir -p "$caseDir/seasons/s1" && touch "$caseDir/seasons/s1/e1.txt" &&
printf '%s\n' "contacts=[{id='guest',name='Guest',kind='ME'}]" > "$caseDir/cast.toml" &&
printf '%s\n' "id='desk'" "name='Desk'" version=1 engineApi=1 '[[seasons]]' \
  "id='s1'" "name='Desk'" "episodes=[{id='e1',number=1,file='e1.txt'},{id='e2',number=2,file='e2.txt'}]" \
  > "$caseDir/title.toml" &&
studioc check "$caseDir"
```
