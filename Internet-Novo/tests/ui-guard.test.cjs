const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const src=fs.readFileSync(path.join(__dirname,'../app/src/main/java/br/com/internet/novo/MainActivity.java'),'utf8');
const storage=fs.readFileSync(path.join(__dirname,'../app/src/main/java/br/com/internet/novo/StorageSupervisor.java'),'utf8');
let n=0;function check(test,msg){assert.ok(test,msg);n++}
check(!/\bEditText\b|openInput\(/.test(src),'No native input bar');
check(src.includes('GOOGLE_HOME="https://www.google.com/"'),'Actual Google home root');
check((src.match(/openDirect\(GOOGLE_HOME\)/g)||[]).length===2,'Google shortcuts on home and web');
check(src.includes('case "search":canvas.drawCircle'),'Draws actual search icon');
check(src.includes('TextClock time=clock(47)'),'Large home clock remains');
check(src.includes('new View[4],new View[3]'),'Seven shortcuts plus magnifier');
check(src.includes('setNextFocusDownId(web.getId())'),'Toolbar remote focus goes to page');
check(src.includes('web.clearCache(true)'),'Supported cache clearing API');
check(!/removeAllCookies\(|removeSessionCookies\(|deleteAllData\(|clearFormData\(|clearApplicationUserData\(/.test(src+storage),'No session or preference deletion');
check(src.includes('!document.querySelector(\'iframe\')')&&src.includes('!m.paused && !m.ended'),'Defer when video or embedded player active');
check(src.includes('LOAD_NO_CACHE:WebSettings.LOAD_DEFAULT'),'Cache pressure mode');
check(storage.includes('new File(base,"internet-tmp")'),'Temporary cleanup scoped to app scratch');
check(src.includes('handler.postDelayed(this,30000L)'),'Periodic storage scan');
console.log(n+' UI and storage invariants passed');
