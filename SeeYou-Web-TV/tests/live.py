import os,pathlib
from playwright.sync_api import sync_playwright
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.environ['CHROMIUM_PATH'],args=['--no-sandbox'])
 p=b.new_page()
 p.route('https://example.org/**',lambda r:r.fulfill(content_type='text/html',body='<header><button style="font-size:16px">Menu</button></header><main class="overflow-y-auto" style="overflow-y:auto;height:450px"></main>'))
 p.goto('https://example.org/')
 p.evaluate(pathlib.Path('app/src/main/assets/tv-navigation.js').read_text())
 p.evaluate("""() => {
 document.querySelector('main').innerHTML='<div role="button" class="group" tabindex="0" style="height:68px"><span class="text-sm font-semibold" style="font-size:14px">Canal</span></div>'.repeat(2000)
 history.pushState({},'', '/live');document.body.append(document.createElement('i'))
 }""")
 p.wait_for_selector('html[data-tv-live]')
 assert p.locator('span').first.evaluate('e=>getComputedStyle(e).fontSize')=='20px'
 assert p.locator('button').evaluate('e=>getComputedStyle(e).fontSize')=='16px'
 p.locator('[role=button]').first.focus()
 p.evaluate('''() => {window.reads=0;const orig=Element.prototype.getBoundingClientRect;Element.prototype.getBoundingClientRect=function(){reads++;return orig.call(this)}}''')
 for direction in ['ArrowDown','ArrowUp']:
  for i in range(100):p.keyboard.press(direction)
  print(direction,p.evaluate('[Array.from(document.querySelector("main").children).indexOf(document.activeElement),reads]'))
  assert p.evaluate('document.activeElement===document.querySelector("main").children['+('100' if direction=='ArrowDown' else '0')+']')
 assert p.evaluate('reads')<4000
 p.evaluate("history.pushState({},'', '/');document.body.append(document.createElement('i'))")
 assert p.locator('span').first.evaluate('e=>getComputedStyle(e).fontSize')=='14px'
 b.close()
