"""A web page becomes a PDF, printed by Chrome with the page size the page itself asks for (here: the shape of a phone).
usage: python3 gen/chapters/pdf/topdf.py in.html out.pdf ["Title" ["Subject"]]"""
import os, pathlib, sys
from playwright.sync_api import sync_playwright

src, dst = sys.argv[1], sys.argv[2]
chrome = "/usr/bin/google-chrome"
with sync_playwright() as p:
    b = p.chromium.launch(args=["--no-sandbox"], **({"executable_path": chrome} if os.path.exists(chrome) else {}))
    pg = b.new_page()
    pg.goto(pathlib.Path(src).resolve().as_uri())
    pg.wait_for_timeout(500)
    pg.pdf(path=dst, prefer_css_page_size=True, print_background=True)
    b.close()
if len(sys.argv) > 3:  # the name the owner sees when he opens the file
    from pypdf import PdfReader, PdfWriter
    w = PdfWriter()
    w.append(PdfReader(dst))
    w.add_metadata({"/Title": sys.argv[3], "/Author": "Abhishek", **({"/Subject": sys.argv[4]} if len(sys.argv) > 4 else {})})
    w.write(dst)
print("pdf:", dst, "·", len(__import__("pypdf").PdfReader(dst).pages), "pages")
