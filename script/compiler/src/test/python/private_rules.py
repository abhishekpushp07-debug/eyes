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


def generate(tree, directory):
    source = next(node for node in tree.body if assigned(node, "ledger"))
    ledger = ast.literal_eval(source.value)
    entries = [dict(episode=n, fragment=text, label=label) for n, text, label in ledger]
    write(directory, "clues", entries)


if __name__ == "__main__":
    try:
        generate(ast.parse(Path(sys.argv[1]).read_text(encoding="utf-8")), Path(sys.argv[2]))
    except (OSError, SyntaxError, TypeError, ValueError, StopIteration, IndexError, KeyError):
        raise SystemExit("Cannot read reference metadata for private story checks.") from None
