/* SeeYou remote adapter; works with the existing site controls, without adding a new toolbar. */
(function(){
  'use strict';
  if(window.__tvRemote)return;
  const SELECTOR='button,a[href],input:not([type=hidden]),select,textarea,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),[onclick],[contenteditable=true],video[controls]';
  let focused=null,lastContent=null,cache=null,cacheScope=null,cacheTime=0,setupDone=false;
  const viewport=()=>({w:window.innerWidth,h:window.innerHeight});
  const center=r=>({x:(r.left+r.right)/2,y:(r.top+r.bottom)/2});
  const rect=e=>e.getBoundingClientRect();
  const editable=e=>e.matches('input:not([type=button]):not([type=submit]),textarea,[contenteditable=true]');
  const isBasic=e=>e&&e.isConnected&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&!e.closest('[hidden],[inert],[aria-hidden=true]');
  function context(){
    const rects=new Map(), styles=new Map(), parents=new Map(), groups=new Map(), {w,h}=viewport();
    const r=e=>{if(!rects.has(e))rects.set(e,rect(e));return rects.get(e)};
    const style=e=>{if(!styles.has(e))styles.set(e,getComputedStyle(e));return styles.get(e)};
    function enabled(e){
      if(!isBasic(e))return false;
      const a=r(e);if(a.width<7||a.height<7)return false;
      const s=style(e);return s.display!=='none'&&s.visibility!=='hidden'&&Number(s.opacity)>0.05;
    }
    function parent(e,axis){
      const key=axis==='x'?0:1;let found=parents.get(e);if(!found){found=[];parents.set(e,found)}if(found[key])return found[key];
      for(let p=e&&e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const s=style(p);
        if(axis==='y'&&/(auto|scroll)/.test(s.overflowY)&&p.scrollHeight>p.clientHeight+4)return found[key]=p;
        if(axis==='x'&&/(auto|scroll)/.test(s.overflowX)&&p.scrollWidth>p.clientWidth+4)return found[key]=p;
      }
      return found[key]=document.scrollingElement||document.documentElement;
    }
    function visible(e){
      const a=r(e);let l=Math.max(0,a.left),t=Math.max(0,a.top),right=Math.min(w,a.right),b=Math.min(h,a.bottom);
      if(right-l<5||b-t<5)return null;
      for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const s=style(p),q=r(p);
        if(/(hidden|auto|scroll|clip)/.test(s.overflowX)){l=Math.max(l,q.left);right=Math.min(right,q.right)}
        if(/(hidden|auto|scroll|clip)/.test(s.overflowY)){t=Math.max(t,q.top);b=Math.min(b,q.bottom)}
        if(right-l<5||b-t<5)return null;
      }
      return {left:l,top:t,right,bottom:b};
    }
    function bottom(e){
      if(groups.has(e))return groups.get(e);
      let out=null;
      for(let p=e;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const a=r(p);
        if(a.height<12||a.height>h*.42||a.top<h*.56||a.bottom<h*.77||a.top>h)continue;
        const s=style(p), semantic=p.matches('nav,footer,[role=navigation],[role=tablist]')||
             /(?:bottom|footer|nav|tabbar|menu-inferior)/i.test([p.id,p.className&&typeof p.className==='string'?p.className:''].join(' '));
        const fixed=s.position==='fixed'||s.position==='sticky';
        if((semantic||fixed)&&a.width>w*.30)out=p;
      }
      groups.set(e,out);return out;
    }
    return {r,enabled,parent,visible,bottom,w,h};
  }
  function setup(){
    if(setupDone||!document.documentElement)return;
    setupDone=true;
    const s=document.createElement('style');s.id='tv-remote-focus';
    s.textContent='[data-firetv-focus=true]{outline:3px solid #e8f7ff!important;outline-offset:-3px!important;box-shadow:inset 0 0 0 2px #3b95ff!important} input[data-firetv-focus=true]{outline-offset:1px!important}';
    document.documentElement.appendChild(s);
    // Invalidate just the element list on structural changes. Geometry is sampled once per key, not every mutation.
    new MutationObserver(()=>{cache=null}).observe(document.documentElement,{subtree:true,childList:true});
  }
  function candidates(){
    const modal=document.querySelector('[role=dialog][aria-modal=true],[role=alertdialog][aria-modal=true],dialog[open]');
    const scope=modal||document,now=Date.now();
    if(!cache||scope!==cacheScope||now-cacheTime>800){cache=Array.from(scope.querySelectorAll(SELECTOR));cacheScope=scope;cacheTime=now}
    return cache.filter(e=>e.isConnected&&!e.disabled);
  }
  function score(a,b,dir){
    const p=center(a),q=center(b),dx=q.x-p.x,dy=q.y-p.y,vertical=dir==='up'||dir==='down';
    const primary=vertical?(dir==='up'?-dy:dy):(dir==='left'?-dx:dx),perp=vertical?Math.abs(dx):Math.abs(dy);
    if(primary<5)return Infinity;
    const overlap=vertical?Math.min(a.right,b.right)-Math.max(a.left,b.left):Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);
    return primary+perp*(overlap>5?.35:2.8)+(overlap<=0?100:0);
  }
  function mark(e,c){
    if(!e||!e.isConnected)return false;
    if(focused&&focused!==e)focused.removeAttribute('data-firetv-focus');
    focused=e; e.setAttribute('data-firetv-focus','true');
    if(!(c||context()).bottom(e))lastContent=e;
    if(!e.matches('button,a[href],input,textarea,select,[tabindex],[contenteditable=true]'))e.setAttribute('tabindex','-1');
    try{e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'})}catch(_){e.scrollIntoView(false)}
    try{e.focus({preventScroll:true})}catch(_){try{e.focus()}catch(__){}}
    return true;
  }
  function current(c){
    const active=document.activeElement;
    if(active&&active!==document.body&&active!==document.documentElement&&active.matches(SELECTOR)&&c.enabled(active))return active;
    return c.enabled(focused)?focused:null;
  }
  function first(c){
    let best=null,d=Infinity;for(const e of candidates()){
      if(!c.enabled(e)||c.bottom(e))continue;const r=c.visible(e);if(!r)continue;
      const v=r.top*2+r.left;if(v<d){d=v;best=e}
    }
    return best?mark(best,c):focusBottom();
  }
  function bottomCandidates(c){return candidates().filter(e=>c.enabled(e)&&c.bottom(e)&&c.visible(e));}
  function focusBottom(){
    setup();const c=context(),items=bottomCandidates(c),from=current(c);if(!items.length)return false;
    let best=null,lowest=Infinity,x=from?center(c.r(from)).x:c.w/2;
    for(const e of items){const a=c.r(e),score=Math.abs(center(a).x-x)+Math.abs(c.h-a.bottom)*.15;
      if(score<lowest){best=e;lowest=score}}
    return mark(best,c);
  }
  function scroll(dir,from,c){
    const vertical=dir==='up'||dir==='down',p=c.parent(from||document.activeElement||document.body,vertical?'y':'x'),sign=dir==='up'||dir==='left'?-1:1;
    const prev=vertical?p.scrollTop:p.scrollLeft,step=Math.max(70,Math.round((vertical?p.clientHeight:p.clientWidth)*.54));
    if(vertical)p.scrollTop+=sign*step;else p.scrollLeft+=sign*step;
    return prev!==(vertical?p.scrollTop:p.scrollLeft);
  }
  function move(dir){
    setup();const c=context(),from=current(c);if(!from)return !!first(c);
    const a=c.r(from),vertical=dir==='up'||dir==='down',axis=vertical?'y':'x',parent=c.parent(from,axis),group=c.bottom(from);
    if(group){
      if(dir==='down')return true;
      if(dir==='up'&&c.enabled(lastContent)&&c.visible(lastContent)&&!c.bottom(lastContent))return mark(lastContent,c);
      if(!vertical){
        let best=null,cost=Infinity;
        for(const e of bottomCandidates(c)){if(e===from||c.bottom(e)!==group||e.contains(from)||from.contains(e))continue;
          const b=c.r(e),overlap=Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);if(overlap<3)continue;
          const v=score(a,b,dir);if(v<cost){best=e;cost=v}}
        if(best)return mark(best,c);
        // Respect the ends of the bottom navigation rather than jumping to the catalog.
        if(c.parent(from,'x')!==(document.scrollingElement||document.documentElement))scroll(dir,from,c);return true;
      }
    }
    let best=null,lowest=Infinity,bottomBest=null,bottomScore=Infinity;
    for(const e of candidates()){
      if(e===from||from.contains(e)||e.contains(from)||!isBasic(e))continue;
      const b=c.r(e),value=score(a,b,dir);if(!Number.isFinite(value))continue;
      // Skip distant elements before style and ancestor checks (large lists).
      if(Math.abs(center(b)[vertical?'y':'x']-center(a)[vertical?'y':'x'])>(vertical?c.h:c.w)*1.3)continue;
      if(!c.enabled(e))continue;
      const targetGroup=c.bottom(e),vis=c.visible(e),same=c.parent(e,axis)===parent;
      if(group&&targetGroup)continue;
      if(targetGroup){if(dir==='down'&&vis&&value<bottomScore){bottomBest=e;bottomScore=value}continue;}
      if(!vis&&!same)continue;
      let cost=value+(vertical&&!same?320:0)+(!vis?45:0);if(cost<lowest){lowest=cost;best=e}
    }
    // When the current pane reaches its lower boundary, choose the site's original bottom bar.
    if(!group&&dir==='down'&&bottomBest&&(!best||(!c.visible(best)&&!scroll(dir,from,c))))return mark(bottomBest,c);
    if(best&&vertical&&!group&&c.parent(best,axis)!==parent&&scroll(dir,from,c))return true;
    if(best)return mark(best,c);
    if(scroll(dir,from,c))return true;
    return dir==='down'&&bottomBest?mark(bottomBest,c):!!group;
  }
  function target(){
    setup();let c=context(),e=current(c);if(!e){first(c);c=context();e=current(c)}if(!e)return null;
    let r=c.visible(e);if(!r){mark(e,c);c=context();r=c.visible(e)}if(!r)return null;
    const p=center(r);
    // Avoid clicking an overlay covering the focused button.
    const hit=document.elementFromPoint(p.x,p.y);
    if(hit&&!(e===hit||e.contains(hit)||hit.contains(e)))return null;
    return {x:p.x/c.w,y:p.y/c.h,editable:editable(e)};
  }
  function search(query){
    setup();if(typeof query!=='string'||!query.trim())return false;
    const c=context(),n=s=>(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
    let input=null;
    for(const e of candidates())if(c.enabled(e)&&c.visible(e)&&editable(e)){
      const desc=n([e.getAttribute('type'),e.getAttribute('placeholder'),e.getAttribute('aria-label'),e.name].join(' '));
      if(/search|buscar|pesquis|canal/.test(desc)){input=e;break}
    }
    if(!input){
      const btn=candidates().find(e=>c.enabled(e)&&c.visible(e)&&/^(buscar|pesquisar|search)$/.test(n(e.getAttribute('aria-label')||e.textContent).trim()));
      if(btn){btn.click();return 'opened'}
      return false;
    }
    mark(input,c);
    if(input.tagName==='INPUT'||input.tagName==='TEXTAREA'){
      const prototype=input.tagName==='INPUT'?HTMLInputElement.prototype:HTMLTextAreaElement.prototype;
      Object.getOwnPropertyDescriptor(prototype,'value').set.call(input,query);
    }else input.textContent=query;
    input.dispatchEvent(new Event('input',{bubbles:true}));
    input.dispatchEvent(new Event('change',{bubbles:true}));
    input.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',code:'Enter',bubbles:true}));
    return true;
  }
  function tuneExact(query){
    setup();
    const norm=s=>String(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9]+/g,' ').trim();
    const name=norm(query);if(!name)return false;
    const c=context(),matches=[];
    for(const e of candidates()){
      if(!c.enabled(e)||!c.visible(e)||c.bottom(e)||editable(e)||e.closest('nav,footer,form,[role=navigation],[role=tablist]'))continue;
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
    mark(e,c);e.click();return true;
  }
  function clear(){if(focused)focused.removeAttribute('data-firetv-focus');focused=null;lastContent=null;cache=null}
  document.addEventListener('focusin',ev=>{const e=ev.target;if(e.matches&&e.matches(SELECTOR)&&isBasic(e)){
    if(focused&&focused!==e)focused.removeAttribute('data-firetv-focus');focused=e;e.setAttribute('data-firetv-focus','true');
    const c=context();if(!c.bottom(e))lastContent=e;
  }},true);
  window.addEventListener('popstate',clear);
  window.__tvRemote={move,target,focusBottom,search,tuneExact,clear,score};setup();
})();

