# P35.15 · Transfer a paused visit on current C

RESUME.md and the original test keep the earlier C 26c75944 reproduction. The current C test host
requires an owner and a handoff slot. A successful pause clears the active owner. Only the serial
writer may then transfer the paused visit, using a null owner.

## Replay

Use local Git objects for the three commits, Bash 4+, GNU sed, sha256sum, Python 3, patch and JDK 21.
Set LIB to the absolute jar directory described in RESUME.md. From the directory containing
paused-check.sh run the following commands.

```bash
set -euo pipefail
: "${LIB:?Set LIB to the absolute jar directory}"
repo=$(git rev-parse --show-toplevel)
RUN=$(mktemp -d)
A="$RUN/proposals/book2/A/P35.15"
C="$RUN/proposals/book2/C"
TECH="$RUN/tech"
export RUN A C TECH LIB
mkdir "$TECH"
git -C "$repo" archive d5a28809c406695a07e4a10af27a3282f40acdbc \
    proposals/book2/A/P35.15/{src,resume/src,RESUME.md} | tar -x -C "$RUN"
git -C "$repo" archive 56a9e653da7499ccd7483c993f4245e5367715f6 \
    proposals/book2/C/P33.{04,06,07,08,09} | tar -x -C "$RUN"
mapfile -t paths < <(cut -c 67- "$C/P33.07/technical.sha256")
git -C "$repo" archive 5318a2bce38e7d2a08aaed51390d89613e977155 "${paths[@]}" | tar -x -C "$TECH"
CHECK_OLD=1 bash paused-check.sh
```

The original call on line 47 must fail compilation against current C for exactly the missing slot
and incompatible owner arguments. The runner checks both diagnostics with Kotlin 2.5.0.
It adapts only a hashed temporary copy, rejects the retired owner, transfers with a null owner and
rejects a second attachment. The recap and warning leave the clock paused until the heading is
dismissed. The first sample retains 4,000 units and 2,000 ms on the prompt. Only active time is charged.

Expect 12 phone tests, 13 realtime checks and StreamPluginTestKt exit 0. The C host uses its verified
17-source projection and default grammar. This is synthetic JVM compatibility evidence. The test-only
stream visit, in-memory handoff and clock do not establish production integration, storage, SHOT,
device or official acceptance.
