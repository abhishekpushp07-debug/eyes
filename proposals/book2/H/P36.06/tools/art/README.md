# Offline depth postprocessing

Run from this directory with the existing intake environment (Pillow 13.0.0).

    python -B -m unittest discover -s tests
    python -B depth.py image.webp --near-white prediction.png --out inspection

Supply the upright intake image and an aligned full-resolution grayscale prediction.
White means near. Use a fresh directory under an existing parent. Open preview.html
locally and use the tilt slider or arrow keys. The preview embeds the input pixels.
Keep it local. Only depth.png is a candidate for P36.07 validation. Flat maps stay
flat so the compiler can discard them. No model or weights are bundled. Automatic
inference and ADR-0020 remain pending commercial-use review.
