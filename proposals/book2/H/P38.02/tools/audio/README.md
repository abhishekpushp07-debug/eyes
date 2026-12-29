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
