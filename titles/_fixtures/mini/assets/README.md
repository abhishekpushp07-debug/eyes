# Mini media fixtures

Two lossless 64 × 48 WebP images contain four differently colored 8 × 8 squares.
The lower-right square moves eight pixels left in the second image. They exercise
decode sizing, caching and region selection without any story content.

From the repository root, generate the three files and their optional peaks
sidecar with Python 3 and ffmpeg (libopus and libwebp enabled).

```sh
python3 tools/assets/mini.py
```

The generator uses lossless RGBA source blocks and a one-second 440 Hz
sine wave at 48 kHz. It refuses to overwrite prior fixtures. To compare a
fresh build against existing files use `--output` with a separate directory.
If reviewed fixtures are added to version control, store the WebP and Ogg files directly in Git.

For a device check, load this clip from the mini pack on a phone, start and
pause playback, seek halfway, then replay at 1×, 1.5× and 2×. Listen for the
same pitch at each speed. Check focus loss, headphone removal and background
pause separately. Record the device model, Android version and actual results.
