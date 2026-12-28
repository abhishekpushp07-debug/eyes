#!/usr/bin/env python3
"""Summarize StudioClocks measurements. The gate owns the budget verdict."""
import os
import re
import stat
import sys
from contextlib import ExitStack
from decimal import Decimal
from hashlib import sha256
from itertools import pairwise
from xml.etree import ElementTree

MAX_BYTES = 1024 * 1024
NUMBER = r"(?:0|[1-9][0-9]{0,11})(?:\.[0-9]{1,18})?(?:E-?[0-9]{1,2})?"
PACK_HEADER = "| Episode | Ops | Interactions | JSON bytes | Pack bytes | Cold ms | Warmups | Median ms |"
PACK_REPORT = "build/reports/titles/tareekh/pack-budget.md"


def require(condition):
    if not condition:
        raise ValueError


def read_report(path):
    # Anchor each component to its open parent, including the module's build directory.
    *folders, name = path.split("/")
    with ExitStack() as stack:
        parent = None
        for folder in folders:
            parent = os.open(folder, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW, dir_fd=parent)
            stack.callback(os.close, parent)
        fd = os.open(name, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK, dir_fd=parent)
        stack.callback(os.close, fd)
        info = os.fstat(fd)
        require(stat.S_ISREG(info.st_mode) and 0 < info.st_size <= MAX_BYTES)
        data = os.read(fd, MAX_BYTES + 1)
        require(len(data) == info.st_size)
        return data.decode("utf-8")


def selected_suite(path, suite):
    """A wildcard selection must have one unambiguous Gradle report."""
    folder, filename = os.path.split(path)
    require(filename == f"TEST-{suite}.xml")
    xml = read_report(os.fspath(path))
    short = suite.rsplit(".", 1)[-1]
    matches = [name for name in os.listdir(folder or ".")
               if name.startswith("TEST-") and (name == f"TEST-{short}.xml" or name.endswith(f".{short}.xml"))]
    require(matches == [filename])
    require("\0" not in xml and "<!DOCTYPE" not in xml and "<!ENTITY" not in xml)
    root = ElementTree.fromstring(xml)
    require(root.tag == "testsuite" and root.get("name") == suite)
    require(root.find(".//testsuite") is None)
    require(root.get("disabled", "0") in ("0", "false"))
    require(root.get("status", "run") == "run" and root.get("result", "completed") == "completed")
    for case in root.iter("testcase"):
        require(case.get("status", "run") == "run" and case.get("result", "completed") == "completed")
        require(case.get("skipped", "0") == "0" and case.get("disabled", "false") == "false")
    return root


def green_report(path, suite, expected, *, robolectric=False):
    """Verify each selected method once, with no skipped or failing results."""
    require(expected)
    root = selected_suite(path, suite)
    require(root.get("skipped") == root.get("errors") == root.get("failures") == "0")
    require(not any(root.findall(".//" + tag) for tag in ("skipped", "error", "failure")))
    cases = root.findall("testcase")
    require(cases == list(root.iter("testcase")) and root.get("tests") == str(len(cases)))
    require(len(cases) == len(expected))
    suffix = r"(?:\(\)|\[37\])\Z" if robolectric else r"\(\)\Z"
    require(all(not len(case) and case.get("classname") == suite for case in cases))
    require({re.sub(suffix, "", case.get("name", "")) for case in cases} == expected)
    return root


# Fingerprints of failures in job 161380912994, never passing references.
# SHA-256 of the concatenated reference and actual SHA-256 bytes, in pair order.
FAILED_PAIRS = {
    "false": (
        "e7fb7e53c41b41231300c1218d2e93e2c627fdf19bbf23993797353644de252b",
        "5b963ba2f9d5cba2e4230405f361676fa849171d0503c1a2b8303bdc10e5405d",
        "a00e046e26d8017300851e7f4fe75c41b64425eb1690358df42dfdb7f2fd619e",
    ),
    "true": (
        "dfa560298d1ca1bf400e4457ec53f4d14e9ad0dd1825c5e7d7fff2b7669cfb7e",
        "08c2cf49cbda0596da9fdf0bb3e4733e0be2a78a1530e1b452462a8babd341a7",
        "e2413dc48a1229a23adbbcc0e3fa2072debb0717517fcb0256519b08bae34b4e",
    ),
}


# Current compiler and canvas observations from job 161404333307, not historical inputs.
EXPLICIT_SLOTS = {2, 4, 5}
PASSAGE_WRAPS = {
    2: ((0, 28), (29, 59), (60, 65)),
    4: ((0, 29), (30, 61), (62, 85)),
    5: ((0, 34), (35, 70), (71, 102)),
}


def passage_compiler(rows):
    """Read the six single-page operations in reference order, retaining source and line counts."""
    require(len(rows) == 6)
    compiler = []
    last_ref = last_op = -1
    for index, line in enumerate(rows):
        match = re.fullmatch(
            r"passage slot=([0-9]+) ref=([0-9]+) op=([0-9]+) page=([0-9]+) first=([0-9]+) "
            r"source=(loaded|explicit|adjacent|none|caption|fallback) briefLines=([0-9]+) captionLines=([0-9]+)", line)
        require(match)
        slot, ref, op, page, first = map(int, match.groups()[:5])
        require(slot == index and ref > last_ref and op > last_op and page == 0 and first == ref)
        compiler.append((slot, page, match[6], int(match[7]), int(match[8])))
        last_ref, last_op = ref, op
    return compiler


