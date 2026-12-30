/* SeeYou remote adapter; works with the existing site controls, without adding a new toolbar. */
(function(){
  'use strict';
  if(window.__tvRemote||window.top!==window.self&&window.top)return;
  const SELECTOR='button,a[href],input:not([type=hidden]),select,textarea,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),[onclick],[contenteditable=true],video[controls]';
  let focused=null,lastContent=null,cache=null,cacheScope=null,setupDone=false,modalProbe=null,modalTime=0;
  let lastModal=null,preModal=null,clickUntil=0,route=typeof location!=='undefined'?location.pathname:'';
  const root=()=>document.scrollingElement||document.documentElement;
  const label=e=>String(e.getAttribute('aria-label')||e.getAttribute('title')||e.textContent||'').trim();
  const memo=new Map();
  const now=()=>Date.now();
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
    function group(e){
      if(groups.has(e))return groups.get(e);
      let out=null;
      for(let p=e;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const a=r(p),s=style(p);
        if(a.height<12||a.height>h*.42||a.width<w*.30)continue;
        const semantic=p.matches('nav,header,footer,[role=navigation],[role=tablist]')||
          /(?:bottom|footer|nav|tabbar|menu-inferior|header)/i.test([p.id,typeof p.className==='string'?p.className:''].join(' '));
        const fixed=s.position==='fixed'||s.position==='sticky';
        if((fixed||semantic)&&((a.top<h*.13&&a.bottom<h*.42)||(a.top>h*.56&&a.bottom>h*.77)))out=p;
      }
      groups.set(e,out);return out;
    }
    const edge=e=>{const g=group(e);return g?(r(g).top<h*.25?'top':'bottom'):null};
    function horizontalVisible(e){
      const a=r(e);let l=Math.max(0,a.left),right=Math.min(w,a.right);
      for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        if(/(hidden|auto|scroll|clip)/.test(style(p).overflowX)){
          const q=r(p);l=Math.max(l,q.left);right=Math.min(right,q.right);
        }
      }
      return right-l>=7;
    }
    return {r,enabled,parent,visible,group,edge,horizontalVisible,bottom:e=>edge(e)==='bottom',w,h};
  }
  function setup(){
    if(setupDone||!document.documentElement)return;
    setupDone=true;
    const s=document.createElement('style');s.id='tv-remote-focus';
    s.textContent='[data-firetv-focus=true]{outline:3px solid #e8f7ff!important;outline-offset:-3px!important;box-shadow:inset 0 0 0 2px #3b95ff!important} input[data-firetv-focus=true]{outline-offset:1px!important}html{scroll-behavior:auto!important}';
    document.documentElement.appendChild(s);
    new MutationObserver(()=>{cache=null;modalTime=0}).observe(document.documentElement,{subtree:true,childList:true});
  }
  function hit(e,c){
    const v=c.visible(e);if(!v)return null;
    const p=center(v);
    for(const q of [p,{x:(v.left+p.x)/2,y:p.y},{x:(v.right+p.x)/2,y:p.y},{x:p.x,y:(v.top+p.y)/2},{x:p.x,y:(v.bottom+p.y)/2}]){
      const h=document.elementFromPoint(q.x,q.y);
      if(h&&(h===e||e.contains(h)))return q;
    }
    return null;
  }
  function modal(c){
    if(modalTime&&now()-modalTime<250&&(!modalProbe||c.enabled(modalProbe)&&c.visible(modalProbe)))return modalProbe;
    modalTime=now();modalProbe=null;
    const selectors='[role=dialog],[role=alertdialog],[aria-modal=true],dialog[open]';
    const explicit=document.querySelector(selectors);
    if(explicit&&c.enabled(explicit)&&c.visible(explicit))return modalProbe=explicit;
    // Some site dialogs have no accessibility role. Recognize a visible confirmation
    // in a fixed overlay, never a similarly named ordinary catalog button.
    const buttons=document.querySelectorAll('button,[role=button]');
    for(const e of buttons){
      if(!/^(entendi|ok|fechar|atualizar|continuar|got it)$/i.test(label(e))||!c.enabled(e)||!hit(e,c))continue;
      for(let p=e.parentElement;p&&p!==document.body&&p!==document.documentElement;p=p.parentElement){
        const a=c.r(p),st=getComputedStyle(p);
        if(st.position==='fixed'&&a.width>=c.w*.25&&a.height>=c.h*.18&&!c.edge(p))return modalProbe=p;
      }
    }
    return null;
  }
  function candidates(c){
    const scope=(Object.prototype.hasOwnProperty.call(c,'modal')?c.modal:(c.modal=modal(c)))||document;
    if(!cache||scope!==cacheScope){cache=Array.from(scope.querySelectorAll(SELECTOR));cacheScope=scope;}
    return cache;
  }
  function sync(c){
    if(typeof location!=='undefined'&&route!==location.pathname){
      if(focused&&focused.isConnected&&!c.edge(focused)){
        memo.set(route,{label:label(focused),x:center(c.r(focused)).x,y:center(c.r(focused)).y});
        if(memo.size>18)memo.delete(memo.keys().next().value);
      }
      route=location.pathname;clear();
      const previous=memo.get(route);
      if(previous){
        const e=candidates(c).find(e=>c.enabled(e)&&!c.edge(e)&&label(e)===previous.label);
        if(e)mark(e,c);
      }
    }
    const m=Object.prototype.hasOwnProperty.call(c,'modal')?c.modal:(c.modal=modal(c));
    if(m!==lastModal){
      if(m){preModal=focused;lastModal=m;if(focused&&!m.contains(focused)){focused.removeAttribute('data-firetv-focus');focused=null;}}
      else if(lastModal){lastModal=null;clickUntil=now()+250;
        if(preModal&&c.enabled(preModal)&&hit(preModal,c))mark(preModal,c);else{focused=null;first(c);}
        preModal=null;
      }
      cache=null;
    }
    return m;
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
    c=c||context();
    if(focused&&focused!==e)focused.removeAttribute('data-firetv-focus');
    focused=e;e.setAttribute('data-firetv-focus','true');
    if(!c.edge(e)&&!lastModal)lastContent=e;
    if(!e.matches('button,a[href],input,textarea,select,[tabindex],[contenteditable=true]'))e.setAttribute('tabindex','-1');
    if(!c.edge(e)&&!lastModal){
      try{e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'})}catch(_){e.scrollIntoView(false)}
      // Keep content above/below a fixed navigation bar, not behind it.
      const fresh=context(),a=fresh.r(e),sc=fresh.parent(e,'y'),seen=new Set();
      const navs=document.querySelectorAll('header,nav,footer,[role=navigation],[class*=bottom-0],[class*=top-0]');
      for(const n of navs){
        const g=fresh.group(n);if(!g||seen.has(g))continue;seen.add(g);
        const b=fresh.r(g),edge=fresh.edge(n);
        if(edge==='bottom'&&a.bottom>b.top-8&&a.top<b.bottom)sc.scrollTop+=Math.max(0,a.bottom-b.top+8);
        if(edge==='top'&&a.top<b.bottom+8&&a.bottom>b.top)sc.scrollTop-=Math.max(0,b.bottom-a.top+8);
      }
    }
    try{e.focus({preventScroll:true})}catch(_){try{e.focus()}catch(__){}}
    return true;
  }
  function current(c){
    const scope=lastModal;
    const valid=e=>c.enabled(e)&&(!scope||scope.contains(e));
    // Our explicit focus is authoritative. A React re-render or modal closing
    // may move document.activeElement onto Home without a remote key.
    if(valid(focused))return focused;
    const active=document.activeElement;
    if(active&&active!==document.body&&active!==document.documentElement&&active.matches(SELECTOR)&&valid(active)&&hit(active,c))return active;
    return null;
  }
  function first(c){
    let best=null,d=Infinity;
    for(const e of candidates(c)){
      if(!c.enabled(e)||(!lastModal&&c.edge(e)))continue;
      const r=c.visible(e);if(!r||!hit(e,c))continue;
      const v=r.top*2+r.left;if(v<d){d=v;best=e}
    }
    return best?mark(best,c):focusBottom();
  }
  function navCandidates(c){return candidates(c).filter(e=>c.enabled(e)&&c.edge(e)&&hit(e,c));}
  function focusBottom(){
    setup();const c=context();if(lastModal||modal(c))return false;
    const items=navCandidates(c),from=current(c);if(!items.length)return false;
    let best=null,lowest=Infinity,x=from?center(c.r(from)).x:c.w/2;
    for(const e of items){const a=c.r(e),cost=Math.abs(center(a).x-x)+Math.abs(c.h-a.bottom)*.15;
      if(cost<lowest){best=e;lowest=cost}}
    return mark(best,c);
  }
  function scroll(dir,from,c){
    const vertical=dir==='up'||dir==='down',p=c.parent(from||document.activeElement||document.body,vertical?'y':'x'),sign=dir==='up'||dir==='left'?-1:1;
    const prev=vertical?p.scrollTop:p.scrollLeft,step=Math.max(70,Math.round((vertical?p.clientHeight:p.clientWidth)*.54));
    const max=vertical?p.scrollHeight-p.clientHeight:p.scrollWidth-p.clientWidth;
    const dest=Math.max(0,Math.min(max,prev+sign*step));
    if(vertical)p.scrollTop=dest;else p.scrollLeft=dest;
    return prev!==(vertical?p.scrollTop:p.scrollLeft);
  }
  function move(dir){
    setup();const c=context();sync(c);const from=current(c);
    if(!from){first(c);return true}
    const a=c.r(from),vertical=dir==='up'||dir==='down',axis=vertical?'y':'x',parent=c.parent(from,axis),group=c.group(from),edge=c.edge(from);
    if(group){
      if((edge==='bottom'&&dir==='down')||(edge==='top'&&dir==='up'))return true;
      if((edge==='bottom'&&dir==='up')||(edge==='top'&&dir==='down')){
        if(c.enabled(lastContent)&&!c.edge(lastContent)&&hit(lastContent,c))return mark(lastContent,c);
      }
      if(!vertical){
        let best=null,cost=Infinity;
        for(const e of navCandidates(c)){if(e===from||c.group(e)!==group||e.contains(from)||from.contains(e))continue;
          const b=c.r(e),overlap=Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);if(overlap<3)continue;
          const v=score(a,b,dir);if(v<cost){best=e;cost=v}}
        if(best)mark(best,c);return true;
      }
    }
    let best=null,lowest=Infinity,navBest=null,navScore=Infinity;
    const strictRow=!vertical&&parent!==root()&&!group;
    for(const e of candidates(c)){
      if(e===from||from.contains(e)||e.contains(from)||!isBasic(e))continue;
      const b=c.r(e),value=score(a,b,dir);if(!Number.isFinite(value))continue;
      if(Math.abs(center(b)[vertical?'y':'x']-center(a)[vertical?'y':'x'])>(vertical?c.h:c.w)*1.5)continue;
      if(!c.enabled(e))continue;
      const targetEdge=c.edge(e),vis=c.visible(e),same=c.parent(e,axis)===parent;
      if(targetEdge){if(!group&&!lastModal&&((dir==='down'&&targetEdge==='bottom')||(dir==='up'&&targetEdge==='top'))&&vis&&hit(e,c)&&value<navScore){navBest=e;navScore=value}continue;}
      if(strictRow&&(!same||Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top)<5))continue;
      if(vertical&&!c.horizontalVisible(e))continue;
      if(!vis&&!same&&!group)continue;
      let cost=value+(vertical&&!same&&!group?180:0)+(!vis?25:0);
      if(cost<lowest){lowest=cost;best=e}
    }
    if(best){mark(best,c);return true;}
    if(!group&&!lastModal&&scroll(dir,from,c))return true;
    if(navBest)mark(navBest,c);
    return true; // consume boundaries; never hand them to WebView native focus.
  }
  function target(){
    setup();let c=context();sync(c);
    if(now()<clickUntil)return null;
    let e=current(c);
    if(!e){first(c);return null;} // first OK only establishes safe focus.
    const p=hit(e,c);
    if(!p){mark(e,c);return null;}
    // Semantic buttons are activated in one atomic JS turn: no stale pixel
    // tap can reach the Home button after an overlay disappears.
    if((lastModal||c.edge(e))&&!editable(e)&&e.matches('button,a[href],[role=button],[role=link],[role=tab],[role=menuitem],[onclick]')&&typeof e.click==='function'){
      if(lastModal)clickUntil=now()+350;
      e.click();modalTime=0;return {clicked:true};
    }
    return {x:p.x/c.w,y:p.y/c.h,editable:editable(e)};
  }
  function search(query){
    setup();if(typeof query!=='string'||!query.trim())return false;
    const c=context(),n=s=>(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
    let input=null;
    for(const e of candidates(c))if(c.enabled(e)&&c.visible(e)&&editable(e)){
      const desc=n([e.getAttribute('type'),e.getAttribute('placeholder'),e.getAttribute('aria-label'),e.name].join(' '));
      if(/search|buscar|pesquis|canal/.test(desc)){input=e;break}
    }
    if(!input){
      const btn=candidates(c).find(e=>c.enabled(e)&&c.visible(e)&&/^(buscar|pesquisar|search)$/.test(n(label(e)).trim()));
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
    for(const e of candidates(c)){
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
    if(lastModal&&!lastModal.contains(e)||now()<clickUntil)return;
    if(focused&&focused!==e)focused.removeAttribute('data-firetv-focus');focused=e;e.setAttribute('data-firetv-focus','true');
    const c=context();if(!c.edge(e)&&!lastModal)lastContent=e;
  }},true);
  window.addEventListener('popstate',()=>{cache=null;});
  window.__tvRemote={move,target,focusBottom,search,tuneExact,clear,score};setup();
})();

