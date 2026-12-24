import json, sys, re
key = json.load(open(sys.argv[1]))
for name, raw in zip(sys.argv[2::2], sys.argv[3::2]):
    rows = re.findall(r'(\d+)\. ([JM]) (\d+) ([DS])', raw)
    ok = [a == key[int(i) - 1][0] for i, a, c, d in rows]
    conf = [int(c) for i, a, c, d in rows]
    print(name, 'lines', len(rows), 'correct', sum(ok), 'mean conf', round(sum(conf) / len(conf), 1),
          'swappable', sum(d == 'S' for *_, d in rows), 'wrong at', [int(r[0]) for r, o in zip(rows, ok) if not o])
