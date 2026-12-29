# Reproducible 2D intake

From this directory run `python3 -B lock.py --verify` and
`python3 -B -m unittest discover -s tests`. The output identifies the exact lock bytes.
Use the same offline CPython 3.12 Linux x86-64 environment. To resolve a mismatch,
restore the reviewed Pillow 13.0.0 wheel with bundled WebP 1.6.0 and LittleCMS 2.19
from the offline wheel cache into the build environment and verify again.
Do not update the lock from the failing machine. For a deliberate upgrade, review
the wheel and fingerprints, rerun the synthetic intake twice and review output
changes with the pin update. The encoder group includes its binding, mux, demux
and SharpYUV. The library group covers remaining top-level Pillow code and bundled
native libraries. This measures files in an immutable wheel environment. External
system libraries and runtime loader overrides are outside this check.

Only for isolated 2D drafts. No depth model or weights approved or loaded.
The depth postprocessor accepts synthetic planes separately. A production lock needs
reviewed weights, version, licence and measured bytes under ADR-0020.
