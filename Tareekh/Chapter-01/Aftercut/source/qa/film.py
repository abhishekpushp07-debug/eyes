"""python qa/film.py /path/to/chromium [--shots]"""
from pathlib import Path
from playwright.sync_api import sync_playwright
import sys
game=(Path(__file__).resolve().parents[1]/'Tareekh-01-Aftercut.html').as_uri()
with sync_playwright() as pw:
 browser=pw.chromium.launch(executable_path=str(Path(sys.argv[1]).resolve()),args=['--no-sandbox'])
 for w,h in [(390,844),(1366,768),(844,390)]:
  page=browser.new_page(viewport={'width':w,'height':h}, is_mobile=w<1000,has_touch=w<1000,offline=True)
  page.set_default_timeout(8500)
  errs=[]
  page.on('pageerror',lambda e:errs.append(str(e)))
  page.goto(game)
  def shot(l):
   if '--shots' in sys.argv:
    page.screenshot(path='/tmp/cut'+str(w)+l+'.jpg')
  page.evaluate('document.fonts.ready')
  shot('title')
  page.locator('#filmPlay').click()
  page.wait_for_function("prologue.currentTime>0.18 && !prologue.muted && prologue.volume>0 && prologue.videoWidth===(innerWidth<innerHeight*.95?720:1280)")
  print(w,page.evaluate('({t:prologue.currentTime,d:prologue.duration,playing:!prologue.paused,muted:prologue.muted,decoded:prologue.webkitAudioDecodedByteCount})'),flush=True)
  page.evaluate('prologue.currentTime=17.5')
  page.wait_for_function('prologue.currentTime>17.9 && prologue.readyState >=3')
  shot('film')
  page.evaluate('prologue.currentTime=55.6')
  page.wait_for_function('!app.inert && lobby.hidden')
  shot('open')
  page.locator('button[aria-label=Menu]').click()
  page.get_by_text('Film dobara dekho').click()
  page.wait_for_function('app.inert && prologue.currentTime > .1 && prologue.currentTime < 5')
  page.locator('#filmSkip').click()
  page.wait_for_function('!app.inert && prologue.paused')
  page.locator('.swipe button').click()
  page.wait_for_selector('[aria-label=Daksh]')
  shot('back')
  assert not errs,errs
  print('OK',w,h,'offline Hindi video, menu replay, skip and first interaction',flush=True)
  page.context.close()
 browser.close()
