import sys
from PIL import Image
# sheet.py out.png cols width files...   puts many pictures on one sheet
out, cols, w = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]); fs = sys.argv[4:]
ims = [Image.open(f).convert('RGB') for f in fs]; ims = [i.resize((w, i.height*w//i.width), Image.LANCZOS) for i in ims]
rows = [ims[i:i+cols] for i in range(0, len(ims), cols)]; g = 8
W = cols*(w+g)+g; H = sum(max(i.height for i in r)+g for r in rows)+g
s = Image.new('RGB', (W, H), (128, 0, 128)); y = g
for r in rows:
    x = g
    for i in r: s.paste(i, (x, y)); x += w+g
    y += max(i.height for i in r)+g
s.save(out); print(out, s.size)
