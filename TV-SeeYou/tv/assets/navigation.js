/* TV remote adapter: preserve the SeeYou DOM and its original event handlers. */
(function () {
  'use strict';
  if (window.top !== window || window.__tvRemote) return;
  const SEL = 'button,a[href],input:not([type=hidden]),select,textarea,summary,[role=button],[role=link],[role=tab],[role=menuitem],[role=option],[role=combobox],[role=slider],[role=menuitemcheckbox],[role=menuitemradio],[role=treeitem],[role=checkbox],[role=radio],[role=switch],[tabindex]:not([tabindex="-1"]),[onclick],[contenteditable]:not([contenteditable=false]),video[controls]';
  const ROOT = () => document.scrollingElement || document.documentElement;
  const menuAttr = 'data-firetv-menu', movedAttr = 'data-firetv-moved', backAttr = 'data-firetv-back';
  const focusAttr = 'data-firetv-focus', fullAttr = 'data-firetv-fullscreen';
  const norm = s => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/\s+/g, ' ').trim().toLowerCase();
  const label = e => norm(e.getAttribute('aria-label') || e.getAttribute('title') || e.textContent || '');
  const editable = e => !!e && e.matches('textarea,[contenteditable=true],input:not([type=button]):not([type=submit]):not([type=checkbox]):not([type=radio]):not([type=range]):not([type=reset])');
  const basic = e => e && e.isConnected && !e.disabled && e.getAttribute('aria-disabled') !== 'true' && !e.closest('[hidden],[inert],[aria-hidden=true],[' + backAttr + ']');
  const center = r => ({x:(r.left+r.right)/2,y:(r.top+r.bottom)/2});
  let focused=null, lastContent=null, lastMenu=null, menu=null, cache=null, cacheScope=null, cacheTime=0;
  let setupDone=false, dirty=true, framePending=false, marking=false, pointerAt=0, full=false, restoring=false;
  let clickUntil=0,previousModal=null,priorModalFocus=null;
  let route='', restoreId=0, saveTimer=0, memory={};
  const storeKey='firetv-navigation-v4';

  function box(e){return e.getBoundingClientRect()}
  function displayed(e){
    if(!basic(e))return false;
    const r=box(e),s=getComputedStyle(e);
    return r.width>=5&&r.height>=5&&s.display!=='none'&&s.visibility!=='hidden'&&+s.opacity>0.05;
  }
  function activeDialog(){
    const explicit=Array.from(document.querySelectorAll('[role=dialog],[role=alertdialog],[aria-modal=true],dialog[open]')).reverse().find(displayed);
    if(explicit)return explicit;
    for(const e of document.querySelectorAll('button,[role=button]')){
      if(!displayed(e)||!/^(entendi|ok|fechar|atualizar|continuar|got it)$/.test(label(e)))continue;
      const q=center(box(e)),hit=document.elementFromPoint(q.x,q.y);
      if(!hit||!(e===hit||e.contains(hit)))continue;
      for(let p=e.parentElement;p&&p!==document.body;p=p.parentElement){
        const r=box(p);
        if(getComputedStyle(p).position==='fixed'&&r.width>=innerWidth*.25&&r.height>=innerHeight*.18&&!inMenu(p))return p;
      }
    }
    return null;
  }
  function fullNow(){
    if(document.fullscreenElement||document.webkitFullscreenElement)return true;
    // A fixed, nearly viewport-sized video player (not a preview or a small embedded video).
    return Array.from(document.querySelectorAll('video')).some(v=>{
      if(!displayed(v))return false;
      const r=box(v);
      return !v.paused&&r.width>=innerWidth*.9&&r.height>=innerHeight*.88&&r.top<=innerHeight*.08;
    });
  }
  function syncFull(){
    const next=fullNow();
    if(next!==full){full=next;document.documentElement.toggleAttribute(fullAttr,full);cache=null}
  }
  const mainTabs=['inicio','explorar','ao vivo','perfil'];
  const tabName=e=>[e.getAttribute('aria-label'),e.getAttribute('title'),e.textContent].map(norm).find(n=>mainTabs.includes(n));
  function setMenu(e,move){
    if(menu&&menu!==e){menu.removeAttribute(menuAttr);menu.removeAttribute(movedAttr)}
    menu=e;
    if(!menu)return;
    menu.setAttribute(menuAttr,'');
    if(move)menu.setAttribute(movedAttr,'');
  }
  function detectMenu(){
    if(!document.body||full)return;
    if(menu&&menu.isConnected&&menu.hasAttribute(movedAttr)&&displayed(menu))return;
    // The TV recording shows this exact four-button floating menu. The top
    // category filters are not this menu. Prefer the bottom menu irrespective
    // of the number of category controls or their HTML element types.
    const named=Array.from(document.querySelectorAll(SEL)).filter(e=>displayed(e)&&tabName(e));
    const nodes=new Set();
    for(const c of named)for(let p=c.parentElement,i=0;p&&p!==document.body&&i<8;p=p.parentElement,i++)nodes.add(p);
    let best=null,bestScore=-Infinity;
    for(const e of nodes){
      if(!displayed(e))continue;
      const r=box(e);
      if(r.top<innerHeight*.50||r.bottom<innerHeight*.75||r.height>innerHeight*.25||r.width<innerWidth*.28)continue;
      const controls=named.filter(c=>e.contains(c)), names=new Set(controls.map(tabName));
      if(!mainTabs.every(n=>names.has(n)))continue;
      const points=controls.map(c=>center(box(c)));
      if(Math.max(...points.map(c=>c.y))-Math.min(...points.map(c=>c.y))>innerHeight*.10)continue;
      let fixed=false;
      for(let p=e;p&&p!==document.body;p=p.parentElement){
        if(/fixed|sticky/.test(getComputedStyle(p).position)){fixed=true;break}
      }
      if(!fixed)continue;
      // Prefer the fixed wrapper itself over its nested flex row; avoid moving
      // its children out of a transformed React containing block.
      const score=(getComputedStyle(e).position==='fixed'?100:0)-r.height*.1-r.width*.001;
      if(score>bestScore){best=e;bestScore=score;}
    }
    if(best)setMenu(best,true);
    else if(menu&&!menu.isConnected)menu=null;
  }
  function hideBack(){
    // The physical Back key replaces exclusively controls with an unambiguous Back label.
    for(const e of document.querySelectorAll('button,a,[role=button],[role=link]')){
      const name=label(e), alt=norm(e.getAttribute('aria-label'));
      if(/^(voltar|back|go back|voltar para a tela anterior|voltar a tela anterior)$/.test(name)||/^(voltar|back|go back)$/.test(alt)){
        if(!e.hasAttribute(backAttr))e.setAttribute(backAttr,'');
      }
    }
  }
  function scan(){
    setup();
    if(dirty){dirty=false;detectMenu();hideBack()}
    syncFull();
  }
  function schedule(){
    if(framePending)return;
    framePending=true;
    requestAnimationFrame(()=>{framePending=false;scan()});
  }
  function setup(){
    if(setupDone||!document.documentElement)return;
    setupDone=true;
    const style=document.createElement('style');style.id='tv-remote-focus';
    style.textContent=`
      [${focusAttr}="true"]{outline:4px solid #fff!important;outline-offset:-4px!important;box-shadow:inset 0 0 0 7px #0969da!important;scroll-margin-block:12px!important}
      [${menuAttr}] button,[${menuAttr}] a{font-size:max(1em,15px)!important;white-space:nowrap}
      [${menuAttr}] nav{overflow-x:auto;scrollbar-width:none}
      input[${focusAttr}="true"],textarea[${focusAttr}="true"]{outline-offset:1px!important}
      [${movedAttr}]{position:fixed!important;top:4px!important;bottom:auto!important;left:50%!important;right:auto!important;transform:translateX(-50%)!important;translate:none!important;margin:0!important;width:min(58vw,820px)!important;max-width:58vw!important;}
      [${backAttr}]{display:none!important}
      html[${fullAttr}] [${menuAttr}]{visibility:hidden!important;pointer-events:none!important}
    `;
    document.documentElement.appendChild(style);
    new MutationObserver(()=>{cache=null;dirty=true;schedule()}).observe(document.documentElement,{subtree:true,childList:true});
    window.addEventListener('resize',()=>{dirty=true;schedule()});
    window.addEventListener('load',()=>{dirty=true;schedule()});
    let scans=0;const retry=setInterval(()=>{if(++scans>40||menu&&menu.isConnected){clearInterval(retry);return}dirty=true;schedule()},250);
    document.addEventListener('fullscreenchange',()=>{syncFull();schedule()});
    document.addEventListener('webkitfullscreenchange',()=>{syncFull();schedule()});
    document.addEventListener('play',schedule,true);document.addEventListener('pause',schedule,true);
    try{memory=JSON.parse(sessionStorage.getItem(storeKey)||'{}')||{}}catch(_){}
    route=routeKey();
    if(memory[route])restore(route);
  }
  function inMenu(e){return !!menu&&menu.isConnected&&!!e&&(e===menu||menu.contains(e))}
  function context(){
    scan();const rs=new Map(),ss=new Map(),ps=new Map(),w=innerWidth,h=innerHeight,modal=activeDialog();
    if(modal!==previousModal){if(modal){priorModalFocus=focused;previousModal=modal;}else{previousModal=null;clickUntil=Date.now()+350;if(priorModalFocus&&basic(priorModalFocus)){if(focused)focused.removeAttribute(focusAttr);focused=priorModalFocus;focused.setAttribute(focusAttr,"true")}priorModalFocus=null;}cache=null;}
    const r=e=>{if(!rs.has(e))rs.set(e,box(e));return rs.get(e)};
    const st=e=>{if(!ss.has(e))ss.set(e,getComputedStyle(e));return ss.get(e)};
    const enabled=e=>{if(!basic(e)||full&&inMenu(e)||modal&&!modal.contains(e))return false;const b=r(e),s=st(e);return b.width>=5&&b.height>=5&&s.display!=='none'&&s.visibility!=='hidden'&&+s.opacity>0.05};
    function parent(e,axis){
      let v=ps.get(e);if(!v){v={};ps.set(e,v)}if(v[axis])return v[axis];
      for(let p=e&&e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const s=st(p);if(axis==='y'&&/(auto|scroll)/.test(s.overflowY)&&p.scrollHeight>p.clientHeight+3)return v[axis]=p;
        if(axis==='x'&&/(auto|scroll)/.test(s.overflowX)&&p.scrollWidth>p.clientWidth+3)return v[axis]=p;
      }return v[axis]=ROOT();
    }
    function visible(e){
      if(!enabled(e))return null;
      const b=r(e);let left=Math.max(0,b.left),right=Math.min(w,b.right),top=Math.max(0,b.top),bottom=Math.min(h,b.bottom);
      if(!full&&!modal&&menu&&!inMenu(e)&&displayed(menu)){const mr=r(menu);if(mr.top<=h*.2&&b.left<mr.right&&b.right>mr.left)top=Math.max(top,mr.bottom)}
      for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const s=st(p),q=r(p);if(/(hidden|auto|scroll|clip)/.test(s.overflowX)){left=Math.max(left,q.left);right=Math.min(right,q.right)}
        if(/(hidden|auto|scroll|clip)/.test(s.overflowY)){top=Math.max(top,q.top);bottom=Math.min(bottom,q.bottom)}
      }
      return right-left>=5&&bottom-top>=5?{left,right,top,bottom}:null;
    }
    return {r,enabled,parent,visible,w,h,modal};
  }
  function candidates(c){
    const scope=c.modal||document,now=Date.now();
    if(!cache||cacheScope!==scope||now-cacheTime>700){cache=Array.from(scope.querySelectorAll(SEL));cacheScope=scope;cacheTime=now}
    return cache;
  }
  function score(a,b,dir){
    const p=center(a),q=center(b),dx=q.x-p.x,dy=q.y-p.y,vert=dir==='up'||dir==='down';
    const primary=vert?(dir==='up'?-dy:dy):(dir==='left'?-dx:dx),perp=vert?Math.abs(dx):Math.abs(dy);
    if(primary<5)return Infinity;
    const overlap=vert?Math.min(a.right,b.right)-Math.max(a.left,b.left):Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);
    // Prefer the same row/column over a diagonally adjacent pane.
    return primary+perp*(overlap>4?.3:3)+(overlap<=0?120:0);
  }
  function mark(e,c,reveal=true){
    if(!e||!e.isConnected)return false;
    if(focused&&focused!==e)focused.removeAttribute(focusAttr);
    focused=e;e.setAttribute(focusAttr,'true');
    if(inMenu(e))lastMenu=e;else if(!c.modal&&!full)lastContent=e;
    marking=true;
    if(!e.matches('button,a[href],input,textarea,select,summary,[tabindex],[contenteditable=true]'))e.setAttribute('tabindex','-1');
    if(reveal){
      try{e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'})}catch(_){e.scrollIntoView(false)}
      if(!inMenu(e)&&menu&&!full&&!c.modal){
        const r=box(e), bottom=box(menu).bottom;
        const m=box(menu);if(r.top<bottom+8&&r.bottom>0&&r.left<m.right&&r.right>m.left){const p=c.parent(e,'y');p.scrollTop-=bottom+8-r.top}
      }
    }
    try{e.focus({preventScroll:true})}catch(_){try{e.focus()}catch(__){}}
    marking=false;
    if(!restoring)queueSave();
    return true;
  }
  function current(c){
    if(c.enabled(focused))return focused;
    const a=document.activeElement;
    return a&&a!==document.body&&a!==document.documentElement&&a.matches(SEL)&&c.enabled(a)?a:null;
  }
  function first(c,reference){
    let best=null,cost=Infinity;
    for(const e of candidates(c)){
      if(!c.enabled(e)||inMenu(e))continue;const r=c.visible(e);if(!r)continue;
      const v=reference?Math.abs(center(r).x-center(reference).x)+r.top*.5:r.top*2+r.left;
      if(v<cost){cost=v;best=e}
    }
    return best?mark(best,c):false;
  }
  function menuFocus(c,from){
    if(full||c.modal||!menu)return false;
    if(c.enabled(lastMenu)&&inMenu(lastMenu)&&!from)return mark(lastMenu,c);
    const x=from?center(c.r(from)).x:c.w/2;let best=null,lowest=Infinity;
    for(const e of candidates(c)){if(!inMenu(e)||!c.enabled(e)||!c.visible(e))continue;
      const v=Math.abs(center(c.r(e)).x-x);if(v<lowest){best=e;lowest=v}}
    return best?mark(best,c):false;
  }
  function focusMenu(){
    cancelRestore();
    const c=context(),from=current(c);return menuFocus(c,inMenu(from)?null:from);
  }
  function scroll(dir,from,c){
    const vert=dir==='up'||dir==='down',axis=vert?'y':'x',sign=dir==='up'||dir==='left'?-1:1;
    // At a pane boundary, walk its scrollable ancestors before changing zones.
    let p=c.parent(from||document.body,axis);
    for(let i=0;p&&i<6;i++){
      const before=vert?p.scrollTop:p.scrollLeft,step=Math.max(55,Math.round((vert?p.clientHeight:p.clientWidth)*.55));
      if(vert)p.scrollTop=before+sign*step;else p.scrollLeft=before+sign*step;
      if(before!==(vert?p.scrollTop:p.scrollLeft)){queueSave();return true}
      if(p===ROOT())break;p=c.parent(p,axis);
    }return false;
  }
  function move(dir){
    if(!['up','down','left','right'].includes(dir))return false;
    cancelRestore();const c=context(),from=current(c);
    if(full&&(document.fullscreenElement||document.webkitFullscreenElement))return false;
    if(!from)return first(c)||menuFocus(c,null)||true;
    const a=c.r(from),vert=dir==='up'||dir==='down',axis=vert?'y':'x',container=c.parent(from,axis),zone=inMenu(from);
    if(zone){
      if(dir==='up')return true;
      if(dir==='down'){
        if(c.enabled(lastContent)&&!inMenu(lastContent)&&c.visible(lastContent))return mark(lastContent,c);
        return first(c,a)||true;
      }
      let best=null,lowest=Infinity;
      for(const e of candidates(c)){if(e===from||!inMenu(e)||!c.enabled(e)||e.contains(from)||from.contains(e))continue;
        const v=score(a,c.r(e),dir);if(v<lowest){lowest=v;best=e}}
      if(best)return mark(best,c);
      // Never scroll the page while the menu owns the remote.
      if(container!==ROOT())scroll(dir,from,c);return true;
    }
    let best=null,bestSame=null,lowest=Infinity,sameCost=Infinity;
    for(const e of candidates(c)){
      if(e===from||inMenu(e)||!basic(e)||e.contains(from)||from.contains(e))continue;
      const b=c.r(e),value=score(a,b,dir);
      if(!Number.isFinite(value)||Math.abs(center(b)[vert?'y':'x']-center(a)[vert?'y':'x'])>(vert?c.h:c.w)*1.5||!c.enabled(e))continue;
      const same=c.parent(e,axis)===container,vis=c.visible(e);
      if(!vert&&container!==ROOT()&&(!same||Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top)<5))continue;
      if(vert&&!same&&Math.min(a.right,b.right)-Math.max(a.left,b.left)<5)continue;
      if(!vis&&!same)continue;
      const cost=value+(!vis?25:0)+(vert&&!same?450:0);
      if(cost<lowest){lowest=cost;best=e}
      if(same&&cost<sameCost){sameCost=cost;bestSame=e}
    }
    if(vert&&bestSame)return mark(bestSame,c);
    if(vert&&scroll(dir,from,c))return true;
    if(best)return mark(best,c);
    if(!vert&&scroll(dir,from,c))return true;
    // The menu is reachable by Up only at the true upper edge; Menu is always explicit.
    if(dir==='up'&&!c.modal&&!full&&ROOT().scrollTop<=2&&container.scrollTop<=2)return menuFocus(c,from)||true;
    return true; // Never hand a boundary arrow to native WebView focus traversal.
  }
  function target(){
    cancelRestore();let c=context(),e=current(c);
    if(Date.now()<clickUntil)return null;
    if(!e){first(c)||menuFocus(c,null);return null;}
    let r=c.visible(e);if(!r){mark(e,c);c=context();r=c.visible(e)}if(!r)return null;
    const p=center(r),hit=document.elementFromPoint(p.x,p.y);
    if(!hit||!(e===hit||e.contains(hit)||hit.contains(e)))return null;
    queueSave(true);
    if((c.modal||inMenu(e)||label(e)==='continuar com acesso free')&&!editable(e)&&typeof e.click==='function'){
      if(c.modal)clickUntil=Date.now()+350;
      e.click();return {clicked:true};
    }
    return{x:p.x/c.w,y:p.y/c.h,editable:editable(e)};
  }
  function search(query){
    cancelRestore();if(typeof query!=='string'||!query.trim())return false;
    const c=context();let input=null;
    for(const e of candidates(c))if(c.enabled(e)&&c.visible(e)&&editable(e)&&/search|buscar|pesquis|canal/.test(norm([e.getAttribute('type'),e.getAttribute('placeholder'),e.getAttribute('aria-label'),e.name].join(' ')))){input=e;break}
    if(!input){const btn=candidates(c).find(e=>c.enabled(e)&&c.visible(e)&&/^(buscar|pesquisar|search)$/.test(label(e)));if(btn){btn.click();return 'opened'}return false}
    mark(input,c);
    if(input.tagName==='INPUT'||input.tagName==='TEXTAREA'){
      const proto=input.tagName==='INPUT'?HTMLInputElement.prototype:HTMLTextAreaElement.prototype;
      Object.getOwnPropertyDescriptor(proto,'value').set.call(input,query);
    }else input.textContent=query;
    input.dispatchEvent(new Event('input',{bubbles:true}));input.dispatchEvent(new Event('change',{bubbles:true}));
    input.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',code:'Enter',bubbles:true}));return true;
  }
  function tuneExact(query){
    setup();
    const norm=s=>String(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9]+/g,' ').trim();
    const name=norm(query);if(!name)return false;
    const c=context(),matches=[];
    for(const e of candidates(c)){
      if(!c.enabled(e)||!c.visible(e)||inMenu(e)||editable(e)||e.closest('nav,footer,form,[role=navigation],[role=tablist]'))continue;
      if(!e.matches('a[href],button,[role=button],[role=link],[onclick]'))continue;
      if(e.matches('a[href]')){
        try{const u=new URL(e.getAttribute('href'),location.href);if(u.origin!==location.origin)continue;}catch(_){continue;}
      }
      const labels=[e.getAttribute('aria-label'),e.getAttribute('title'),e.textContent].map(norm);
      if(!labels.includes(name))continue;
      // Do not treat overlapping parent/child candidates as independent choices.
      if(matches.some(x=>x.contains(e)))continue;
      for(let i=matches.length-1;i>=0;i--)if(e.contains(matches[i]))matches.splice(i,1);
      matches.push(e);
    }
    if(matches.length!==1)return false;
    const e=matches[0],v=c.visible(e),p=center(v),hit=document.elementFromPoint(p.x,p.y);
    if(!hit||!(e===hit||e.contains(hit)))return false;
    mark(e,c);queueSave(true);e.click();return true;
  }
  // Stable per-history-entry state. Store only local focus identity and scroll positions, not entered text.
  function routeKey(){const key=history.state&&history.state.key;return location.pathname+location.search+location.hash+(typeof key==='string'?'|'+key:'')}
  function path(e){let out=[];for(let p=e;p&&p!==document.body&&p.parentElement;p=p.parentElement){out.unshift(Array.prototype.indexOf.call(p.parentElement.children,p));if(out.length>35)return null}return out}
  function byPath(p){let e=document.body;for(const i of p||[]){e=e&&e.children[i];if(!e)return null}return e}
  function identity(e){if(!e||!e.isConnected)return null;return{id:e.id||'',label:label(e).slice(0,150),tag:e.tagName,path:path(e)}}
  function find(i,c){if(!i)return null;const valid=e=>c.enabled(e)&&!inMenu(e)&&e.tagName===i.tag&&(!i.label||label(e).slice(0,150)===i.label);
    if(i.id){const e=document.getElementById(i.id);if(valid(e))return e}
    const p=byPath(i.path);if(valid(p))return p;
    return i.label?candidates(c).find(valid)||null:null;
  }
  function remember(){
    if(restoring||!document.body||!route||route!==routeKey())return;
    const e=lastContent&&lastContent.isConnected?lastContent:null;
    const panes=[];if(e){for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){if(p.scrollTop||p.scrollLeft)panes.push({path:path(p),top:p.scrollTop,left:p.scrollLeft})}}
    memory[route]={focus:identity(e),top:ROOT().scrollTop,left:ROOT().scrollLeft,panes,time:Date.now()};
    const entries=Object.entries(memory).sort((a,b)=>b[1].time-a[1].time);memory=Object.fromEntries(entries.slice(0,30));
    try{sessionStorage.setItem(storeKey,JSON.stringify(memory))}catch(_){}
  }
  function queueSave(now=false){if(restoring)return;clearTimeout(saveTimer);if(now)remember();else saveTimer=setTimeout(remember,120)}
  function cancelRestore(){if(restoring){restoreId++;restoring=false}}
  function restore(key){
    const saved=memory[key];if(!saved)return;
    const token=++restoreId;restoring=true;
    function attempt(n){
      if(token!==restoreId)return;
      const c=context(),e=find(saved.focus,c);
      ROOT().scrollTop=saved.top;ROOT().scrollLeft=saved.left;
      for(const item of saved.panes||[]){const p=byPath(item.path);if(p){p.scrollTop=item.top;p.scrollLeft=item.left}}
      const fresh=context();
      if(e&&fresh.visible(e)){mark(e,fresh,false);restoring=false;return}
      if(n<10){setTimeout(()=>attempt(n+1),n<3?80:200);return}
      if(e)mark(e,c);restoring=false;
    }
    requestAnimationFrame(()=>attempt(0));
  }
  function changed(){
    const next=routeKey();if(next===route)return;
    clearTimeout(saveTimer);cancelRestore();route=next;
    if(focused)focused.removeAttribute(focusAttr);focused=lastContent=lastMenu=null;cache=null;dirty=true;schedule();
    if(memory[route])restore(route);
  }
  function back(){
    queueSave(true);
    const el=document.fullscreenElement||document.webkitFullscreenElement;
    if(el){const fn=document.exitFullscreen||document.webkitExitFullscreen;if(fn)fn.call(document);return true}
    const dialog=activeDialog();
    if(dialog){
      const close=Array.from(dialog.querySelectorAll(SEL)).find(e=>displayed(e)&&/^(fechar|close|cancelar|cancel)$/.test(label(e)));
      if(close){close.click();return true}
      const previous=dialog.querySelector('['+backAttr+']');if(previous){previous.click();return true}
      if(dialog.tagName==='DIALOG'&&typeof dialog.close==='function'){dialog.close();return true}
    }
    const prior=Array.from(document.querySelectorAll('['+backAttr+']')).find(e=>!e.closest('[hidden],[inert],[aria-hidden=true]')&&e.parentElement&&displayed(e.parentElement));
    if(prior){prior.click();return true}
    return false;
  }
  function clear(){if(focused)focused.removeAttribute(focusAttr);focused=lastContent=lastMenu=null;cache=null}
  document.addEventListener('pointerdown',()=>{pointerAt=Date.now();cancelRestore()},true);
  document.addEventListener('focusin',ev=>{
    if(marking||restoring||Date.now()<clickUntil)return;const e=ev.target;
    if(!e.matches||!e.matches(SEL)||!basic(e))return;
    const c=context();
    if(inMenu(e)&&focused&&!inMenu(focused)&&c.enabled(focused)&&!c.modal&&Date.now()-pointerAt>300){
      // SPA autofocus must not take the catalog's focus away.
      mark(focused,c,false);return;
    }
    mark(e,c,false);
  },true);
  document.addEventListener('scroll',()=>queueSave(),true);
  window.addEventListener('pagehide',()=>queueSave(true));
  window.addEventListener('popstate',changed);
  window.addEventListener('hashchange',changed);
  for(const name of ['pushState','replaceState']){
    const original=history[name];
    history[name]=function(){queueSave(true);const result=original.apply(this,arguments);changed();return result}
  }
  window.__tvRemote={move,target,focusMenu,search,tuneExact,back,clear,score};setup();schedule();
})();

