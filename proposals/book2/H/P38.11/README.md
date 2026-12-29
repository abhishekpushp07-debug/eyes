# Offline loop preparation

From this pocket use Python 3.11+ and run

```sh
cd tools/audio
python3 -B -m unittest discover -s tests -v
python3 loop.py take.wav
```

Supply 48 kHz mono 16-bit PCM. The tool creates take.loop.wav exclusively.
It prints loopStartMs and loopEndMs plus exact sample offsets and join diagnostics.
The end is exclusive. The 50 ms raised cosine fade uses the audio just before the
start so the final sample is the predecessor of the first loop sample.

The search compares up to 128 evenly sampled rising crossings on whole milliseconds
to keep both positions exact in the binding. It minimizes normalized spectral distance
between pre-crossing windows across feasible pairs. The limits of 1% full-scale jump
and 0.35 spectral distance are provisional. Off-grid or sparse crossings may need
a longer take. Production intake, codec round trips, player overlap and listener
approval remain open.