def passage_pairs(pairs):
    require(isinstance(pairs, (list, tuple)))
    seen = set()
    for row in pairs:
        require(isinstance(row, (list, tuple)) and len(row) == 6)
        pair, dark = row[:2]
        require(type(pair) is int and pair in range(3) and isinstance(dark, str) and dark in FAILED_PAIRS)
        require((pair, dark) not in seen)
        seen.add((pair, dark))
        yield row


def passage_fingerprints(pairs, failed):
    """Compare historical RGBA failures independently of current slot coverage."""
    seen = set()
    for pair, dark, reference, actual, _, _ in passage_pairs(pairs):
        seen.add(f"media-passage-{pair}-true width=412 dark={dark}")
        require(all(isinstance(d, str) and re.fullmatch("[a-f0-9]{64}", d) for d in (reference, actual)))
        require(sha256(bytes.fromhex(reference + actual)).hexdigest() == FAILED_PAIRS[dark][pair])
    require(seen == failed)


def passage_attribution(briefs, pairs, slots, compiler, conflicts=()):
    """Return (changed, measured) per failed pair. Measurement needs both canvas and compiler evidence."""
    require(slots == [(slot, 0) for slot in range(6)])
    if compiler is not None:
        require(compiler == [(slot, page, "explicit" if slot in EXPLICIT_SLOTS else "fallback", 1, 0)
                             for slot, page in slots])
    bounds = {slot: (24, 550 + 188 * (slot % 2), 216, 69) for slot, _ in slots}
    # Each slot and theme must have either a canvas or an explicit redraw conflict, exactly once.
    require(isinstance(briefs, dict) and isinstance(conflicts, (set, frozenset, list, tuple)))
    expected = {(slot, dark) for slot in bounds for dark in FAILED_PAIRS}
    require(len(briefs) + len(conflicts) == len(expected))
    for key in (*briefs, *conflicts):
        require(isinstance(key, tuple) and len(key) == 2 and type(key[0]) is int and isinstance(key[1], str))
        require(key in expected)
        expected.remove(key)
    for (slot, _), canvas in briefs.items():
        require(isinstance(canvas, tuple) and len(canvas) == 6 and canvas[:4] == bounds[slot])
        # Both fallback themes measured one untruncated line in job 161474859638.
        ranges, ellipsis = canvas[4:]
        require(ranges == PASSAGE_WRAPS.get(slot, ((0, 13),)) and ellipsis is (slot == 5))
    coverage = {}
    for pair, dark, _, _, total, changes in passage_pairs(pairs):
        require(isinstance(changes, (list, tuple)) and 1 <= len(changes) <= 2)
        previous = 2 * pair - 1
        pixels = measured = 0
        for row in changes:
            require(isinstance(row, (list, tuple)) and len(row) == 6 and all(type(n) is int for n in row))
            slot, count, x0, y0, x1, y1 = row
            require(previous < slot <= 2 * pair + 1)
            previous = slot
            x, y, width, height = bounds[slot]
            require(x <= x0 <= x1 < x + width and y <= y0 <= y1 < y + height)
            require(0 < count <= (x1 - x0 + 1) * (y1 - y0 + 1))
            pixels += count
            if compiler is not None and (slot, dark) in briefs:
                measured += 1
        require(type(total) is int and total == pixels)
        coverage[pair, dark] = len(changes), measured
    return coverage


def passage_complete(coverage):
    """Only the fixed six failed pairs with both slots independently measured are complete."""
    return coverage == {(pair, dark): (2, 2) for pair in range(3) for dark in FAILED_PAIRS}


