# Films

Python 3.11 with Pillow and numpy, and ffmpeg with libx264. Nothing here is part of the app.

    python3 tools/video/make_film.py tools/video/films.toml build/films            # all test films, or name some
    python3 tools/video/intake.py build/films/yard-door.mp4 yard-door --out build/ready --episode 1 \
        --source composed --by "who made it" --licence "own work"
    python3 -m unittest discover -s tools/video/tests                              # about a minute

**make_film** draws a film from a few numbers: one of six places (`scenes.py`), who walks
where (`figures.py`), and in which frame. Beside a
way in stands the first frame with him in the picture, beside a way out the first without him. A window goes dark in the
frame `dark` names. `like` and `missing` make a second take. `number = false` leaves out the squares along the lower edge;
`read_number(picture)` reads them back, down to a width of 160. The same numbers give the same pictures.

**intake** puts seven files into the folder of a title or none, and prints the row `[[film]]` of the binding
([films](../../docs/bindings/films.md)):

- `assets/clip/e<N>/`: `<id>.mp4`, the small film every phone has; `<id>.large.mp4`, which is never inside the installation
- `assets/img/e<N>/`: `<id>-poster.webp` (frame 0) and `<id>-strip.webp`. Each is a picture with an id of its own, and an id
  has dashes and no dots
- a record beside each, `<id>.asset.toml` for both films: source, maker, licence, date, tool, sums. It never enters a pack.
  What the film cost is written once, beside the film; `part_of` in the records of the pictures says so.

A filmed one needs `--person` or `--no-person`. With a real person in it, whatever its source, it also needs `--consent`, the
place where their yes is kept, or it is refused as `CLIP_CONSENT_MISSING`. Book 2 has three words for our five sources:

| `--source` | Book 2 |
| --- | --- |
| `filmed` | FILMED |
| `stock` | LIBRARY |
| `generated` | GENERATED |
| `illustrated`, `composed` | no word yet: made by hand or by a tool of ours, nobody was filmed |

Still `i` of the strip shows frame `i * frames / count`, rounded down; stills run from left to right, then down. It refuses a
film whose rate changes, that runs longer than 90 seconds (`--kind opening`: 120), that is wider than 16 by 9 or has fewer
than 540 pixels on its short side. Above 30 frames a second it is thinned. It does not level the sound and does not look for
flashes.

The compiler reads every film again and trusts nobody: `FilmHeader.kt` in `:script:compiler`. Its test films come from
`tests/film_fixtures.py`.

## What was measured

H.264 Main, no B-frames, so that frame 0 stands at time 0 and every frame is decoded in the order it is shown. crf 27 (small)
and 26 (large), a ceiling of 70 and 200 kB a second. ffmpeg 6.1.1, 15 frames a second. SSIM is against the source.

| Film | Seconds | Small kB/s | SSIM | Large kB/s | SSIM | Strip kB | Poster kB |
| --- | --- | --- | --- | --- | --- | --- | --- |
| corridor-corner | 5 | 11.8 | .994 | 22.6 | .996 | 15.3 | 5.2 |
| gate-van | 6 | 15.1 | .993 | 27.2 | .996 | 16.6 | 5.6 |
| stairs-up | 6 | 12.2 | .995 | 23.4 | .997 | 19.1 | 4.7 |
| store-one | 4 | 16.2 | .992 | 29.6 | .995 | 23.2 | 6.4 |
| street-count | 10 | 13.1 | .994 | 23.7 | .996 | 20.3 | 5.0 |
| street-van | 6 | 11.2 | .994 | 19.9 | .996 | 19.0 | 4.5 |
| yard-door | 7 | 14.3 | .993 | 24.9 | .995 | 19.9 | 5.8 |
| yard-edge | 5 | 14.5 | .993 | 25.2 | .995 | 20.2 | 5.7 |
| testsrc2 with noise 22 | 6 | 74.9 | .602 | 212.8 | .388 | 26.2 | 65.8 |

- Key frames are two thirds of a drawn film, because a still camera costs little between them.
- Three steps of crf up save about 22 percent of a drawn film, three down cost 33 to 49.
- Without the ceiling the noisy film needs 186 and 1,459 kB a second at crf 28. Under it the noise goes and the picture stays
  (SSIM .915 and .781 against the same film without noise). So bring films without grain; the app can draw grain itself.
