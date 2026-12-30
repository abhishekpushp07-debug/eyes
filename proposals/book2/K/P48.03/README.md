# P48.03 · Clip playback contract

Isolated Kotlin/JVM draft for `:media:video`. Pass a monotonic millisecond function to
`FakeVideoEngine`, for example `FakeVideoEngine(clock::monotonicMs)`. The single-caller
fake opens valid clips directly in `Ready`. Poll `frame()` after advancing test time.
The flow reports transitions only. Reaching `Ended` requires a sample. Frames start at
zero, steps pause, seeks clamp and speed accepts normal or half rate. Closing freezes
the frame and drops the borrowed surface. Opening another clip closes the previous one.
If a state collector opens a clip while the previous one is closing, the newest open wins.
When sampling emits Ended and a collector replaces the clip, the interrupted still request
returns null. Query the replacement separately. The retired frame stays frozen.
A pause that reaches the end leaves an immediate replay running. The next pause
can stop that replay at its own sampled frame.

A missing local size pair or `loseDecoder()` selects the 2D fallback. The fake assumes
a still every second. `stillFrame()` gives the nearest available still, preferring the
earlier one on a tie. The exact evidence frame and clock keep their original meaning.

## Reproduce

From a directory with a JDK and the existing Kotlin 2.5.0 compiler, stdlib, Kotlin test,
coroutines 1.11.0, JUnit 4.13.2 and supporting jars in `lib/`, choose a fresh output path.

```sh
mkdir -p build/k2
bash proposals/book2/K/P48.03/run.sh lib build/k2/clip
```

For the isolated layout use `bash K/P48.03/run.sh lib build/k2/clip`. The runner uses
temporary doubles for `Surface` and `AssetId` outside the module and writes `api.txt`
in the output directory. The runner checks nine playback tests and one surface-reference
probe on JVM 17. It also checks the public API dump for player-library references.

The probe covers reference lifetime only. Android, real decoding, rendering, captions,
device checks and integration remain open. Retain P48.02, P24.02, P14.03, P25.25, Book 1 GO,
approved immutable P26.01 and P42.25 GO. This draft gives no acceptance or release credit.
