"""Round trip a local region block through the contact sheet without actual pictures."""
import json
from pathlib import Path
from shutil import which
from tempfile import TemporaryDirectory
from contextlib import chdir
import sys
import tomllib

from playwright.sync_api import sync_playwright

here = Path(__file__).resolve().parent
for pocket in ("P36.11", "P36.12"):
    sys.path.insert(0, str(here.parents[2] / pocket / "tools/art"))

from sheet import sheet


def exchange(page):
    page.goto((here / "index.html").as_uri())
    page.select_option("#mode", "Pair")
    header = '[[art]]\nid = "tile"'
    page.fill("#block", header)
    page.press("#load", "Enter")
    page.press("summary", "Enter")
    rows = [
        dict(id="box", shape="rect", coords=[0, 0, .1, .2], altLabel="A < B"),
        dict(id="point", shape="circle", coords=[.5, .5, .1], altLabel='B "C"'),
        dict(id="edge", shape="polygon", coords=[.7, .8, 1, 1, .9, .8], altLabel="D & E"),
    ]
    page.fill("#regions", json.dumps(rows))
    page.press("#importRows", "Enter")
    block = page.input_value("#block")
    assert block.startswith(header)
    assert tomllib.loads(block)["art"][0]["regions"] == rows
    assert page.locator("svg > *").count() == 6
    for bad in [None, dict(rows[1], coords=[0, 0, .5]), rows[0], dict(rows[1], extra=1)]:
        page.fill("#regions", json.dumps([rows[0], bad]))
        page.press("#importRows", "Enter")
        assert page.input_value("#block") == block
        assert page.locator("svg > *").count() == 6
    page.fill("#block", block.replace("tile", "changed"))
    page.fill("#regions", "[]")
    page.press("#importRows", "Enter")
    assert "Apply the edited binding" in page.inner_text("#notice")
    page.press("#load", "Enter")
    page.press("#copyRows", "Enter")
    exported = json.loads(page.evaluate("window.getSelection().toString()"))
    assert exported == rows
    page.select_option("#mode", "Scan")
    assert page.is_hidden("#sheet")
    return exported


def review(rows):
    stage = Path("build/art/mini")
    stage.mkdir(parents=True)
    manifest = [dict(id="tile", brief="Sample", alt="Shapes", regions=rows)]
    (stage / "e1.json").write_text(json.dumps(manifest))
    sheet("mini", 1)
    html = Path("build/mini-e1.html").read_text()
    for shape in ("rect", "circle", "polygon"):
        assert html.count("<" + shape + " ") == 1
    assert "<li>A &lt; B</li><li>B &quot;C&quot;</li><li>D &amp; E</li>" in html


with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=which("chromium"))
    page = browser.new_page(offline=True)
    errors = []
    page.on("request", lambda req: errors.append(req.url) if not req.url.startswith("file:") else None)
    page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    exported = exchange(page)
    with TemporaryDirectory() as tmp, chdir(tmp):
        review(exported)
    browser.close()
    assert not errors, errors
    print("PASS offline region exchange with contact sheet")
