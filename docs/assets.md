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
| Clip, small size | `assets/clip/e<N>/<name>.mp4` |
| Optional large size of a clip | `assets/clip/e<N>/<name>.large.mp4` |
| Place | `assets/place/<name>.glb` |
| Views of a place | `assets/place/<name>-<view>.webp` |
| Coordinates of a place, for the compiler | `assets/place/<name>.json` |
| Sound bench | `assets/audio/bench/e<N>/<name>.ogg` |
| Facts of a sound bench, for the compiler | `assets/audio/bench/e<N>/<name>.bench.json` |

The player finds every file by its name alone, whatever its kind or episode. Two different files with
one name are refused, so call a photograph and a clip of the same door `door` and `door-clip`.
A file under `assets/` or `book/` whose folder, name or ending fits none of these paths is an error with its path: the
player could never see it. So is a folder called `books` or `Asset`. Notes ending in `.md` and names that begin with `_` or `.` may lie anywhere.
The large size of a clip is never installed, and a clip that has only a large one is named as missing.

Story tables that belong to the whole title live beside the assets in `book/<name>.toml`.

| Asset | Limit |
| --- | --- |
| Photograph | WebP, longest side at most 2048 px, at most 450 KB |
| Depth map | 8-bit greyscale, half the photograph's width and height |
| Voice | Opus in Ogg, mono, at most 48 kbps |
| Cue | Ogg, at most 120 KB |
| Model | Binary glTF, at most 20,000 triangles and 1 MB including textures |
| Clip | MP4 with its index; the small size at most 8,000 KB, the large at most 12,000 KB |
| Place | Binary glTF, views and coordinates together at most 3,000,000 bytes; longest side of a view at most 4096 px |
| Sound bench | Opus in Ogg, at most 48 kbps for each channel |
| Episode pack without media | At most 60 KB compressed |
| One episode | At most 12,000 KB without its films, 8,000 KB of small films, 24,000 KB of large films |
| Season media | On average for each episode at most 8,000 KB without films, 8,000 KB of small films, 24,000 KB of large films |

KB is a thousand bytes. The sums are weighed apart, so a film never uses up the room of the pictures. A season of six episodes may hold 48,000 KB without its films, and one episode may take more than its share.
The large size of a film is never installed, so it does not count here, and a release refuses it until there is a way to deliver it.
Every asset must be original or licensed. Record its path, author, source,
licence and any required attribution in `assets/LICENSES.md` before shipping.

## The record beside a file

Beside each file lies `<name>.asset.toml`, one for all sizes of a thing. It never enters the title.

```toml
licence = "own work"
stand_in = false
speaker = "nell"
```

A file is the real one when `stand_in` says `false` or is not there. Every other word there makes it a stand-in, and a release
stops at it.

`speaker` belongs to a voice note: the id in `cast.toml` of whoever is heard. `studioc missing` names a note whose record
gives nobody, and one that somebody else sends in the script. A release stops at both. Whose voice a forwarded note
holds the script does not say, so there only a missing name is told.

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
