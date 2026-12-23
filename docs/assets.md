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