def reveal_metrics(lines):
    """Match the labelled Reply before and after Show in chat, independently of image height."""
    number = r"-?[0-9]{1,6}[.][0-9]"
    rect = rf"Rect[.]fromLTRB[(]({number}, {number}, {number}, {number})[)]"
    sides = ("windowWidth", "windowHeight", "touchWidth", "touchHeight")
    owner = re.compile(r"noticeReply revealed=(true|false) id=(-?[0-9]{1,10}) "
                       rf"window={rect} touch={rect} first=(null|{'|'.join(sides)})")
    clipped, seen = set(), set()
    hold = owner_id = None
    expected, ordinary, popup = "start", set(), None
    for line in lines:
        # Collapse consecutive samples from one popup. notice_metrics checks every frame and visibility pair.
        menu = re.match(r"(?:visibility )?noticeMore hold=(true|false) opening=([12]) ", line)
        if menu:
            gesture, opening = int(menu[1] == "true"), menu[2]
            if popup == (gesture, opening):
                continue
            popup = gesture, opening
            if opening == "1":
                require(expected == "first menu" and gesture not in ordinary)
                ordinary.add(gesture)
                hold, expected = gesture, "reopen"
            else:
                require(expected == "second menu" and hold == gesture)
                hold, expected = None, "start"
            continue
        if line.startswith(("noticePath=", "noticeReply ")):
            popup = None
        if line.startswith("noticePath="):
            path = re.fullmatch(r"noticePath=104 hold=(true|false)", line)
            require(path and expected == "start")
            hold = int(path[1] == "true")
            require(hold not in seen)
            seen.add(hold)
            expected = "owner"
        elif line.startswith("notice=104 visible="):
            photo = re.fullmatch(rf"notice=104 visible=({NUMBER}) touch=({NUMBER}) revealed=({NUMBER})", line)
            require(expected == "photo" and photo)
            visible, touch, height = map(Decimal, photo.groups())
            require(0 < visible < 48 <= height and touch > 0)
            expected = "revealed"
        elif line.startswith("noticeReply accepted="):
            require(line == "noticeReply accepted=false dismissVisible=false")
            require(expected in ("ordinary refusal", "revealed refusal"))
            expected = "first menu" if expected == "ordinary refusal" else "start"
        elif line.startswith("noticeReply revealed="):
            match = owner.fullmatch(line)
            require(match)
            after, node, window, touch, first = match.groups()
            revealed = int(after == "true")
            # Compare the Reply owner only within one reveal or dismiss/reopen journey.
            if expected in ("start", "owner"):
                owner_id = node
            else:
                require(node == owner_id)
            sizes = []
            for bounds in (window, touch):
                left, top, right, bottom = map(Decimal, bounds.split(", "))
                sizes.extend((right - left, bottom - top))
            require(min(sizes) > 0 and first == next((s for s, n in zip(sides, sizes) if n < 48), "null"))
            if not revealed and expected in ("start", "reopen"):
                # Ordinary More invokes the locked callback only on the first opening.
                expected = "ordinary refusal" if expected == "start" else "second menu"
                continue
            require(expected == ("revealed" if revealed else "owner"))
            expected = "revealed refusal" if revealed else "photo"
            if revealed and first != "null":
                clipped.add(hold)
            yield (f"reply_owner hold={hold} revealed={revealed} id={node} window={sizes[0]}x{sizes[1]} "
                   f"touch={sizes[2]}x{sizes[3]} first={first}")
        elif line.startswith("noticeReply "):
            raise ValueError
        elif "noticeRevealedMore" in line:
            require(expected == "start" and popup is None and hold in clipped)
            require(f"noticeRevealedMore hold={str(bool(hold)).lower()} " in line)
    require(seen == ordinary == {0, 1} and expected == "start")
    yield from notice_metrics(lines, revealed=clipped)


def notice_metrics(lines, *, revealed=None):
    """Pair each option with its visibility sample before reporting bounded diagnostics."""
    options = ("chat.a11y.reply", "chat.media.photo", "decision.showOptions", "chat.earlier.message")
    sides = ("null", "windowWidth", "windowHeight", "touchWidth", "touchHeight")
    number = r"-?[0-9]{1,6}[.][0-9]"
    rect = rf"Rect[.]fromLTRB[(]({number}, {number}, {number}, {number})[)]"
    name, opening_pattern = "noticeMore", r" opening=([12])"
    if revealed is not None:
        options = options[:1]
        name, opening_pattern = "noticeRevealedMore", "()"
    sample = re.compile(
        rf"({name} hold=(true|false){opening_pattern} frame=([0-9]|1[0-9]|2[0-4]) ready=(true|false) "
        rf"span=Offset[(]({number}, {number})[)] viewport={rect} key=([a-zA-Z0-9.]{{1,32}}) id=(-?[0-9]{{1,10}})) "
        rf"enabled=(true|false) layout=([0-9]{{1,5}}) x ([0-9]{{1,5}}) window={rect} touch={rect} "
        r"first=([a-zA-Z]{1,12})")
    visibility = re.compile(
        rf"placed=(true|false) rootEmpty=(true|false) windowEmpty=(true|false) alpha=({NUMBER}) "
        r"visible=(true|false) disabled=(true|false) click=(true|false)")
    paths = {(hold, opening): {} for hold in (0, 1) for opening in (1, 2)}
    if revealed is not None:
        paths = {(hold, 0): {} for hold in revealed}
    valid = True
    rows = (line for line in lines if name in line)
    for line in rows:
        match = sample.fullmatch(line)
        require(match)
        (identity, hold, opening, frame, ready, span, viewport, key, node, enabled,
         width, height, window, touch, first) = match.groups()
        require(key in options and first in sides)
        prefix = f"visibility {identity} "
        companion = next(rows, "")
        require(companion.startswith(prefix))
        state = visibility.fullmatch(companion, len(prefix))
        require(state)
        alpha = Decimal(state[4])
        require(0 <= alpha <= 1)
        placed, root_empty, window_empty, visible, disabled, click = (
            int(state[index] == "true") for index in (1, 2, 3, 5, 6, 7))
        hold, opening, frame = int(hold == "true"), int(opening or 0), int(frame)
        require((hold, opening) in paths)
        ready, enabled = int(ready == "true"), int(enabled == "true")
        signal = ready, span, viewport
        frames = paths[hold, opening]
        observed, keys = frames.setdefault(frame, (signal, {}))
        require(frame == len(frames) - 1)
        require(key not in keys and int(node) not in keys.values() and signal == observed)
        keys[key] = int(node)
        sizes = []
        for bounds in (window, touch):
            left, top, right, bottom = map(Decimal, bounds.split(", "))
            sizes.extend((right - left, bottom - top))
        # Rect rounds both edges. A reported short side may print as exactly 48 during entry.
        index = sides.index(first) - 1 if first != "null" else len(sizes)
        if any(size < 48 for size in sizes[:index]) or (first != "null" and sizes[index] > 48):
            valid = False
        span, viewport, window, touch = (s.replace(" ", "") for s in (span, viewport, window, touch))
        yield (f"{name} hold={hold} opening={opening} frame={frame} ready={ready} "
               f"span={span} viewport={viewport} key={key} id={node} enabled={enabled} layout={width}x{height} "
               f"window={window} touch={touch} first={sides.index(first)} placed={placed} rootEmpty={root_empty} "
               f"windowEmpty={window_empty} alpha={state[4]} hidden={1-visible} disabled={disabled} click={click}")
        terminal = ready and frame >= 5
        # Ready also depends on opacity, so a full span alone cannot end entry.
        if (ready and span != "1024.0,1024.0") or (enabled and (disabled or not click)):
            valid = False
        if visible != (placed and not root_empty and not window_empty and alpha > 0):
            valid = False
        if not visible and click:
            valid = False
        if key == options[0]:
            if enabled or not disabled or click:
                valid = False
        elif terminal and not enabled:
            valid = False
        if (enabled or terminal) and (not visible or min(sizes) < 48 or first != "null"):
            valid = False
    for frames in paths.values():
        last = max(frames, default=-1)
        require(last >= 5 and len(frames) == last + 1)
        for frame, ((ready, _, _), keys) in frames.items():
            require(len(keys) == len(options) and (ready and frame >= 5) == (frame == last))
    require(valid)


