# Studio environments

Each source is generated from linear gradients and rectangular light panels in
`tools/assets/make_rig.sh`. The script writes temporary Radiance panoramas and
uses Filament cmgen 1.82.0 to produce 64 px prefiltered cubemaps with irradiance
coefficients. Only the lighting maps ship. The panoramas are never displayed.

| Asset | Source | Author | Licence | Bytes |
| --- | --- | --- | --- | ---: |
| desk.ktx | Procedural amber sky and two side panels | Studio | Original studio work, redistribution in Studio permitted | 129,356 |
| office.ktx | Procedural cool sky and two overhead panels | Studio | Original studio work, redistribution in Studio permitted | 129,376 |
| night.ktx | Procedural indigo sky and a single small panel | Studio | Original studio work, redistribution in Studio permitted | 129,376 |

Combined size is 388,108 bytes. No third-party photograph or attribution applies.
Studio compiled the adjacent ground.filamat from its original material source.
