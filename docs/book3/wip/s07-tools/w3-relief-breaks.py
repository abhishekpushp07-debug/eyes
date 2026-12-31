R='tools/assets/paper/relief.py'; K='script/model/src/main/kotlin/studio/script/model/story/PaperLight.kt'; A='render/fx/src/main/kotlin/studio/render/fx/relief/relief.agsl'
M=[
('finger: the place lies 60 px under the dent',R,'points.min(axis=0) - 14, points.max(axis=0) + 14','points.min(axis=0) + [-14, 46], points.max(axis=0) + [14, 74]'),
('reader: the name instead of the words',R,"text = {json.dumps(dent['text'])}","text = {json.dumps(dent['id'])}"),
('a still too dark to read',R,'hand.webp(clean * light(heights, size, lamp), STILL_BYTES)','hand.webp(clean * light(heights, size, lamp) * 0.6, STILL_BYTES)'),
('a still from a stop that is not its own: the picture jumps',R,'hand.webp(clean * light(heights, size, lamp), STILL_BYTES)','hand.webp(clean * light(heights, size, (0.8 * lamp[0], 0.8 * lamp[1])), STILL_BYTES)'),
('the stills of left and right swapped',R,'"left": (-1.0, 0.0), "top": (0.0, -1.0), "right": (1.0, 0.0)','"left": (1.0, 0.0), "top": (0.0, -1.0), "right": (-1.0, 0.0)'),
('the edge of low is not measured: the finger finds what no eye sees',R,'(("still", still, lamp, SHOWS), ("edge of low", edge, low, FLAT))','(("still", still, lamp, SHOWS),)'),
('a dent that can hardly be seen passes',R,'SHOWS, FLAT = 1.6, 1.2','SHOWS, FLAT = 1.25, 1.2'),
('heights with loss: blotches under the lamp',R,'lossless=True, quality=100','quality=30'),
('left and right field swapped in the height picture',R,'np.zeros_like(bare)) for side in LAMPS]','np.zeros_like(bare)) for side in reversed(LAMPS)]'),
('the height picture may be any size',R,'if out.tell() > most:','if False:'),
('low begins sooner than the eye: a finger finds it in the dark',K,'START = 0.40f','START = 0.10f'),
('every still is the sheet itself without its light',R,'hand.webp(clean * light(heights, size, lamp), STILL_BYTES)','hand.webp(clean, STILL_BYTES)'),
('the written line is not pressed in',R,'- 0.45 * groove(own, rng)','- 0.0 * groove(own, rng)'),
]