def rect_size(rect):
    parts = rect.split(",")
    require(len(parts) == 4 and all(re.fullmatch("-?" + NUMBER, part) for part in parts))
    return parts[2:]


def journey_metrics(lines, *, failed_methods, header_edges=False, header_version=None):
    """Join placement, context, host window, sampled ancestry and action owners within each journey."""
    # The original switch selects historical v1 only. Never infer a version from surviving rows.
    require(type(header_edges) is bool)
    if header_edges:
        require(header_version is None)
        header_version = 1
    scales = {"1.0": "episodeOnePicturesAndLabels", "1.3": "largeText", "2.0": "doubleText"}
    edge_pattern = re.compile(
        r"bubbleEdge=(-?[0-9]+) root=(0) scale=(1[.]0|1[.]3|2[.]0) observation=([1-9][0-9]{0,2}) "
        r"merged=-?[0-9]+ raw=-?[0-9]+ scroll=-?[0-9]+ localCustom=(0|[1-9][0-9]*) reply=([0-9]+) proof=([0-9]+) "
        rf"rowPx=-?{NUMBER},-?{NUMBER} depth=-?[0-9]+ cutPx=-?{NUMBER},-?{NUMBER}")
    index = r"(?:0|[1-9][0-9]{0,9})"
    owner = rf"(?:-2|{index})"
    action_pattern = re.compile(
        rf"actionEdge=({index}) root=({index}) scale=(1[.]0|1[.]3|2[.]0) observation=([1-9][0-9]{{0,2}}) "
        rf"merged=(?:-1|{index}) raw=(-1|{index}(?:,{index})*) "
        rf"tap=(-1|{owner}) hold=(-1|{owner}) custom=(-1|{owner}(?:,{owner})*)")
    route_pattern = re.compile(
        rf"routeEdge=({index}) root=({index}) scale=(1[.]0|1[.]3|2[.]0) observation=([1-9][0-9]{{0,2}}) "
        rf"reply=({index}) proof=({index}) node=({index}) placed=([01]) tap=[01] hold=[01] singleLabel=[01] "
        r"(?:route=0 available=-1 replyShort=-1 photoShort=-1 canReply=(?:-1|[01])|"
        r"route=1 available=[01] replyShort=[01] photoShort=[01] canReply=[01])")
    binding_pattern = re.compile(
        r"bindingEdge=(.+) registered=([01]) header=([01]) current=(-1|[01]) photoExposed=(-1|[01]) replyExposed=(-1|[01])")
    access_pattern = re.compile(
        r"accessEdge=(.+) (?:photo=(?:-1|0) photoOption=-1|photo=1 photoOption=[01]) "
        r"(?:text=(?:-1|0)|text=1 selection=([01]) owner=(-1|[01]) registered=([01]) short=([01]) header=([01]) "
        r"token=(-1|[01]) visible=(-1|[01]) replyBound=([01]) labelBound=([01]) "
        r"(?:option=0 optionReply=-1|option=1 optionReply=[01]))")
    address = "root scale observation reply proof node placed "
    presence = "accessEdge " + address + "photo photoOption text"
    compact_fields = {
        ("routeEdge:1", 16): ("routeEdge " + address +
                            "tap hold singleLabel route available replyShort photoShort canReply").split(),
        ("accessEdge:1", 11): presence.split(),
        ("accessEdge:1", 22): (presence + " selection owner registered short header token visible "
                               "replyBound labelBound option optionReply").split(),
    }
    if header_version is not None:
        require(type(header_version) is int and header_version in (1, 2))
        fields = ("headerEdge root scale observation sourcePlaced attached headerPlaced "
                  "fullWindowAndTouch pressToken measuredHeader mountChanged tokenChanged intervalChanged").split()
        if header_version == 2:
            fields.extend(("coordinatesPresent", "isAttached", "rawMatchCount"))
        compact_fields[f"headerEdge:{header_version}", len(fields)] = fields
    bindings, access = {}, {}
    pending_header = None
    text_steps = set()
    summaries = []
    routes, route_nodes = {}, {}
    required = {
        "target": {"layout.dp", "visible.dp", "touch.dp", "viewport.dp", "focused"},
        "targetContext": {"root.dp", "clip.dp", "tap", "hold", "custom", "parent"},
        "targetWindow": {"owner.dp", "slot.dp", "paint.dp", "touch.dp", "hit.dp"},
    }
    targets, windows = {}, set()
    sampled, parentless, parentless_310, edges = {}, set(), set(), {}
    expected_actions, action_edges = {}, {}
    actions = {}
    pending = None
    overlaps = 0
    for line in lines:
        # Each sampled header precedes its own access, even for equally placed siblings.
        if pending_header is not None:
            require(line.startswith("accessEdge:"))
        # Expand a bounded positional record, then apply the same checks as the labelled form.
        compact = line.startswith(("routeEdge:", "accessEdge:", "headerEdge:"))
        if compact:
            version, *values = line.split(" ", 23)
            names = compact_fields.get((version, len(values)))
            require(names and all(0 < len(value) <= 10 for value in values))
            line = " ".join(f"{name}={value}" for name, value in zip(names, values, strict=True))
        if line.startswith(("target=", "targetContext=", "targetWindow=")):
            fields = [field.split("=", 1) for field in line.split()]
            data = dict(fields)
            require(len(data) == len(fields))
            kind, node = fields[0]
            require(re.fullmatch(r"control-?[0-9]+", node))
            require(all(data.get(field) for field in required[kind]))
            sizes = {field: rect_size(data[field]) for field in required[kind]
                     if field.endswith(".dp") and not (field == "viewport.dp" and data[field] == "none")}
            require(data.get("scale") in scales and re.fullmatch(r"0|[1-9][0-9]*", data.get("root", "")))
            require(re.fullmatch(r"[1-9][0-9]*", data.get("observation", "")))
            key = data["scale"], int(data["observation"]), data["root"], node
            if kind == "targetWindow":
                require(pending is None and key in targets and targets[key][2] and key not in windows)
                windows.add(key)
                continue
            require(data.get("placed") in ("true", "false"))
            placed = data["placed"] == "true"
            if kind == "target":
                require(pending is None and key not in targets)
                visible = all(Decimal(side) > 0 for side in sizes["visible.dp"])
                pending = key, placed, sizes["touch.dp"], visible
            else:
                require(pending and pending[0] == key and (not placed or pending[1]))
                _, local, touch, visible = pending
                require(data.get("host") in ("true", "false"))
                targets[key] = local, placed, data["host"] == "true"
                require(data["tap"] in ("true", "false") and data["hold"] in ("true", "false"))
                require(re.fullmatch(r"[0-9]+", data["custom"]) and re.fullmatch(r"-?[0-9]+", data["parent"]))
                if data["parent"] == "-1":
                    parentless.add(key)
                    if Decimal(touch[0]) == 310:
                        parentless_310.add(key)
                # BubbleEdges checks boundsInRoot on the first shown owner, independent of placement or viewport.
                flags = data["tap"] == "true", data["hold"] == "true", int(data["custom"])
                if key[2] == "0" and visible and all(flags):
                    sampled[key] = flags[2]
                elif visible and any(flags):
                    expected_actions[key] = flags
                # Group by actionable geometry, never by content or generated semantics ID.
                clip = sizes["clip.dp"]
                group = (f"root={key[2]} host={data['host']} live={int(placed)} tap={data['tap']} hold={data['hold']} "
                         f"custom={int(data['custom'])} parent={int(data['parent'] != '-1')} "
                         f"touch={'x'.join(touch)} clip={'x'.join(clip)}")
                actions.setdefault(group, []).append(key[1])
                pending = None
        elif line.startswith("bubbleEdge="):
            edge = edge_pattern.fullmatch(line)
            require(edge)
            node, root, scale, observation, local, reply, proof = edge.groups()
            key = scale, int(observation), root, "control" + node
            require(scale in scales and key not in edges)
            edges[key] = line, int(local), int(reply), int(proof)
        elif line.lstrip().startswith("actionEdge"):
            action = action_pattern.fullmatch(line)
            require(action)
            node, root, scale, observation, ancestors, tap, hold, custom = action.groups()
            key = scale, int(observation), root, "control" + node
            require(scale in scales and key not in action_edges)
            owners = (tap, hold, *custom.split(","))
            flags = tap != "-1", hold != "-1", 0 if custom == "-1" else len(owners) - 2
            require(any(flags) and (root != "0" or not all(flags)))
            action_edges[key] = line, flags, owners, ancestors
        elif line.lstrip().startswith("routeEdge"):
            route = route_pattern.fullmatch(line)
            require(route and (compact or header_version is None))
            source, root, scale, observation, reply, proof, node, placed = route.groups()
            labels = int(reply), int(proof)
            frame = scale, int(observation), root
            key = (*frame, "control" + node)
            require(scale in scales and key not in route_nodes)
            require(node == source or " tap=0 hold=0 singleLabel=0 " not in line)
            route_nodes[key] = placed == "1"
            family, nodes, encoded = routes.setdefault((*frame, source), (labels, {}, compact))
            require(family == labels and encoded == compact)
            nodes[node] = line
        elif line.lstrip().startswith("bindingEdge"):
            binding = binding_pattern.fullmatch(line)
            require(binding)
            owner, registered, header, current, photo, reply = binding.groups()
            require(owner not in bindings and (current == "-1") == (photo == "-1"))
            available = all(flag == "1" for flag in (registered, header, current, photo, reply))
            bindings[owner] = line, available
        elif line.lstrip().startswith("headerEdge"):
            require(compact)
            source, root, scale, step, local, attached, placed, full, token, measured, *changes = values[:13]
            bits = ("0", "1")
            if header_version == 2:
                present, connected, count = values[13:]
                if present == "0":
                    require(connected == count == "-1")
                else:
                    require(present == attached == "1" and connected in bits and re.fullmatch(index, count))
                require((placed in bits) == (connected == count == "1"))
            if attached == "0":
                require(placed == full == token == "-1" and measured == "0")
            else:
                require(attached == "1" and token in bits and measured in bits)
                require((placed == "1" and full in bits) or (placed in ("-1", "0") and full == "-1"))
            # An available header still contributes history. The registry may be shared by siblings.
            if changes != ["-1"] * 3:
                require(all(bit in bits for bit in changes) and (scale, int(step) - 1) in text_steps)
            pending_header = (source, root, scale, step, local), line
        elif line.lstrip().startswith("accessEdge"):
            record = access_pattern.fullmatch(line)
            require(record)
            source, selection, owner, registered, short, header, token, visible, reply, label = record.groups()
            require(source not in access)
            if selection is not None:
                require((selection == "0") == (token == "-1") == (visible == "-1"))
                require(owner == "-1" or token == "1")
                # TextRoute.option needs these guards, independently of who owns the press or can reply.
                if " option=1 " in line:
                    guards = selection, registered, short, header, token, visible, reply, label
                    require(all(flag == "1" for flag in guards))
            detail = None
            if header_version is not None:
                require(compact)
                if header is not None:
                    text_steps.add((values[2], int(values[3])))
                require((pending_header is not None) == (header == "0"))
                if pending_header is not None:
                    header_key, detail = pending_header
                    require(header_key == (*values[:4], values[7]))
                    pending_header = None
            access[source] = line, compact, detail
        elif line.startswith("overlap="):
            overlaps += 1
        elif line.startswith("scale="):
            m = re.fullmatch(
                r"scale=(1\.0|1\.3|2\.0) screens=(\d+) nodes=(\d+) contrastPairs=(\d+) issues=(\d+) targets=(\d+)", line)
            require(m and m[1] in scales and pending is None)
            method = scales.pop(m[1])
            screens, nodes, pairs, issues, total = map(int, m.groups()[1:])
            require(total == len(targets))
            require(all(k[0] == m[1] and host == (k in windows) for k, (_, _, host) in targets.items()))
            # Raw and merged views of the same node report local placement, independent of its ancestors.
            require(all(route_nodes[k] == targets[k][0] for k in route_nodes.keys() & targets.keys()))
            observations = {n for _, n, _, _ in targets}
            require(screens == 118 and (issues == 0 or method in failed_methods))
            require(min(nodes, pairs) > 0 and all(0 < n <= screens for n in observations))
            # Children inherit label counts. Only the raw source reports access, even in healthy families.
            samples = {}
            for (scale, step, _, source), (labels, members, encoded) in routes.items():
                require(scale == m[1] and step <= screens and source in members)
                for node, row in members.items():
                    owner = row.split(" tap=", 1)[0].removeprefix("routeEdge=")
                    photo = " route=1 " in row
                    if photo:
                        require(owner in bindings)
                        sample, available = bindings.pop(owner)
                        require(available == (" available=1 " in row))
                        samples[row] = [sample]
                    if node == source and any(labels):
                        require(owner in access)
                        record, compact, detail = access.pop(owner)
                        require(encoded == compact and photo == (" photo=1 " in record))
                        if " photoOption=1 " in record:
                            require(" available=1 " in row and (" replyShort=1 " in row or " photoShort=1 " in row))
                        records = samples.setdefault(row, [])
                        if detail is not None:
                            records.append(detail)
                        records.append(record)
            require(not bindings and not access)
            text_steps.clear()
            placed = sum(local for local, _, _ in targets.values())
            chain = sum(live for _, live, _ in targets.values())
            rest = issues - len(targets) - overlaps
            require(rest >= 0)
            summaries.append(f"scale={m[1]} screens={screens} nodes={nodes} pairs={pairs} issues={issues} "
                             f"placed={placed} unplaced={len(targets)-placed} chain_placed={chain} "
                             f"affected={len(observations)} overlaps={overlaps} other={rest}")
            live = sum(targets[k][1] for k in windows)
            summaries.append(f"window_links={len(windows)} placed={live} unplaced={len(windows)-live} unmatched=0")
            for group, frames in sorted(actions.items(), key=lambda entry: -len(entry[1])):
                summaries.append(f"short_scale={m[1]} count={len(frames)} {group} observations=" +
                                 ",".join(map(str, frames)))
            # Only failed targets require a bubble. Every reported local action needs its raw family.
            require(all(key[0] == m[1] and key[1] <= screens for key in edges))
            matched = sampled.keys() & edges.keys()
            if targets:
                summaries.append(f"edge_scale={m[1]} required={len(sampled)} matched={len(matched)} "
                                 f"parentless_matched={len(parentless & matched)} "
                                 f"parentless_unmatched={len(parentless - matched)} "
                                 f"parentless_310_matched={len(parentless_310 & matched)} "
                                 f"parentless_310_unmatched={len(parentless_310 - matched)}")
            require(sampled.keys() == matched)
            needed = set()
            for key, (line, local, reply, proof) in edges.items():
                source = (*key[:3], key[3].removeprefix("control"))
                require((source in routes) == (local > 0))
                raw_reply, raw_proof = routes[source][0] if local else (0, 0)
                # Merging can add actions, never replace a raw Reply or proof, even on healthy bubbles.
                require(raw_reply <= reply and raw_proof <= proof and raw_reply + raw_proof <= local)
                if key not in matched:
                    continue
                if local:
                    needed.add(source)
                require(local - raw_reply - raw_proof <= sampled[key] - reply - proof)
                summaries.append(line)
            # Healthy candidates need valid, distinct keys too. Only join failed targets.
            require(all(key[0] == m[1] and key[1] <= screens for key in action_edges))
            gestures = {}
            absent = unresolved = resolved = 0
            for key, flags in expected_actions.items():
                require(key in action_edges and action_edges[key][1] == flags)
                owners = action_edges[key][2]
                for flag, node in zip((" tap=1 ", " hold=1 "), owners):
                    if node not in ("-1", "-2"):
                        gestures.setdefault((*key[:3], node), set()).add(flag)
                absent += owners.count("-1")
                unresolved += owners.count("-2")
                resolved += sum(owner not in ("-1", "-2") for owner in owners)
            if targets:
                count = len(expected_actions)
                summaries.append(f"action_scale={m[1]} required={count} matched={count} "
                                 f"absent={absent} unresolved={unresolved} resolved={resolved}")
                for key in expected_actions:
                    summaries.append(action_edges[key][0])
            parents = {}
            for key, (_, _, owners, ancestors) in action_edges.items():
                # reportChildren stops at nested custom actions. Only a direct callback proves its own gesture.
                node = key[3].removeprefix("control")
                # Each action reports the complete raw path in the same semantics tree.
                path = (node,) if ancestors == "-1" else (node, *ancestors.split(","))
                for child, parent in pairwise((*path, "-1")):
                    require(parents.setdefault((*key[:3], child), parent) == parent)
                # Walk from the root so intermediate children also keep their nearest custom source.
                family = None
                for member in reversed(path):
                    if (*key[:3], member) in routes:
                        family = routes[(*key[:3], member)][1]
                    if (*key[:3], "control" + member) in route_nodes:
                        require(family and member in family)
                if family and node in owners[:2]:
                    row = family.get(node)
                    require(row and (owners[0] != node or " tap=1 " in row)
                            and (owners[1] != node or " hold=1 " in row))
                for source in owners[2:]:
                    if source in ("-1", "-2"):
                        continue
                    family = (*key[:3], source)
                    require(family in routes)
                    if key in expected_actions:
                        needed.add(family)
            # Custom actions and sampled gestures must come from this node or its descendants.
            # Another action may supply the owner's complete path later in this frame.
            for key, (_, _, owners, _) in action_edges.items():
                node = key[3].removeprefix("control")
                for owner in set(owners if key in expected_actions else owners[2:]):
                    if (*key[:3], owner) not in parents:
                        continue
                    while owner != node and owner != "-1":
                        owner = parents[(*key[:3], owner)]
                    require(owner == node)
            # Gestures can identify a raw descendant, never the rest of its custom owner's subtree.
            for key in sorted(routes):
                for node, row in routes[key][1].items():
                    if key not in needed:
                        flags = gestures.get((*key[:3], node), ())
                        if node == key[3] or not any(flag in row for flag in flags):
                            continue
                    summaries.append(row)
                    summaries.extend(samples.get(row, ()))
            routes.clear()
            route_nodes.clear()
            expected_actions.clear()
            action_edges.clear()
            sampled.clear()
            parentless.clear()
            parentless_310.clear()
            edges.clear()
            actions.clear()
            windows.clear()
            targets.clear()
            overlaps = 0
    require(not scales and pending is None and not targets and not overlaps and not windows and not edges
            and not action_edges and not routes and not bindings and not access and pending_header is None)
    # Withhold earlier scales until the entire report validates.
    yield from summaries


