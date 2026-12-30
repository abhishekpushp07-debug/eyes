"""One small break at a time in a tool, its tests run after each. Prints the breaks nobody noticed.
mutate.py <tree> <module> <test> [test...]"""
import ast, copy, resource, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import shutil, tempfile, itertools, threading
tree, module, *tests = sys.argv[1:]
tree = Path(tree); place = tree / "tools/book3" / f"{module}.py"
if not place.exists(): place = tree / "tools/device" / f"{module}.py"
source = place.read_text(); root = ast.parse(source)
SWAP = {ast.Lt: ast.LtE, ast.LtE: ast.Lt, ast.Gt: ast.GtE, ast.GtE: ast.Gt, ast.Eq: ast.NotEq, ast.NotEq: ast.Eq, ast.In: ast.NotIn, ast.NotIn: ast.In, ast.Is: ast.IsNot, ast.IsNot: ast.Is}
BIN = {ast.Add: ast.Sub, ast.Sub: ast.Add, ast.Mult: ast.Div, ast.Div: ast.Mult}
def variants(node):
    if isinstance(node, ast.Compare):
        for i, op in enumerate(node.ops):
            new = copy.deepcopy(node); new.ops[i] = SWAP[type(op)](); yield new
    if isinstance(node, ast.BoolOp):
        new = copy.deepcopy(node); new.op = ast.Or() if isinstance(node.op, ast.And) else ast.And(); yield new
        for i in range(len(node.values)):
            rest = [v for j, v in enumerate(node.values) if j != i]
            yield rest[0] if len(rest) == 1 else ast.BoolOp(node.op, rest)
    if isinstance(node, ast.BinOp) and type(node.op) in BIN:
        new = copy.deepcopy(node); new.op = BIN[type(node.op)](); yield new
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.Not): yield node.operand
    if isinstance(node, ast.IfExp): yield node.body; yield node.orelse
    if isinstance(node, ast.comprehension) and node.ifs:
        for i in range(len(node.ifs)):
            new = copy.deepcopy(node); del new.ifs[i]; yield new
    if isinstance(node, ast.Constant) and type(node.value) is int: yield ast.Constant(node.value + 1)
    if isinstance(node, ast.Constant) and type(node.value) is bool: yield ast.Constant(not node.value)
    if isinstance(node, (ast.If, ast.While)):
        new = copy.deepcopy(node); new.test = ast.Constant(False); yield new
        new = copy.deepcopy(node); new.test = ast.Constant(True); yield new
    if isinstance(node, (ast.Continue,)): yield ast.Pass()
    if isinstance(node, ast.AugAssign) or (isinstance(node, ast.Expr) and isinstance(node.value, ast.Call)): yield ast.Pass()
    if isinstance(node, ast.Tuple) and isinstance(node.ctx, ast.Load) and len(node.elts) > 1:
        for i in range(len(node.elts)):
            new = copy.deepcopy(node); del new.elts[i]; yield new
jobs = []
def walk(parent):
    for field, value in ast.iter_fields(parent):
        for index, node in (enumerate(value) if isinstance(value, list) else [(None, value)]):
            if not isinstance(node, ast.AST): continue
            if isinstance(node, ast.If) and ast.unparse(node.test).startswith("__name__"): continue
            for new in variants(node):
                def put(what, f=field, i=index, p=parent):
                    if i is None: setattr(p, f, what)
                    else: getattr(p, f)[i] = what
                ast.copy_location(new, node); put(new); ast.fix_missing_locations(root)
                a, b = ast.unparse(node) if not isinstance(node, ast.comprehension) else "for..if", ""
                try: text = ast.unparse(root)
                except Exception: put(node); continue
                show = ast.unparse(new) if not isinstance(new, ast.comprehension) else "fewer ifs"
                put(node)
                jobs.append((getattr(node, "lineno", 0), a.splitlines()[0][:150], show.splitlines()[0][:150], text))
            walk(node)
walk(root)
def limit(): resource.setrlimit(resource.RLIMIT_AS, (2**31, 2**31))
pool = [Path(tempfile.mkdtemp(prefix="mut", dir=tree.parent)) for _ in range(4)]
free = list(pool); lock = threading.Lock()
for p in pool:
    for e in tree.iterdir(): 
        if e.name != "tools": (p / e.name).symlink_to(e)
    shutil.copytree(tree / "tools", p / "tools", symlinks=True)
base = ast.unparse(ast.parse(source))
def run(job):
    with lock: p = free.pop()
    try:
        target = p / place.relative_to(tree); target.write_text(job[3])
        shutil.rmtree(target.parent / "__pycache__", ignore_errors=True)
        try: code = subprocess.run([sys.executable, "-B", "-m", "unittest", "-f", *tests], cwd=target.parent, capture_output=True, timeout=60, preexec_fn=limit).returncode
        except subprocess.TimeoutExpired: code = 99
        target.write_text(source)
        return job, code
    finally:
        with lock: free.append(p)
assert run((0, "", "", base))[1] == 0, "red before any break"
with ThreadPoolExecutor(4) as ex: done = list(ex.map(run, jobs))
alive = [j for j, c in done if c == 0]
print(f"{module}: {len(jobs)} breaks, {len(alive)} unseen")
for line, a, b, _ in alive: print(f"  {line}: {a}   =>   {b}")
for p in pool: shutil.rmtree(p)
