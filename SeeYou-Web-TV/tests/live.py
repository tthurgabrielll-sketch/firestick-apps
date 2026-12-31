import os,pathlib
from playwright.sync_api import sync_playwright
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.environ['CHROMIUM_PATH'],args=['--no-sandbox'])
 p=b.new_page()
 p.route('https://example.org/**',lambda r:r.fulfill(content_type='text/html',body='<header data-tv-topbar><nav><button style="font-size:16px">Menu</button></nav></header><main class="overflow-y-auto" style="overflow-y:auto;height:450px"></main>'))
 p.goto('https://example.org/')
 p.evaluate(pathlib.Path('app/src/main/assets/tv-navigation.js').read_text())
 p.evaluate("""() => {
 document.querySelector('main').innerHTML='<div role="button" class="group" tabindex="0" style="height:68px"><span class="text-sm font-semibold" style="font-size:14px">Canal</span></div>'.repeat(2000)
 history.pushState({},'', '/live');document.body.append(document.createElement('i'))
 }""")
 p.wait_for_selector('html[data-tv-live]')
 assert p.locator('span').first.evaluate('e=>getComputedStyle(e).fontSize')=='25px'
 assert p.locator('button').evaluate('e=>getComputedStyle(e).fontSize')=='25px'
 p.locator('[role=button]').first.focus()
 p.evaluate('''() => {window.reads=0;const orig=Element.prototype.getBoundingClientRect;Element.prototype.getBoundingClientRect=function(){reads++;return orig.call(this)}}''')
 for direction in ['ArrowDown','ArrowUp']:
  for i in range(100):p.keyboard.press(direction)
  print(direction,p.evaluate('[Array.from(document.querySelector("main").children).indexOf(document.activeElement),reads]'))
  assert p.evaluate('document.activeElement===document.querySelector("main").children['+('100' if direction=='ArrowDown' else '0')+']')
 assert p.evaluate('reads')<4000
 p.evaluate('''() => {
  window.changes=0;document.addEventListener('focusin',()=>changes++);
  const list=document.querySelector('main');
  window.position=()=>Array.from(list.children).indexOf(document.activeElement);
  window.inView=()=>{const r=document.activeElement.getBoundingClientRect(),b=list.getBoundingClientRect();return r.top>=b.top&&r.bottom<=b.bottom};
 }''')
 p.keyboard.down('ArrowDown')
 assert p.evaluate('position()')==1
 for i in range(25):
  p.wait_for_timeout(65)
  p.keyboard.down('ArrowDown')
  assert p.evaluate('inView()')
 p.keyboard.up('ArrowDown')
 distance=p.evaluate('position()')
 print('Held:',distance,'rows;',p.evaluate('changes'),'focus events')
 assert 1 < distance <= 26 and p.evaluate('changes')==distance
 p.keyboard.press('ArrowUp')
 assert p.evaluate('position()')==distance-1
 p.evaluate('document.querySelector("main").lastElementChild.focus()')
 p.keyboard.press('ArrowDown')
 assert p.evaluate('position()')==1999
 p.evaluate("history.pushState({},'', '/');document.body.append(document.createElement('i'))")
 assert p.locator('span').first.evaluate('e=>getComputedStyle(e).fontSize')=='14px'
 b.close()