def clock(module, suite_name, method):
    path = f"{module}/build/test-results/clockTest/TEST-{suite_name}.xml"
    suite = selected_suite(path, suite_name)
    require(suite.get("tests") == "1")
    require(suite.get("errors") == suite.get("skipped") == "0" and not suite.findall(".//skipped"))
    case, = suite.iter("testcase")
    # Exact JUnit 4 or no-argument platform names. Only the Robolectric class may use the configured SDK suffix.
    names = {method, method + "()"}
    if suite_name == "studio.apps.evidence.PickerFrameTest":
        names.add(method + "[37]")
    require(case in suite and case.get("classname") == suite_name and case.get("name") in names)
    # A budget assertion can fail after the measurement has been printed.
    require(len(case) <= 1 and all(child.tag == "failure" for child in case))
    require(list(suite.iter("failure")) == list(case))
    require(suite.get("failures") == str(len(case)) and suite.find(".//error") is None)
    outputs = list(suite.iter("system-out"))
    if not outputs:
        return []
    output, = outputs
    require(output in suite and not len(output))
    return (output.text or "").splitlines()


def measurement(lines, prefix, pattern):
    line, = (line for line in lines if line.lstrip().startswith(prefix))
    match = re.fullmatch(pattern, line.removeprefix(prefix))
    require(line.startswith(prefix) and match)
    return match.groups()


