#!/usr/bin/env python3
"""Kotlin review inventory. Mark source heuristics as candidates for human review."""
import argparse
import collections
import json
import re
import subprocess
from pathlib import Path
from xml.etree import ElementTree

IDENT = r"[A-Za-z_][A-Za-z_0-9]*"
PUBLIC = re.compile(r"\bpublic\s+(?:(?:data|sealed|value|open|enum|suspend|inline|override|const)\s+)*"
                    r"(?:class|object|interface|fun|val|var|typealias)\s+(" + IDENT + r")")
FUN = re.compile(r"\bfun\s+(?:<[^{};]+?>\s*)?(?:[\w.<>?]+\.)?(" + IDENT + r")\s*\(")
CONCRETE = re.compile(r"\b(?:class|object)\s+(" + IDENT + r")\b")
PAIRS = {"(": ")", "[": "]", "<": ">"}
HEADER_TOKEN = re.compile(r"->|[()<>\[\]{},;:=]|" + IDENT + r"(?:\." + IDENT + r")*")
INTERFACE = re.compile(r"\binterface\s+(" + IDENT + r")")
TOKEN = re.compile(r'"""|/\*|//|["\']')


def cleaned(source):
    """Erase strings and nested comments, preserving character and line offsets."""
    data = list(source)
    at = 0
    while match := TOKEN.search(source, at):
        start, at = match.span()
        delimiter = match[0]
        if delimiter == "//":
            end = source.find("\n", at)
            at = len(source) if end < 0 else end
        elif delimiter == "/*":
            depth = 1
            while depth and at < len(source):
                if source.startswith("/*", at):
                    depth += 1
                    at += 2
                elif source.startswith("*/", at):
                    depth -= 1
                    at += 2
                else:
                    at += 1
        else:
            while at < len(source):
                if source.startswith(delimiter, at):
                    at += len(delimiter)
                    break
                at += 2 if delimiter != '"""' and source[at] == "\\" else 1
        for i in range(start, min(at, len(source))):
            if data[i] != "\n":
                data[i] = " "
    return "".join(data)


def functions(text):
    braces, stack = {}, []
    for token in re.finditer(r"[{}]", text):
        if token[0] == "{":
            stack.append(token.start())
        elif stack:
            braces[stack.pop()] = token.start()
    for match in FUN.finditer(text):
        depth = 1
        at = match.end()
        while at < len(text) and depth:
            depth += (text[at] == "(") - (text[at] == ")")
            at += 1
        body = re.match(r"\s*(?::\s*[^{}=;]+)?\s*\{", text[at:])
        if not body:
            continue
        opening = at + body.end() - 1
        if opening in braces:
            start = text.count("\n", 0, match.start()) + 1
            length = text.count("\n", match.start(), braces[opening]) + 1
            yield match[1], start, length


def supertypes(text):
    """Only the outer inheritance list declares supertypes, never constructor or type parameters."""
    for match in CONCRETE.finditer(text):
        depth = 0
        opener = None
        parents = False
        need_name = False
        for part in HEADER_TOKEN.finditer(text, match.end()):
            token = part[0]
            if depth:
                depth += (token == opener) - (token == PAIRS[opener])
            elif token in PAIRS:
                opener, depth = token, 1
            elif token in PAIRS.values():
                break
            elif token in ("{", "}", ";", "=", "where", "class", "object", "interface", "fun", "val", "var"):
                break
            elif not parents and token == ":":
                parents = need_name = True
            elif parents and token == ",":
                need_name = True
            elif need_name and token[0].isidentifier():
                yield match[1], token.rsplit(".", 1)[-1]
                need_name = False


def approved_file(root, name):
    """Reject paths outside the root and links before reading source or coverage bytes."""
    relative = Path(name)
    if relative.is_absolute() or ".." in relative.parts or any(p.casefold() == "builders" for p in relative.parts):
        return None
    path = root / relative
    try:
        if path.resolve(strict=True) == path and path.is_file():
            return path
    except (OSError, RuntimeError, ValueError):
        return None
    return None


