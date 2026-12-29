# PART 6: Budgets

Floor device: 4 GB RAM, 60 Hz, Helio G85 or Snapdragon 680 class. Reference device: 8 GB RAM, 120 Hz, Snapdragon 7 series class. Numbers are targets set by this plan; each is measured in the named phase and changed only by ADR.

| Budget | Floor device | Reference device | Checked in |
| Cold start to first hub frame | 700 ms | 400 ms | P13.25, P25 |
| Open a title to its lock screen | 900 ms | 500 ms | P13.10, P25 |
| Chat scroll, frame time P95 | 16.6 ms | 8.3 ms | P17, P25 |
| Janky frames in scripted scroll | 1 percent | 0.5 percent | P25 |
| Touch to visible response | 1 frame | 1 frame | P12.09 |
| Memory (PSS) in a chat | 180 MB | 220 MB | P25 |
| Memory (PSS) with 3D viewer open | 260 MB | 320 MB | P24, P25 |
| Engine: apply one input (JVM) | 2 ms P95 | same | P07 |
| Pack decode and verify (JVM / floor) | 15 ms / 30 ms | same | P06.22 |
| Save load, mid-episode (JVM / floor) | 40 ms / 80 ms | same | P10.08 |
| Search a whole season | 10 ms | same | P21 |
| Base download, arm64, no title media | 15 MB (3D stack at most 6.5 MB) | same | P13.22, P24, P25 |
| Episode pack, script only | 60 KB compressed | same | P06.22 |
| Episode media, average | 8 MB | same | P06.10 |
| Robot campaign, 24,000 runs | 0 faults, 0 dead ends, under 90 s on CI | same | P11.25 |

Asset limits: photograph WebP, longest side 2048 px, 450 KB; depth map half resolution, 8-bit; voice Opus mono, 48 kbps; cue 120 KB; model glTF binary, 20,000 triangles, 1 MB.

## Moving pictures and rooms

`studioc media` refuses what is over. Decimal kilobytes; the numbers live in `MediaLimit`, the one table for every check, and a test compares them with this table.

| One thing | At most |
| One object to turn, its model alone | 700 KB |
| One place with its rounds and stills | 3,000 KB |
| One opening film | 12,000 KB |
| Films of one episode in the small size | 8,389 KB |
| Films of one episode in the large size, never installed | 25,166 KB |
| Everything one episode installs | 16,778 KB |
| Everything installed, for each episode on average | 8,389 KB |