def packs():
    clock("script/compiler", "studio.script.compiler.PackBudgetTest", "everyEpisodeFitsBothBudgets")
    table = [line for line in read_report(PACK_REPORT).splitlines() if "|" in line]
    require(len(table) == 8 and table[:2] == [PACK_HEADER, "| ---: " * 8 + "|"])
    values = {}
    for episode, row in enumerate(table[2:], 1):
        cells = row.split(" | ")
        require(len(cells) == 8 and cells[0] == f"| {episode}" and cells[-1].endswith(" |"))
        require(all(re.fullmatch(r"[1-9][0-9]{0,9}", cells[i]) for i in (1, 3, 4)))
        require(re.fullmatch(r"0|[1-9][0-9]{0,9}", cells[2]))
        require(re.fullmatch(r"[1-9][0-9]{1,2}", cells[6]) and int(cells[6]) in range(50, 501, 25))
        for label, raw in (("cold", cells[5]), ("median", cells[7][:-2])):
            require(re.fullmatch(r"[0-9]{1,9}\.[0-9]{3}", raw))
            values[f"pack_{episode}_{label}_ms"] = Decimal(raw)
    return values


def replay():
    lines = clock("engine", "studio.engine.ReplayerTest", "reproducesTwoHundredLiveJournalsAtTheReplayBudget")
    rate, = measurement(lines, "Replay:", rf" 200 journals, [1-9][0-9]{{0,9}} inputs, ({NUMBER}) inputs/s")
    return {"replay_inputs_per_second": Decimal(rate)}


