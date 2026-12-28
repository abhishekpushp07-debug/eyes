"""Run with Python Playwright installed, passing the local Chromium path as argv[1].
Use --shots to save screenshots next to this script. No app state is injected.
"""
import sys
from pathlib import Path

from playwright.sync_api import sync_playwright

qa = Path(__file__).resolve().parent
game = (qa.parent / 'Tareekh-01-Aftercut.html').as_uri()
browser_path = Path(sys.argv[1]) if len(sys.argv) > 1 else qa.parents[1] / 'visual/qa/chromium'


def play(browser, mobile):
    name = 'phone' if mobile else 'desktop'
    w, h = (375, 812) if mobile else (1366, 768)
    page = browser.new_page(viewport={'width': w, 'height': h}, has_touch=mobile, is_mobile=mobile, offline=True)
    page.set_default_timeout(5500)
    errors, network, visited = [], [], []
    page.on('pageerror', lambda e: errors.append(str(e)))
    page.on('request', lambda req: network.append(req.url) if req.url.startswith(('http:', 'https:')) else None)
    find = page.locator

    def hit(q, i=0):
        control = find(q).nth(i)
        control.tap() if mobile else control.click()

    def option(i=0):
        hit('.tr-choices .tr-choice', i)

    def skip():
        if find('#filmSkip').is_visible():
            hit('#filmSkip')

    def check(scene):
        try:
            page.wait_for_function("""id => JSON.parse(localStorage.getItem('tareekh.01.recut.v1'))
                                   ?.route.at(-1).id === id""", arg=scene)
        except Exception:
            print('Expected', scene, find('body').inner_text()[:700], errors, flush=True)
            raise
        visited.append(scene)
        assert page.evaluate('document.documentElement.scrollWidth <= innerWidth + 1'), scene
        assert find('.tr-stage .tr-photo').evaluate('e=>!!e.getAttribute("src") && e.getAttribute("src")!=="undefined"')
        if '--shots' in sys.argv:
            page.wait_for_timeout(240)
            page.screenshot(path=str(qa / f'{name}-{scene}.png'))

    def note_count():
        return int(find('.tr-count').text_content() or '0')

    def feedback():
        assert find('.tr-feedback').text_content().strip()
        assert find('.tr-feedback').is_visible() or find('.tr-hint').is_visible()

    def drag(q):
        r = find(q).bounding_box()
        x, y = r['x'] + r['width'] * .87, r['y'] + r['height'] / 2
        page.mouse.move(x, y)
        page.mouse.down()
        page.mouse.move(x - r['width'] * .76, y, steps=9)
        page.mouse.up()

    def photo(stage):
        check('panel' if stage else 'frames')
        hit('.probe button', 1)
        feedback()
        hit('.probe button')
        assert not find('.gx .ok').count()
        hit('.gx .actions button', 1)
        hit('.gx .ok')
        check('screws' if stage else 'crate')
        hit('.gx [role=checkbox]')
        if not stage:
            hit('.gx [role=checkbox]', 1)
        hit('.gx .ok')
        feedback()
        hit('.gx .actions button', 1)
        hit('.gx .ok')
        feedback()
        hit('.gx [role=checkbox]', 3)
        if not stage:
            hit('.gx [role=checkbox]', 11)
        hit('.gx .ok')

    try:
        page.goto(game)
        skip()
        check('open')
        hit('.swipe button') if mobile else drag('.swipe')
        check('back')
        hit('[aria-label="Mic"]')
        feedback()
        assert note_count() == 1
        hit('[aria-label="Ek kadam peechhe"]') if mobile else page.keyboard.press('Control+z')
        assert note_count() == 0
        hit('[aria-label="Nishaan chhupao"]')
        assert find('.tr-spot:disabled').count() == 3
        hit('[aria-label="Nishaan dikhao"]')
        hit('[aria-label="Bada karke dekho"]')
        hit('[aria-label="Bada karo"]')
        assert find('.tr-viewer .tr-magnified').is_visible()
        hit('[aria-label="Waapas"]')
        option() if mobile else hit('[aria-label="Daksh"]')
        check('after')
        if mobile:
            hit('[aria-label="Dono photos"]')
        else:
            option()
            check('seal')
            option()
        photo(False)
        check('count')
        hit('.tr-saved')
        assert '12' in find('dialog[open]').inner_text()
        hit('.tr-tab', 1)
        assert '4 aur 12' in find('dialog[open]').inner_text()
        hit('[aria-label="Band karo"]')
        before = note_count()
        page.reload()
        skip()
        check('count')
        assert note_count() == before
        option(int(mobile))
        if mobile:
            check('pass')
        else:
            check('apron')
        option()
        check('duty')
        option()
        check('dawn')
        if mobile:
            hit('.tr-vo')
            hit('[aria-label="Khidki"]')
            check('local')
            page.wait_for_function("document.querySelector('.tr-film').currentTime > .08")
            opacity="e=>e.getContext('2d').getImageData(480,270,1,1).data[3]"
            assert find('.mist').evaluate(opacity)>80
            drag('.mist')
            assert find('.mist').evaluate(opacity)<8
            option()
            check('dawn')
        hit('[aria-label="List dekho"]')
        option(int(mobile))
        for scene in ['office', 'invite', 'orders']:
            check(scene)
            option()
        check('clocks')
        for n in [0, 2]:
            hit('.twins button', n)
        feedback()
        for n in [1, 2, 0, 3]:
            hit('.twins button', n)
        check('yash')
        option(int(mobile))
        check('name')
        option()
        check('star')
        option(int(mobile))
        check('edit')
        option()
        check('camera')
        hit('.switchboard button')
        hit('.gx .ok')
        feedback()
        hit('.gx .actions button')
        hit('.switchboard button', 3)
        hit('.gx .ok')
        check('blind')
        option(int(mobile))
        check('blindok')
        option()
        check('rushes')
        option(1)
        feedback()
        option()
        check('argument')
        option(int(mobile))
        check('chai')
        option(int(mobile))
        photo(True)
        check('guard')
        option(int(mobile))
        check('voice')
        option()
        check('draft')
        draft = find('.phone p span').text_content()
        hit('.gx .rail') if mobile else drag('.gx .rail')
        check('post')
        assert ('Gate 2' if mobile else 'Tambe') in find('.tr-stage').inner_text()
        option()
        check('mother')
        option(int(mobile))
        check('reply')
        option(2 if mobile else 0)
        check('gate')
        option(int(mobile))
        check('lawn')
        if mobile:
            option()
            check('far')
        else:
            hit('[aria-label="Paas jaao"]')
            check('offer')
            hit('[aria-label="Dhakkan"]')
            check('cap')
            drag('.gx .turn')
            check('near')
        option()
        check('stagecall')
        assert ('Laptop' in find('.tr-rail').inner_text()) != mobile
        option()
        check('statement')
        option()
        feedback()
        assert find('.tr-choices .tr-choice').count() == 1
        option()
        for scene in ['cost', 'late', 'call']:
            check(scene)
            if scene == 'call':
                assert ('show' in find('.tr-title').text_content().lower()) == mobile
            option()
        check('wait')
        if not mobile: assert "Gate tak mat aana" in find(".tr-rail").inner_text()
        option()
        check('quote')
        find('.phone .ok').wait_for()
        assert find('.phone p').text_content() == draft
        hit('.phone .ok')
        check('chat')
        option()
        check('papa')
        option(0 if mobile else 2)
        check('end')
        assert 'Mera kya hoga' in find('.tr-title').text_content()
        option()
        clues = note_count()
        assert find('.tr-entry').count() == clues and clues >= 15
        hit('.tr-entry')
        assert 'Papa' in find('.tr-paper').inner_text()
        hit('[aria-label="Band karo"]')
        option(1)
        hit('.tr-paper .tr-choice')
        assert note_count() == clues
        option(1)
        hit('.tr-paper .tr-back')
        check('open')
        assert not note_count()
        assert not errors and not network, (errors, network)
        print(name, 'OK', len(set(visited)), 'scenes,', clues, 'clues, no page errors or web requests', flush=True)
    except Exception:
        print(name, visited[-1:], errors, find('body').inner_text()[:700], flush=True)
        page.screenshot(path=str(qa / f'{name}-issue.png'))
        raise
    finally:
        page.context.close()


if __name__ == '__main__':
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=str(browser_path.resolve()), args=['--no-sandbox'])
        for mobile in [True, False]:
            play(browser, mobile)
        browser.close()
