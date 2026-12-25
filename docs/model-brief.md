# Optional objects for the first season

Episode 1 is complete without any model. Every object below is an optional upgrade. A player must be able to inspect and answer from the photographs alone.

The six compiled practice episodes grant 35 distinct pins. Nine are candidates for a physical object. The table uses each pin's first grant. It includes tangible paper items and excludes a photograph or a digital record that describes something elsewhere. The list contains only pin IDs and display titles.

## Delivery for each object

Give the artist the [export guide](3d.md). Deliver one packed GLB, two or more named WebP angles such as front and back, and a short list of hotspot node names. For each part include the region ID, radius in millimetres, neutral spoken label and its matching region on a still. Keep the same region IDs in both views. Check that both angles remain readable on a phone.

| Asset | Maximum per object |
| --- | ---: |
| Packed GLB including textures | 700,000 bytes |
| Triangles | 20,000 |
| Materials | 3 |
| Texture edge | 1,024 pixels |
| Linear texture edge for uncompressed fallback | 256 pixels |
| Each WebP still | 2,048 pixels per edge and 460,800 bytes |
| GPU textures per viewer | 48 MB |

Use metres, positive Y up and the front towards positive Z. Centre the model at the origin. Use KTX2 with mipmaps. The shared title limit of 20,000 triangles is tighter than the 30,000 viewer ceiling.

## Episode download planning

One model and two stills add **up to 1,621,600 bytes** of assets per pin before packing and metadata. Each additional still can add up to 460,800 bytes. The following are maximum incremental asset sizes for new files. A still already in the pack can be reused. Final download figures require the delivered art.

| Episode | Optional objects | Maximum added bytes with two views each |
| ---: | ---: | ---: |
| 1 | 0 | 0 |
| 2 | 1 | 1,621,600 |
| 3 | 0 | 0 |
| 4 | 3 | 4,864,800 |
| 5 | 2 | 3,243,200 |
| 6 | 3 | 4,864,800 |
| **Season** | **9** | **14,594,400** |

## Episode 2

| Pin ID | Title |
| --- | --- |
| `P11` | Your note, State v. Sethi |

## Episode 4

| Pin ID | Title |
| --- | --- |
| `P24` | Gate register, 23 Feb |
| `P26` | The page they opened |
| `P28` | The board at Sewri |

## Episode 5

| Pin ID | Title |
| --- | --- |
| `P29` | Run sheet, SoberUp Live |
| `P31` | The card on the bottle |

## Episode 6

| Pin ID | Title |
| --- | --- |
| `P33` | Rhea's letter |
| `P34` | Three papers, State v. Pawar |
| `P35` | Fee receipt, State v. Pawar |
