# Title assets

Use paths relative to the title directory. Use lower-case slugs for names.
Replace N with the one-based episode number. A depth map shares the photograph's stem.

| Asset | Path |
| --- | --- |
| Photograph | `assets/img/e<N>/<name>.webp` |
| Optional depth map | `assets/img/e<N>/<name>.depth.webp` |
| Voice | `assets/audio/voice/e<N>/<name>.ogg` |
| Cue | `assets/audio/cue/<name>.ogg` |
| Model | `assets/model/<name>.glb` |
| Document | `assets/doc/<name>.toml` |

| Asset | Limit |
| --- | --- |
| Photograph | WebP, longest side at most 2048 px, at most 450 KB |
| Depth map | 8-bit greyscale, half the photograph's width and height |
| Voice | Opus in Ogg, mono, at most 48 kbps |
| Cue | Ogg, at most 120 KB |
| Model | Binary glTF, at most 20,000 triangles and 1 MB including textures |
| Episode pack without media | At most 60 KB compressed |
| Season media | Average at most 8 MB per episode across the season |

For a season with six episodes, the average allows 48 MB of media in total.
Every asset must be original or licensed. Record its path, author, source,
licence and any required attribution in `assets/LICENSES.md` before shipping.

## Voice waveforms

With Python 3 and ffmpeg installed, run the following from the repository root.

```sh
python3 tools/assets/peaks.py titles/_fixtures/mini/assets/audio/voice/e1/tone.ogg
```

The command writes `tone.peaks.json` beside the clip. It stores `durationMs`
from the decoded sample count rounded to the nearest millisecond and `peaks`,
64 integer amplitudes from 0 to 255 in chronological order. The measurement
uses mono PCM at 48 kHz and includes silence. Rerun the command after replacing
audio. A failed decode leaves any previous sidecar unchanged.

The sidecar is optional. A player without valid peaks can draw a stable
waveform from the asset identifier and stated duration without decoding audio.

The title compiler pairs sidecars with Ogg files by stem and episode folder.
It embeds only the validated duration and 64 levels in the voice reference.
The JSON file stays outside the packaged media and its byte budget. A missing
sidecar uses the deterministic waveform. An orphan, a file over 2 KiB, a
malformed envelope or a duration that disagrees with the Ogg sample count
produces a warning. The compiler accepts the header duration rounded down to
the millisecond or the next millisecond to account for sample rounding.

## Interface sounds

The default effects are in `media/src/main/assets/cues`. Regenerate and decode them with `python3 tools/assets/tones.py --check`. Each effect is mono Vorbis, at most 400 ms and 12,000 bytes. Title replacements in `sounds.toml` use asset-relative files and a gain between 0 and 1. Replacements may use 60,000 bytes. Opus beds and tension audio have 700,000 and 500,000 byte limits respectively.