def sources(root, tracked):
    root = root.resolve()
    for relative in tracked:
        if relative.endswith(".kt"):
            path = approved_file(root, relative)
            if path is not None:
                yield relative, path


def inventory(root, tracked, seams):
    totals = collections.Counter()
    long_files, long_functions, public = [], [], []
    references = collections.defaultdict(set)
    implementations = collections.defaultdict(set)
    interfaces = set()
    for relative, path in sources(root, tracked):
        module = relative.split("/src/")[0]
        raw = path.read_text(encoding="utf-8")
        lines = len(raw.splitlines())
        totals[module] += lines
        if lines > 300:
            long_files.append([relative, lines])
        code = cleaned(raw)
        for name, start, length in functions(code):
            if length > 60:
                long_functions.append([relative, name, start, length])
        if "/src/main/" not in relative:
            continue
        for token in set(re.findall(IDENT, code)):
            references[token].add(module)
        public.extend((module, relative, name) for name in PUBLIC.findall(code))
        interfaces.update(INTERFACE.findall(code))
        for name, parent in supertypes(code):
            implementations[parent].add(name)
    return {
        "lines_by_module": dict(sorted(totals.items())),
        "files_over_300": long_files,
        "block_functions_over_60": long_functions,
        "single_implementation_candidates": {
            k: sorted(implementations[k]) for k in sorted(interfaces - seams) if len(implementations[k]) == 1
        },
        "unused_public_candidates": [
            [relative, name] for module, relative, name in public if not references[name] - {module}
        ],
    }


def when_arrows(code):
    """Approximate branch sites, excluding lambdas nested under a branch."""
    stack = []
    opens = set()
    for match in re.finditer(r"\bwhen\b", code):
        offset = match.end()
        while offset < len(code) and code[offset].isspace():
            offset += 1
        if code.startswith("(", offset):
            depth = 1
            offset += 1
            while offset < len(code) and depth:
                depth += (code[offset] == "(") - (code[offset] == ")")
                offset += 1
        while offset < len(code) and code[offset].isspace():
            offset += 1
        if code.startswith("{", offset):
            opens.add(offset)
    for match in re.finditer(r"[{}]|->", code):
        if match[0] == "{":
            stack.append(match.start() in opens)
        elif match[0] == "}":
            if stack:
                stack.pop()
        elif stack and stack[-1]:
            yield code.count("\n", 0, match.start()) + 1


def missed_when_lines(xml):
    if xml is None:
        return None
    result = []
    for package in ElementTree.parse(xml).iter("package"):
        for source in package.findall("sourcefile"):
            for line in source.findall("line"):
                if int(line.get("mi", "0")) > 0 and int(line.get("ci", "0")) == 0:
                    result.append((package.get("name"), source.get("name"), int(line.get("nr"))))
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    parser.add_argument("--seam", action="append", default=[])
    parser.add_argument("--coverage", type=Path)
    args = parser.parse_args()
    files = subprocess.check_output(["git", "ls-files", "-z", "--", "*.kt"], cwd=args.root).decode().split("\0")
    report = inventory(args.root, files, set(args.seam))
    coverage_file = None
    if args.coverage is not None:
        root = args.root.resolve()
        name = args.coverage
        if name.is_absolute() and name.is_relative_to(root):
            name = name.relative_to(root)
        coverage_file = approved_file(root, name)
        if coverage_file is None:
            parser.error("Expected a regular coverage file under the selected root")
    coverage = missed_when_lines(coverage_file)
    candidates = None
    if coverage is not None:
        missed = set(coverage)
        candidates = []
        for name, path in sources(args.root, files):
            if "/src/main/" not in name:
                continue
            code = cleaned(path.read_text(encoding="utf-8"))
            package = re.search(r"(?m)^package\s+([\w.]+)", code)
            if package:
                prefix = package[1].replace(".", "/")
                for number in sorted(set(when_arrows(code))):
                    if (prefix, Path(name).name, number) in missed:
                        candidates.append([name, number])
    report["unexecuted_when_candidates"] = candidates
    print(json.dumps(report, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
