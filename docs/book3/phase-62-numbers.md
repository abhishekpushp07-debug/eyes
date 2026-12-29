# Phase 62 in numbers

The longest recording a bench may have: ten minutes, three layers, forty marks. Measured on 29 December 2026 on the build
computer while other builds ran on it, never on a phone. `BenchBudgetTest` holds the lines marked with a star.

| What | Allowed | Measured |
| --- | --- | --- |
| Pictures held at once, on a way through the whole recording * | 6 MB | 3.0 MB: three small wholes of 240 kB, nine sharp rows of 256 kB. All of it sharp would be 11.5 MB |
| Work memory while one picture is read, for a moment, given back after it | not set | 8.4 MB for the small whole and for the last row, 5.0 MB for the middle row, 1.4 MB for the first |
| Left after leaving * | 0 | 0 pictures. One sound is open at a time and it is closed on leaving (`BenchDoorTest`) |
| First picture of the whole page, pictures in hand, 720 by 1280, drawn without a graphics chip * | 100 ms | 57 ms |
| Garbage of a draw while a finger pulls, strip and map * | 0 | under one byte, which is the counter itself, also before any compiler has improved the code. The running time above them costs 144 bytes a draw, which Compose makes for every sign |
| `clarity` for all forty marks * | 0.1 ms | 0.03 to 0.05 ms; 0.21 ms before, while every look at a layer made a set |
| All that is written under the strip, once for each frame, with what is still to be read * | not set | 0.003 ms, 99 of 100 frames under 0.01 ms, 0.06 ms after a frame of a whole second |
| Reading the small whole of one layer | not set | 17 to 33 ms, for three layers 60 to 80 ms |
| Reading a sharp row | not set | 2 to 3 ms for the first, 7 to 17 ms for the last |
| A layered file against its note, both ears, as loud as each other | not set | within 0.3 dB in the three recordings of the fixture, and not one sample apart |

The work memory is what the whole process took beyond its rest while `BitmapRegionDecoder` read a picture of 2000 by 1920 made by
`soundprint.py` (highest and present memory in `/proc/self/status`, freed blocks given back at once). It is the decoder of Android,
run on this computer. A lossless picture is unpacked from its top down to the row that is wanted, whatever part is asked for. Two
pixels share four bytes, because our pictures have sixteen shades. With more shades it would be 15 MB.

## Open, on a phone

- [DEV] 0 dropped frames while dragging on the weakest phone.
- [DEV] Open in under 300 ms. The three wholes are the largest part of it: 60 to 80 ms here, and a weak phone needs several times as
  long. The line, the running time and the keys stand before them, and the voice comes first.
- [DEV] The hole when the sound goes from the note to its layers, and back. See `Handover.kt`.
