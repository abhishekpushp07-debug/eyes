"""One in ten of the pockets marked done, by chance. A: saves, answers, the compiler's yes (chosen by title before the draw). B: all others."""
import csv, io, random, subprocess
A = """P52.06 P52.02 P52.13 P51.03 P53.10 P53.13 P53.07 P54.06 P54.10 P56.08 P57.05 P57.08 P58.04 P59.03 P60.16 P61.13 P61.08 P62.06 P63.10 P63.27 P64.01
P66.18 P67.14 P67.05 P68.10 P69.03 P70.09 P71.05 P71.10 P72.02 P72.09 P73.04 P73.05 P75.14""".split()
SEED = 20261230
done = []
for n in range(1, 16):
    text = subprocess.run(["git", "show", f"origin/book3/joined:docs/book3/ledger/s{n:02}.csv"], capture_output=True, text=True, cwd="/home/user/examiner").stdout
    done += [row["id"] for row in csv.DictReader(io.StringIO(text)) if row["status"] == "done"]
first, rest = sorted(set(A) & set(done)), sorted(set(done) - set(A))
draw = random.Random(SEED)
print(len(done), "done,", len(first), "in A,", len(rest), "in B, seed", SEED)
a, b = draw.sample(first, len(first)), draw.sample(rest, len(rest))
for lap in range(3):
    print("lap", lap + 1, "A:", *a[lap * 7:lap * 7 + 7], "| B:", *b[lap * 3:lap * 3 + 3])
