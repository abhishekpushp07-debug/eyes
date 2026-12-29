# P47.20 · Candidate addition to the download table

| Arm64-v8a measurement | Current limit in bytes | Evidence required |
| --- | ---: | --- |
| Base, one first script included, media separate | 15,000,000 | P47.20 release estimate and P43.21 inventory |
| 3D increase over the same build without the stack | 6,500,000 | P25.09 and P47.20 paired estimates |
| First episode script in the base | 60,000 | P25.09 compressed entry |
| Change with the first episode media included | Report separately | P43.21 and P47.20 paired estimates |

Apply these limits to every tier. Preserve the original P25.09 base measurement without titles.
The first row adds the first script to the bytes checked against that same ceiling. Keep the
separate first-episode delivery and pack limits. No current-release number has been measured.

Use the same revision, release flags, signing setup, arm64 device specification and episode for
all comparisons. Include the build hash, date, exact source inventory and bundletool outputs.
List every module, each assigned library and the three largest verified removal savings.
Do not total library costs a second time or add independent removal savings together.

P47.01 and ADR-0019 remain open. A different base ceiling needs the actual release measurement,
an approved decision and updated gate evidence. P47.20 sets an upper bound of 18,000,000 bytes
on any new ceiling. The 3D ceiling is unchanged.
