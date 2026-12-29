# ADR-0021 · Optional evidence objects

Proposed for review. The viewer needs a second interface for state, light and saved views.
Retain the first interface for existing clients. Keep all decisions possible from stills alone.

An object is eligible only if the script names one physical thing, the writer has described
each side and the owner has approved it. Without any one of these, keep the stills.
Never infer unseen surfaces. Open the capture from its pin using the lexicon's name.
Do not reveal information absent from the stills, even under a different light or in
a second state. No opening, cutting, interior, cutaway or exploded view is allowed.

Book 1 docs/budgets.md permits 20,000 triangles and 1 MB. Its docs/3d.md gives a
viewer ceiling of 30,000 triangles and a packed limit of 700,000 bytes. Apply the
stricter limit independently to each measure until device evidence supports a new decision.

| Measure | Object maximum |
| --- | ---: |
| Triangles | 20,000 |
| Packed bytes including textures | 700,000 |
| Materials | 3 |
| Texture edge in pixels | 1024 |

Count all states together, including secondary assets. Count a shared file once.
