# Offline audio intake

Run from this directory using Python 3.11+ and the draft FFmpeg build fingerprint in targets.toml
with libopus, libvorbis and loudnorm.

```sh
python3 -B -m unittest discover -s tests -v
python3 intake.py STAGING take.wav --as sample --kind voice --source recorded --by performer --licence terms
```

Use a private staging directory with one writer. The title argument points there.
The command creates a fresh sample directory with sample.ogg and sidecar.json together.
Never pack that directory. Only accepted media may be copied by a subsequent build.
The sidecar contains private attribution and measurements for the compiler.
Consent for recorded voices and model disclosure for synthesized voices are separate release
requirements. The command grants no permission and produces no release decision.

Supply local mono or stereo 16/24/32-bit integer PCM WAV, 8–192 kHz, up to five minutes and
256 MB. Trim below −60 dBFS, apply up to 5 ms linear edge fades, then add 20 ms silence at each end.
Measure the decoded mono 48 kHz result in LUFS and dBTP with FFmpeg loudnorm.
Short cues use a zero-padded 400 ms measurement window. Duration uses unpadded decoded frames.
Voice, bed and tension use 40 kbps CBR Opus. Cues use Vorbis and target −6 dBTP ±0.25.
Takes without peak headroom or outside the bus limits fail for remixing.
Reproducibility covers one host. The executable fingerprint is provisional and does not pin
shared libraries. Shared P36.23 lock, production targets, intake integration and listening remain open.

For a voice note, append `--fit 0.38` for a 38-second tag. Use minutes, a dot and two
second digits. The tag must be positive. A trimmed take within one second including
both margins keeps its original tempo. Otherwise FFmpeg atempo adjusts the voiced
region toward the tag by up to 3% in either direction before fades and margins.
An unreachable tag or a decoded result more than one second away fails without a
bundle. Retake or revise the tag. The sidecar always records actual decoded time.
The compiler must still check every reference to that take.

Choose a lowercase slug starting with a letter, up to 128 letters, digits, underscores
or hyphens. Avoid the metadata keys in RESERVED. The escaped sidecar must fit 64 KiB.
The complete voice Ogg must average at most 6,000 bytes per decoded second.
Packet boundaries can make a slightly longer take exceed the limit even when
a shorter one fits. Check the final file size for each take before staging it.

For a trusted local build, add `--receipt` to print one JSON line after staging.
Capture stdout only on success. The line identifies the asset slug, kind, encoded
bytes (count), sha256, frames and rate (Hz). The last two values come from the
final unpadded mono measurement. A mark in integer milliseconds must satisfy
`0 <= ms * rate < frames * 1000`. At 48 kHz, 1235 ms fails with 59280 frames
and passes with 59281. Never infer frames from the preview or rounded seconds.
Check the receipt against the staged bytes, declared use and approved provenance.
The receipt itself cannot authorize playback. The default command remains silent
and the strict sidecar schema is unchanged.

From tests, run `python3 -B -m unittest test_audio_intake.Receipt` to reproduce
the retry, adjacent-frame and staging checks with the codec calls stubbed.
