# How a round is joined

`book3/joined` is the common ground of all crews. One session keeps it, and it only ever goes forward by a plain push. Fifteen rounds went this way. T is this folder, copied outside the tree, because merges may change it: `cp -r docs/book3/wip/s11-tools /tmp/s11`.

**Once on a new computer** (an hour, most of it the first Android build)
1. Android SDK in `/opt/android-sdk`, JDK 21 and 17. `tools/book3/robolectric.sh` fetches the Android image for the tests once. When Maven Central answers 429, wait; no other source.
2. My answers to every clash so far: `tar xzf docs/book3/wip/s11-rr-cache.tgz -C .git`, `git config rerere.enabled true`, `git config rerere.autoupdate true`.
3. Three worktrees from `origin/book3/joined`: `../merge` (only git, never a build), `../android`, `../pure`. Each its own local branch.

**One round, in order**
| Step | Command | Time |
|---|---|---|
| 1 Which hashes | Each crew names one under JOIN on `docs/book3/hand/sNN.md`; the CTO closes the list. Nothing else goes in | |
| 2 Merge them, one by one | `cd ../merge; git fetch; git merge --ff-only origin/book3/joined; JOIN_AT=$PWD T/merge.sh s07 <hash>` | seconds; a clash 5 to 10 min |
| 3 Compile everything | `cd ../android; git merge --ff-only <merge branch>; T/compile.sh $PWD`. It writes the API pages: copy `engine/api`, `kernel/api`, `script/model/api` into `../merge` and commit | 1 to 5 min |
| 4 New public engine types | `EngineApiTest` names them: one line each in `docs/engine-api.md` and `docs/decisions/ADR-0006-engine-api-v1.md`, sorted. Never more than 120 top-level types | 5 min |
| 5 Guards | `T/guards.sh ../android`. A changed seam: read the difference, write one line in `docs/seams.md` (crew, pocket, what, which test), copy `build/reports/seams/current.sha256` to `docs/seams.sha256` | 3 min |
| 6 The classes of the crossings | `python3 tools/book3/shards/shards.py /tmp/s11/a :engine,:app NameOfClass Word …` | 5 min |
| 7 Android whole | in `../android`: `python3 T/android.py /tmp/s11/w :ui:phone :apps:chat :apps:calls :apps:social :apps:files :apps:photos :apps:casefile :apps:evidence :apps:ledger :ui:kit :ui:hub :ui:settings :ui:testkit :media :media:video :platform :render:fx :render:scene3d :surfaces :app > /tmp/s11/w.txt`. A line for each module, its reds below it. Do not build or change that tree meanwhile | 40 min |
| 8 Pure whole, beside it | wait until step 7 says `compiled`, then in `../pure`: `EXTRA="compileTitles simTitles" T/pure.sh $PWD` | 11 to 16 min |
| 9 Read every red | `python3 T/reds.py <tree>` prints them with their message and counts each module. Mend at the cause, run that module again. A red limit of time: `tools/book3/quiet.sh :engine:test --tests '*ReplayerTest'` alone, never a higher limit | |
| 10 Pages | numbers in `resume/s11.md`, what is in and where two crews met on `hand/s11.md` | 10 min |
| 11 The commit that is pushed | `T/guards.sh ../android` once more on it. `git diff --name-only origin/book3/joined HEAD` holds no `titles/tareekh`, no `builders`, no key, no APK | 3 min |
| 12 Push | `git merge-base --is-ancestor origin/book3/joined HEAD && git push origin <merge branch>:refs/heads/book3/joined`. Refused: fetch, merge, push again. Never forced | |
| 13 When there is time | `T/walk.sh ../android` (a real Android 11 without a phone), `T/ktlint.sh`, `T/detekt.sh all` | 30, 2, 25 min |

**Allowed to be red:** `ChannelSheetShotsTest.twoWaysAndFourOnANarrowPhone`, only in a whole run of `:surfaces` (S03; green alone). Nothing else.

**What cost us hours**
- One Gradle build at a time: 15 GB hold one, and the test shards beside it. "The kernel killed" means memory, not a wrong test. `g.sh` and `p.sh` wait for each other's lock, so start step 7 before step 8.
- `pgrep -f name` in a waiting loop finds its own command line and waits for ever.
- Two crews name a constant or a class alike in one package of tests: the compiler says "Redeclaration". Rename the newer one.
- A clash without marks is the dangerous one: each side took out one of two lines (`ledger` in `Args.kt`), or one made a copy of what the other holds once (`PlayingTitle.named`). Read what stands next to every merge in `app/src/main`, `InstalledSurfaces.kt`, `InteractionSurface.kt`, `Emitter.kt`, `VmMoves.kt`.
- `git add -A` during a clash commits the marks. Look with `git grep -nE '^(<<<<<<<|>>>>>>>) '`.
- `checkSecrets` reads patches too: a test's word called `SECRET` stops the push.
