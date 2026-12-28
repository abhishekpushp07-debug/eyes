# Tareekh · Chapter 1 · Shaadi Mein Qatl

**Aftercut** · Mumbai · Hindi narration with Roman Hindi captions and dialogue

## Game kaise khelein

1. [Download page](./Tareekh-01-Download.html) ko GitHub ke **Download raw file** button se save karo. Jo file download hui, use Chrome ya Edge mein kholo.
2. **Game HTML** chuno. Internet chalu rakho. Checksum match hone par **Save** dabaao. Agar ZIP chahiye toh **Game ZIP** chuno aur download ke baad extract karo.
3. **Tareekh-01-Aftercut.html** kholo aur **Kahani suno** dabaao. Ab game offline chalega. Pehle se saved game ke liye wahi browser aur file location rakho.

Agar download page online parts nahi la paata, neeche diye gaye folder se saare numbered parts download karo. Download page mein **Agar parts pehle se download kiye hain** chuno, phir ek hi folder ke saare parts saath mein select karo. Files tumhaare device par hi judengi.

[Hindi film · phone](./Tareekh-01-Hindi-Mobile.mp4) · [Hindi film · widescreen](./Tareekh-01-Hindi.mp4) · [Controls and save instructions](./source/README.txt)

## Original downloads

Both films are complete MP4 files. The three larger files are split into numbered parts, with checksums for exact restoration. Choose **one** download for your purpose.

| Download | Contents | Original bytes | Parts |
| --- | --- | ---: | ---: |
| [Tareekh-01-Aftercut.html](./parts/HTML/) | Offline game with both films and evidence | 45,544,830 | 5 |
| [Tareekh-01-Aftercut-Play.zip](./parts/Play/) | Same game plus instructions | 34,163,580 | 4 |
| [Tareekh-01-Aftercut-Build.zip](./parts/Build/) | Game, instructions, source, assets, tests and rendering files | 73,554,706 | 8 |

## Local checkout and production files

The [source tree](./source/) contains spoilers. The original earlier edition remains in [Chapter-01](../). Its saves are separate.

From this Aftercut directory in a branch checkout, run `python3 restore.py` to join and verify all three downloads. For just the game, run `python3 restore.py HTML`. It uses the Python standard library and keeps existing files with different contents untouched. The two films sit beside the restored files.

You can also run `python3 source/build.py` to create the complete HTML inside the source directory from the supplied media. To run the browser tests, use that local build and follow [the test instructions](./source/README.txt). The local window effect is regenerated separately with `bash render/window.sh` from the source folder.

[Original file checksums](./ORIGINALS.sha256) · [Repository file checksums](./SHA256SUMS)
