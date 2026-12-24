# Episode 1 opening checks with Phase 9

Run from this directory using an integrated C revision with B P09.25 and the SessionNotices bridge.

```sh
source /workspace/tooling/env
./run /workspace/session-c --revision "$(git -C /workspace/session-c/eyes rev-parse HEAD)"
```

The runner uses an isolated temporary clone. It restores local inputs with the supplied session helper, adds the two private tests and serializes Gradle with the workspace build lock. It compiles titles and runs only the two phone tests in `cases.tsv`. A failure reports only the stage and the process status. Successful output contains numeric counts and test names. No story data or generated artifacts are retained. Use `--prepare-only` to verify source setup, `--repo` to select a local integrated checkout or `--allow-downloads` with a cold dependency cache.

Both probes use the first real episode. One binds the director directly to the lock. The other exercises TitleSession and the phone's own notice timers. The tests check a single initial request at 06:00, no unread items before disclosure, no automatic reveal after a simulated minute, and the emitting thread receiving focus on unlock. The session test also checks the exact opening gap, absence of implicit reads, and cleanup on close.

The measured source was the Session C P09.25 integration rehearsal, including the approved notice ordering and read-intent changes. The published C integration is needed to reproduce from Git. The local `overlay` is an implementation delta for the integrator and is never injected by the private runner. No persistence, platform shell screenshot or physical-device result is claimed.
