# UI impulses

Run `python3 tools/assets/tones.py` with FFmpeg 7.1.5 and libvorbis, or append `--check` to compare every encoded byte. No audio tool runs in the Android build. The 15 independent effects are original sine and filtered-noise transients. The SHAPES table defines frequency, duration, attack, decay and noise fraction, and a second frequency for the two tones of a call. A fixed integer noise seed and bit-exact muxing make each build reproducible.

Each file is mono Vorbis at 24 kHz. The longest lasts 390 ms. Voices, ambient recordings and the tension layer use separate Opus assets.
