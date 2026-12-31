import pathlib,subprocess
from playwright.sync_api import sync_playwright
subprocess.run('ffmpeg -loglevel error -y -f lavfi -i testsrc2=size=320x240:rate=15 -t 6 -c:v libvpx /tmp/demo.webm'.split(),check=True)
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=__import__('os').environ.get('CHROME','/usr/bin/chromium'),args=['--no-sandbox'])
 p=b.new_page()
 p.route('https://example.org/',lambda r:r.fulfill(content_type='text/html',body='<div class="video-ad-overlay">AD</div><video loop src="/demo.webm"></video><button>Servidor</button>'))
 p.route('**/demo.webm',lambda r:r.fulfill(path='/tmp/demo.webm',content_type='video/webm'))
 p.goto('https://example.org/')
 p.evaluate(pathlib.Path('assets/player.js').read_text())
 assert not p.locator('div').is_visible() and p.locator('button').is_visible()
 p.locator('video').dblclick()
 p.wait_for_function('document.fullscreenElement && window.__tvPlaying()',timeout=4000)
 print(p.evaluate('[document.fullscreenElement.videoWidth,document.fullscreenElement.videoHeight,getComputedStyle(document.fullscreenElement).objectFit]'))
 assert p.evaluate('getComputedStyle(document.fullscreenElement).objectFit==="contain"')
 p.evaluate('document.exitFullscreen()')
 p.evaluate('document.querySelector("video").pause()')
 assert not p.evaluate('window.__tvPlaying()')
 b.close()
