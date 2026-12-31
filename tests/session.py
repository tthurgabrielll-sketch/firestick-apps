import os,pathlib
from playwright.sync_api import sync_playwright
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.environ.get('CHROME','/usr/bin/chromium'),args=['--no-sandbox'])
 p=b.new_page()
 p.route('https://example.org/',lambda r:r.fulfill(content_type='text/html',body='<video muted autoplay loop src="/demo.webm"></video>'))
 p.route('**/demo.webm',lambda r:r.fulfill(path='/tmp/demo.webm',content_type='video/webm'))
 p.goto('https://example.org/')
 p.wait_for_function('document.querySelector("video").currentTime>0')
 p.evaluate(pathlib.Path('assets/player.js').read_text())
 assert p.evaluate('window.__tvPlaying()')
 p.evaluate('document.querySelector("video").remove()')
 assert not p.evaluate('window.__tvPlaying()')
 p.evaluate("document.cookie='teste=sessao; Secure';localStorage.setItem('teste','favorito')")
 p.context.new_cdp_session(p).send('Network.clearBrowserCache')
 p.reload()
 assert p.evaluate("document.cookie==='teste=sessao' && localStorage.getItem('teste')==='favorito'")
 print('OK: active, detached, cookie, localStorage')
 b.close()