def picker():
    lines = clock("apps/evidence", "studio.apps.evidence.PickerFrameTest",
                  "measureSixtyPinsFromPreparedOwnerToFirstLayout")
    samples, median = measurement(lines, "First layout samples in ms", rf" \[([^\]]{{1,360}})\], median ({NUMBER})")
    entries = samples.split(", ")
    require(len(entries) == 9 and all(re.fullmatch(NUMBER, item) for item in entries))
    readings = sorted(map(Decimal, entries))
    require(readings[0] > 0 and readings[4] == Decimal(median))
    return {"picker_60_median_ms": readings[4]}


def duration_ms(text):
    # Kotlin Duration writes sub-second values in a single unit, longer values as e.g. 1m 2.5s.
    unit_ms = {"ns": "0.000001", "us": "0.001", "ms": "1", "s": "1000",
               "m": "60000", "h": "3600000", "d": "86400000"}
    total = Decimal(0)
    previous = None
    for part in text.split(" "):
        match = re.fullmatch(r"([0-9]{1,9}(?:\.[0-9]{1,9})?)(ns|us|ms|s|m|h|d)", part)
        require(match)
        raw, unit = match.groups()
        scale = Decimal(unit_ms[unit])
        value = Decimal(raw) * scale
        require(previous is None or 1000 <= scale < previous and value < previous)
        require("." not in raw or unit in ("us", "ms", "s"))
        total += value
        previous = scale
    return total


