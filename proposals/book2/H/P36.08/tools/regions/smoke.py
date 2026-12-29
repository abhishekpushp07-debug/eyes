"""Run with existing Playwright and Chromium, no server required."""
from pathlib import Path
from shutil import which
from playwright.sync_api import sync_playwright

with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=which("chromium"))
    page = browser.new_page(offline=True)
    errors = []
    page.on("request", lambda req: errors.append(req.url) if not req.url.startswith(("file:", "blob:")) else None)
    page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    page.goto(Path(__file__).with_name("index.html").resolve().as_uri())
    assert not errors, errors

    def add(key, shape, coords):
        if page.is_enabled("#shape"):
            page.select_option("#shape", shape)
            page.fill("#rid", key)
        page.fill("#words", key)
        page.fill("#coords", coords)
        page.press("#add", "Enter")
        assert key in page.input_value("#block")

    add("Box", "rect", "0,0,0.5,0.5")
    page.select_option("#mode", "Pair")
    add("Dot", "circle", "0.25,0.25,0.1")
    assert "Overlap" in page.inner_text("#notice")
    add("Triangle", "polygon", "0.6,0.6,1,1,0.6,1")
    assert page.locator("svg > *").count() == 6
    art = page.input_value("#block")
    page.click("#load")
    assert page.input_value("#block") == art
    page.select_option("#mode", "Scan")
    add("Lower", "rect", "0,0.6,1,0.1")
    add("Upper", "rect", "0,0.1,1,0.1")
    page.click("#load")
    lines = page.input_value("#block")
    assert lines.index("Upper") < lines.index("Lower")
    page.select_option("#mode", "Picture")
    assert page.input_value("#block") == art
    assert not errors, errors
    print("PASS offline picture, pair and scan. No network requests or console errors.")
    browser.close()
