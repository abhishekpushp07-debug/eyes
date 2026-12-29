# Offline room treatments

From this pocket run `cd tools/audio && python3 -B -m unittest discover -s tests -v`
with Python 3.11+ and an existing FFmpeg with loudnorm, aecho and acompressor.
The simulation fingerprints its local binary for same-machine comparison.
It measures gain before normalization and LUFS and true peak after resampling.

Pass a trusted encoder Path and its expected SHA-256 from the intake lock to
`treat(dry, name, encoder=path, expected_sha256=digest)`. Supply mono 48 kHz
s16le bytes with headroom. Keep dry bytes beside the wet take in author storage.
Normalize only the returned bytes before encoding. Include the hall tail when timing.
Optional additions map a new name to integral highpass and lowpass cutoffs in Hz.
The fixed four chains remain reserved.

Production lock, intake CLI, dry storage and packaging exclusion, codec and
final target checks await integration. The test uses the provisional voice target.
