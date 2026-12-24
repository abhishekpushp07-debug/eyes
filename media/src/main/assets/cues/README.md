# UI impulses

Run `python3 tools/assets/tones.py` with FFmpeg 7.1.5 and libvorbis, or append `--check` to compare every encoded byte. No audio tool runs in the Android build. The 13 independent effects are original, nonmusical sine and filtered-noise transients. The SHAPES table defines frequency, duration, attack, decay and noise fraction. A fixed integer noise seed and bit-exact muxing make each build reproducible.

Each file is mono Vorbis at 24 kHz. The longest lasts 295 ms. Voices, ambient recordings and the tension layer use separate Opus assets.
