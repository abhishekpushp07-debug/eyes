"""Extract literal test metadata into the local compiler build without importing the reference."""
import ast
import json
from pathlib import Path
import sys


def encode(value):
    return json.dumps(value, ensure_ascii=False)


def write(directory, name, rows):
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    with (directory / (name + ".toml")).open("w", encoding="utf-8", newline="\n") as output:
        for row in rows:
            output.write("[[" + name + "]]\n")
            for key, value in row.items():
                output.write(f"{key} = {encode(value)}\n")


def assigned(node, name):
    return isinstance(node, ast.Assign) and getattr(node.targets[0], "id", None) == name



def calls(expr, method):
    return [ast.literal_eval(node.args[0]) for node in ast.walk(expr)
            if isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute) and node.func.attr == method]


def guards(tree):
    loop = next(node for node in tree.body if isinstance(node, ast.For) and isinstance(node.iter, ast.Tuple)
                and any(assigned(n, "own") for n in ast.walk(node)))
    episodes = ast.literal_eval(loop.iter)
    rules = {n.targets[0].id: n.value for n in ast.walk(loop) if isinstance(n, ast.Assign)}
    names = [ast.literal_eval(n.left) for n in ast.walk(rules["court"])
             if isinstance(n, ast.Compare) and isinstance(n.ops[0], ast.In)]
    banned = [ast.literal_eval(n.left) for n in ast.walk(loop)
              if isinstance(n, ast.Compare) and isinstance(n.ops[0], ast.NotIn)]
    prompt, tool_name = calls(rules["tools"], "search")
    if len(banned) != 3 or not names:
        raise ValueError()
    return dict(first=min(episodes), last=max(episodes),
                name=calls(rules["named"], "search")[0], own=calls(rules["own"], "match")[0],
                speakers=names, mention=calls(rules["court"], "search")[0],
                tool=prompt, toolName=tool_name, words=calls(rules["case"], "search")[0],
                phrases=banned[:2], ownPhrases=banned[2:])


def generate(tree, directory):
    source = next(node for node in tree.body if assigned(node, "ledger"))
    ledger = ast.literal_eval(source.value)
    entries = [dict(episode=n, fragment=text, label=label) for n, text, label in ledger]
    write(directory, "clues", entries)
    write(directory, "guards", [guards(tree)])


if __name__ == "__main__":
    try:
        generate(ast.parse(Path(sys.argv[1]).read_text(encoding="utf-8")), Path(sys.argv[2]))
    except (OSError, SyntaxError, TypeError, ValueError, StopIteration, IndexError, KeyError):
        raise SystemExit("Cannot read reference metadata for private story checks.") from None
