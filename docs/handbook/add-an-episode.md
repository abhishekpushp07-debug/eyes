# Add the next episode

Use [the demo manifest](../../titles/demo-two/title.toml) and
[its second binding](../../titles/demo-two/seasons/s1/e2.bind.toml) as a pair.
Run the commands from the repository root with [studioc installed](add-a-title.md).

1. In the title's `title.toml`, append the next numbered entry to the
   correct season. For episode two, the ID is `e2`, number is `2`, and file
   is `e2.txt`. Keep the preceding IDs and names intact.
2. Put the writer's approved file at `seasons/s1/e2.txt`. Check the header
   number, the first conversation or scene, and a final lock notification.
   Resolve new speakers in `cast.toml` and deadlines in `rules.toml`.
3. Run the checks below. Simulate from episode one to exercise carried
   evidence, meters and flags. A clean parse alone cannot prove this.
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
Review missed choices even if all runs finish. In the library, finish the
previous episode and choose **Continue** to check the handoff.

**Skipped-step check.** Declaring the second episode but omitting its file
produced `SEMANTIC_SCRIPT_MISSING` and exit 1. Check the season directory,
file spelling and case before regenerating the pack.