def saved_boot():
    lines = clock("app", "studio.app.SavedBootBudgetTest", "verifiedMidpointBootFitsTheJvmBudget")
    duration, = measurement(lines, "Midpoint boot median", r" (.{1,50}) over 9 reads")
    return {"saved_boot_median_ms": duration_ms(duration)}


REQUIRED = {"pack": packs, "replay": replay, "picker": picker, "saved_boot": saved_boot}
OPTIONAL = (
    ("first_right_season_ms", "engine", "studio.engine.TareekhFirstRightTest",
     "firstRightSeasonFitsTheExecutionBudget", "Six episodes:", rf" ({NUMBER}) ms"),
    ("history_median_us", "engine", "studio.engine.HistoryTest",
     "oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds", "Episode 1 history median", r" ([0-9]{1,12}) us"),
    ("late_load_median_us", "engine", "studio.engine.LoaderTest",
     "aLateFirstEpisodeResumesUnderTheMedianBudget", "Episode 1 late load median", r" ([0-9]{1,12}) us"),
    ("campaign_elapsed_ms", "sim", "studio.sim.CampaignBenchTest",
     "fullCarriedSeasonFitsTheFourCoreBudget", "Season runs=",
     r"24000 elapsedMs=([0-9]{1,12}) sampledPeakBytes=[0-9]{1,18}"),
)


def optional_metric(label, module, name, method, prefix, pattern):
    value, = measurement(clock(module, name, method), prefix, pattern)
    return {label: Decimal(value)}


def emit(read, *args):
    try:
        values = read(*args)
        require(all(0 < value <= 10**12 for value in values.values()))
    except (OSError, ValueError, ArithmeticError, LookupError, ElementTree.ParseError):
        return False
    for name, value in values.items():
        print(f"{name}={value:f}")
    return True


def main():
    missing = 0
    for group, read in REQUIRED.items():
        if len(sys.argv) != 1 or not emit(read):
            print(f"missing_{group}=1")
            missing += 1
    if len(sys.argv) == 1:
        for metric in OPTIONAL:
            emit(optional_metric, *metric)
    print(f"missing_required={missing}")
    return int(missing != 0)


if __name__ == "__main__":
    sys.exit(main())
