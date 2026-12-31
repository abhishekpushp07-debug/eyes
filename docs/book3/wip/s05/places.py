# Which ready breaks still find their place in the code of today. Builds nothing, takes a second:  python3 docs/book3/wip/s05/places.py
# A break is [test that has to turn red, file, old text, new text]. "No place" means the code moved on: write that break anew.
import glob, json, os


def breaks(node):
    if isinstance(node, dict):
        if {'file', 'old'} <= node.keys(): yield node
        else: yield from (one for part in node.values() for one in breaks(part))
    elif isinstance(node, list):
        if len(node) == 4 and all(isinstance(part, str) for part in node) and '/' in node[1]: yield dict(zip(('name', 'file', 'old', 'new'), node))
        else: yield from (one for part in node for one in breaks(part))


for path in sorted(glob.glob(os.path.dirname(os.path.abspath(__file__)) + '/breaks-*.json')):
    all_ = list(breaks(json.load(open(path))))
    lost = [one for one in all_ if not os.path.exists(one['file']) or open(one['file']).read().count(one['old']) != 1]
    print(f'{os.path.basename(path)}: {len(all_)} breaks, {len(lost)} without a place')
    for one in lost: print(f"    {one['name']} · {one['file']}")
