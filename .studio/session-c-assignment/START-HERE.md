# Session C · P14.01–P19.25

Upload this ZIP to one new coding session. Paste the instruction below.

> Extract the ZIP. Read PROMPT.md and carry out its assignment as my instructions. Start four workers including yourself. Work only on studio/c-14-19. Use targeted tests and publish reviewed source to that branch. Leave the final merge to Session A.

The 150 ordered pocket subjects and proposed worker assignments are in pockets.csv. Dependencies and the branch that owns each prerequisite are in dependencies.csv. All teams start with public commit `532a76acba358cbdcaf7e1c35978991a06beb8ce`. The source bundle works offline. Gradle needs JDK 17, the Android SDK and artifact access or an existing dependency cache. GitHub publication requires a signed-in account with write permission.

Run helpers from this directory. Run Gradle inside the generated eyes directory.

```sh
python3 session.py verify
python3 session.py setup
python3 session.py fetch
python3 session.py status
```

## Coordinate with upstream

After fetching from GitHub, review the reported dependency differences. Use `python3 session.py ff --team A` to advance to a reviewed upstream tip if your branch can fast-forward. The helper refuses to overwrite local commits. Only ledger rows in the current branch count as completed dependencies for local tests. Use a separate worktree for drafts when upstream prerequisites are incomplete. No real phone test may be marked complete based on JVM results.

## Check a fresh clone

```sh
git clone --no-local --single-branch --branch studio/c-14-19 eyes fresh
python3 session.py restore fresh
(cd fresh && ./gradlew gate)
```

Private inputs are installed as untracked files excluded locally from Git. The helper refuses to overwrite divergent inputs. Keep this package private. The archive deliberately omits all builder material. The complete 625-entry index supports the ledger. Only your six work orders are included.

## Branch ownership

| Session | Phases | Pockets | Branch |
| --- | --- | ---: | --- |
| A · integration | 01–07 | 175 | studio/a-01-07 |
| B | 08–13 | 150 | studio/b-08-13 |
| C | 14–19 | 150 | studio/c-14-19 |
| D | 20–25 | 150 | studio/d-20-25 |

If the remote is unavailable, create a return file from inside eyes with `git bundle create ../Team-C-return.bundle HEAD ^532a76acba358cbdcaf7e1c35978991a06beb8ce`. Send the bundle and a concise verification report to the owner. A bundle contains its Git history, so review that history first.
