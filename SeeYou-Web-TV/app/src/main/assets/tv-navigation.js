/* Spatial remote navigation for the live site, not a replacement UI. */
(function(){
  'use strict';
  if(window.__webTvRemote)return;
  window.__webTvRemote=true;
  const SELECT='button,a[href],input:not([type=hidden]),textarea,select,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),video[controls],iframe';
  const css='.webtv-focused{outline:3px solid #7df4ff!important;outline-offset:3px!important;scroll-margin-top:85px;scroll-margin-bottom:20px}html{scroll-behavior:auto!important}';
  // Keep enlarged navigation inside the available space on narrow TVs.
  const readability=`
    html[data-tv-cinema],html[data-tv-cinema] body{overflow:hidden!important}
    [data-tv-outer]{transform:none!important;filter:none!important;contain:none!important;perspective:none!important;overflow:visible!important;clip-path:none!important;will-change:auto!important;z-index:2147483646!important}
    [data-tv-screen]{position:fixed!important;inset:0!important;top:0!important;left:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;padding:0!important;margin:0!important;transform:none!important;aspect-ratio:auto!important;z-index:2147483647!important;background:black!important}
    [data-tv-screen] video,[data-tv-screen] iframe{width:100%!important;height:100%!important;max-height:none!important;object-fit:contain!important}
    h2.text-base{font-size:18px!important;line-height:1.25!important}
    p[class~="text-[15px]"]{font-size:17px!important;line-height:1.35!important}
    button .line-clamp-2[class~="text-[10px]"]{font-size:12px!important;line-height:1.2!important}
    button .text-sm.font-semibold,button .text-sm.font-medium{font-size:16px!important;line-height:1.25!important}
    button .block.text-xs,button .text-xs.truncate,button .text-xs.text-zinc-400{font-size:14px!important;line-height:1.25!important}
    body h3.text-sm,body h3.text-xs{font-size:16px!important;line-height:1.25!important}
    [data-tv-topbar] nav{min-width:0;overflow-x:auto;scrollbar-width:none;padding:6px;scroll-behavior:auto!important}
    [data-tv-topbar] nav::-webkit-scrollbar{display:none}
    [data-tv-topbar] nav button,[data-tv-topbar] .overflow-x-auto button{font-size:25px!important;line-height:1.16!important;padding-inline:7px!important;flex-shrink:0;white-space:nowrap;transition:none!important}
    [data-tv-topbar] nav button.webtv-focused{outline-offset:-3px!important}
    [data-tv-maintenance]{display:none!important}
    html[data-tv-live] .overflow-y-auto{scroll-behavior:auto!important;overflow-anchor:none;scroll-snap-type:none!important}
    html[data-tv-live] .overflow-y-auto .webtv-focused{outline-offset:-3px!important;background:#154364!important;color:white!important;box-shadow:inset 5px 0 #7df4ff!important}
    html[data-tv-live] .overflow-y-auto [role=button].group>.w-64,
    html[data-tv-live] .w-64.shrink-0.pb-2{width:22rem!important}
    html[data-tv-live] .overflow-y-auto [role=button].group .text-sm.font-semibold{font-size:25px!important;line-height:1.15!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[13px]"]{font-size:17px!important;line-height:1.18!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[11px]"],
    html[data-tv-live] .overflow-y-auto [role=button].group .text-xs,
    html[data-tv-live] .overflow-y-auto button .tabular-nums{font-size:15px!important;line-height:1.2!important}
    html[data-tv-live] .overflow-y-auto button.text-left.text-sm{font-size:18px!important;line-height:1.25!important;transition:none!important}
    html[data-tv-live] .overflow-y-auto [role=button].group{contain:layout style;content-visibility:auto;contain-intrinsic-size:auto 68px;scroll-margin:5px!important;outline-offset:-3px!important}

    html[data-tv-live] .overflow-y-auto .group,html[data-tv-live] .overflow-y-auto .group *{transition:none!important;backdrop-filter:none!important}
    html[data-tv-live] .overflow-y-auto [role=button].group .animate-pulse{animation:none!important}
    /* The page hides carousel scrollbars. Restore a real proportional thumb, including
       the document scrollbar; no extra controls, polling, or added bottom navigation. */
    html,body,body .scrollbar-hide,body .overflow-x-auto,body .overflow-y-auto,body .rail{
      scrollbar-width:thin!important;scrollbar-color:rgba(70,165,240,.70) rgba(70,165,240,.10)!important}
    html::-webkit-scrollbar,body::-webkit-scrollbar,body .scrollbar-hide::-webkit-scrollbar,
    body .overflow-x-auto::-webkit-scrollbar,body .overflow-y-auto::-webkit-scrollbar,body .rail::-webkit-scrollbar{
      display:block!important;width:7px!important;height:6px!important}
    html::-webkit-scrollbar-thumb,body::-webkit-scrollbar-thumb,body .scrollbar-hide::-webkit-scrollbar-thumb,
    body .overflow-x-auto::-webkit-scrollbar-thumb,body .overflow-y-auto::-webkit-scrollbar-thumb,body .rail::-webkit-scrollbar-thumb{
      background:rgba(70,165,240,.70)!important;border-radius:8px!important}
    html::-webkit-scrollbar-track,body::-webkit-scrollbar-track,body .scrollbar-hide::-webkit-scrollbar-track,
    body .overflow-x-auto::-webkit-scrollbar-track,body .overflow-y-auto::-webkit-scrollbar-track,body .rail::-webkit-scrollbar-track{
      background:rgba(70,165,240,.10)!important}
  `;
  let focused=null, cache=null, lastMove=0, observer=null, initial=false, consumedEnter=false;
  const doc=()=>document.documentElement;
  function viewport(){
    if(window.top!==window||!/Android/.test(navigator.userAgent))return;
    const metas=Array.from(document.querySelectorAll('meta[name="viewport"]'));
    if(metas.length&&screen.width<1280){
      const width=1280, scale=Math.min(1,screen.width/width);
      const value='width='+width+', initial-scale='+scale+', viewport-fit=cover';
      for(const meta of metas)if(meta.content!==value)meta.content=value;
    }
  }
  function install(){
    if(!doc())return;
    viewport();
    if(!document.getElementById('__webtv_style')){
      const style=document.createElement('style');style.id='__webtv_style';style.textContent=css+(window.top===window?readability:'');(document.head||doc()).appendChild(style);
    }
    syncLive();
    if(document.body){dismissMaintenance(document.body);details(document.body);}
    if(observer)return;
    observer=new MutationObserver(records=>{
      syncLive();
      if(screenNode&&!screenNode.isConnected)leaveCinema();
      if(armedUntil>Date.now()&&!screenNode&&records.some(r=>r.type==='childList'||r.attributeName==='src'))queuePlayer();
      if(dialogNodes&&records.some(r=>r.attributeName==='role'||r.attributeName==='aria-modal'||r.attributeName==='open'||
        (r.type==='childList'&&Array.from(r.addedNodes).some(n=>n.nodeType===1&&(n.matches(dialogSelector)||n.querySelector(dialogSelector))))))dialogNodes=null;
      observePanels(records);
      // Dynamic catalog contents change the candidate set. Style animations and focus classes don't.
      if(cache&&records.some(r=>r.type==='childList'||r.attributeName==='disabled'||r.attributeName==='hidden'||r.attributeName==='aria-hidden'))cache=null;
      if(!initial&&document.body){const choice=first();if(choice){initial=true;focus(choice);}}
      if(focused&&!focused.isConnected){focused=null;}
      if(records.some(r=>r.type==='childList'&&Array.from(r.addedNodes).some(n=>n.nodeName==='META')))viewport();
    });
    observer.observe(doc(),{subtree:true,childList:true,attributes:true,attributeFilter:['disabled','hidden','aria-hidden','open','role','aria-modal','src']});
  }
  function syncLive(){
    if(window.top!==window||!doc())return;
    const livePath=/^[/]?(?:live(?:-tv)?|ao-vivo|canais)(?:[//?]|$)/i;
    const on=livePath.test(location.pathname)||livePath.test(location.hash.slice(1));
    if(on!==doc().hasAttribute('data-tv-live')){
      cache=null;
      if(on){armedUntil=0;doc().setAttribute('data-tv-live','');}else{doc().removeAttribute('data-tv-live');noticePending=false;channel=category=null;}
    }
  }
  addEventListener('popstate',syncLive);
  addEventListener('hashchange',syncLive);
  function rect(e){const r=e.getBoundingClientRect();return r.width>=8&&r.height>=8?r:null;}
  function valid(e){
    if(!e||!e.isConnected||e.disabled||e.getAttribute('aria-disabled')==='true'||e.closest('[inert],[hidden],[aria-hidden="true"]'))return false;
    const r=rect(e);if(!r)return false;
    const st=getComputedStyle(e);return st.visibility!=='hidden'&&st.display!=='none'&&st.pointerEvents!=='none';
  }
  function visible(e){
    const r=rect(e);if(!r||r.bottom<0||r.top>innerHeight||r.right<0||r.left>innerWidth)return false;
    const x=Math.max(1,Math.min(innerWidth-1,(Math.max(0,r.left)+Math.min(innerWidth,r.right))/2));
    const y=Math.max(1,Math.min(innerHeight-1,(Math.max(0,r.top)+Math.min(innerHeight,r.bottom))/2));
    const hit=document.elementFromPoint(x,y);
    // Exclude clipped offscreen carousel items and cards behind modal/header overlays.
    return !!hit&&(e===hit||e.contains(hit)||hit.contains(e));
  }
  const dialogSelector='dialog[open],[role="dialog"],[aria-modal="true"]';
  let dialogNodes=null;
  function modal(){
    if(!dialogNodes)dialogNodes=Array.from(document.querySelectorAll(dialogSelector));
    return dialogNodes.slice().reverse().find(e=>rect(e)&&visible(e))||null;
  }
  // Probe visible rows only. A guide can contain thousands of offscreen controls.
  function liveTargets(){
    const found=new Set();
    for(const e of document.querySelectorAll('header button,nav button,[role=banner] a'))found.add(e);
    const boxes=document.querySelectorAll('.overflow-y-auto,[role=grid],[role=listbox]');
    function probe(x,y){
      const hit=document.elementFromPoint(x,y);
      if(!hit)return;
      const control=hit.closest(SELECT);
      if(control)found.add(control);
      const r=hit.closest(guideKind);
      if(r)found.add(r);
    }
    for(const box of boxes){
      const b=box.getBoundingClientRect(),l=Math.max(0,b.left),r=Math.min(innerWidth,b.right);
      if(r<=l)continue;
      for(let y=Math.max(0,b.top)+6;y<Math.min(innerHeight,b.bottom);y+=48){
        probe(l+8,y);probe((l+r)/2,y);probe(r-8,y);
      }
    }
    return found.size&&boxes.length?Array.from(found):null;
  }
  function candidates(scope){
    if(!scope&&doc().hasAttribute('data-tv-live')){
      const list=liveTargets();if(list)return list;
    }
    if(scope)return Array.from(scope.querySelectorAll(SELECT)).slice(0,1800);
    if(!cache)cache=Array.from(document.querySelectorAll(SELECT)).slice(0,3500);
    return cache;
  }
  function first(){
    const scope=modal();let nodes=candidates(scope);
    // Choose the actual upper menu, no added menu or toolbar.
    if(!scope){const nav=document.querySelector('header nav, [role=banner] nav');if(nav){const n=Array.from(nav.querySelectorAll(SELECT)).find(e=>valid(e)&&visible(e));if(n)return n;}}
    return nodes.find(e=>valid(e)&&visible(e))||null;
  }
  function focus(e){
    if(!e||!valid(e))return false;
    if(focused&&focused!==e)focused.classList.remove('webtv-focused');
    if(e.tabIndex<0&&!e.matches('button,a[href],input,textarea,select,iframe,video'))e.tabIndex=0;
    try{e.focus({preventScroll:true});}catch(_){e.focus();}
    e.classList.add('webtv-focused');focused=e;
    try{e.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});}catch(_){e.scrollIntoView(false);}
    return true;
  }
  function xScroller(e){
    for(let p=e.parentElement;p&&p!==document.body;p=p.parentElement){
      if(p.scrollWidth>p.clientWidth+8){const o=getComputedStyle(p).overflowX;if(/auto|scroll/.test(o))return p;}
    }
    return null;
  }
  function active(){
    const e=document.activeElement;
    return e&&e!==document.body&&e!==doc()&&valid(e)?e:focused&&valid(focused)?focused:null;
  }
  function textInput(e){return !!e&&(e.isContentEditable||e.matches('textarea,select,input:not([type=button]):not([type=submit]):not([type=checkbox]):not([type=radio])'));}
  // On a long press keep at most one pending move, even if WebView queues key events.
  let heldSince=0,heldDir='',lastGuide=0,pending=0;
  const guideKind='[role=button].group,[role=row],[role=option],button.text-left';
  const channels='[role=button].group,[role=row],[role=option]';
  const column='.overflow-y-auto,[role=grid],[role=listbox]';
  const labelOf=e=>(e.textContent||'').trim().replace(/\s+/g,' ');
  const isWatch=e=>[labelOf(e),e.title,e.getAttribute('aria-label')].some(t=>/^(?:assistir(?: agora| ao filme| (?:ao )?epis[oó]dio(?: \d+)?| ep\.?\s*\d+| t\d+\s*e\d+)?|continuar assistindo)(?:\s*\((?:dublado|legendado|hd|fhd|4k)\))?$/i.test((t||'').trim()));
  let category=null,channel=null,watchButton=null,noticePending=false;
  const acknowledged=new WeakSet();
  let restoreFrame=0;
  function dismissMaintenance(root){
    if(!root||!doc().hasAttribute('data-tv-live'))return;
    const buttons=root.matches('button')?[root]:root.querySelectorAll('button');
    for(const b of buttons){
      if(acknowledged.has(b)||b.disabled||!/^(entendi|ok|fechar)$/i.test(labelOf(b)||b.getAttribute('aria-label')||''))continue;
      const panel=b.closest('[role=dialog],[role=alertdialog],dialog,.fixed.inset-0');
      if(!panel||!Array.from(panel.querySelectorAll('h1,h2,h3,h4,h5,h6,[role=heading],p,span,div,strong')).some(n=>
         n.childElementCount<3&&/^canais em manutenção$/i.test(labelOf(n))))continue;
      acknowledged.add(b);
      // React's dismiss action releases scroll locks and any focus trap.
      panel.setAttribute('data-tv-maintenance','');
      noticePending=true;
      b.click();
      requestAnimationFrame(()=>{
        if(panel.isConnected)panel.removeAttribute('data-tv-maintenance');
        restoreGuide();
      });
    }
  }
  function restoreGuide(){
    if(!noticePending||!doc().hasAttribute('data-tv-live')||modal())return;
    const firstRow=document.querySelector('.overflow-y-auto [role=button].group');
    if(!firstRow)return;
    noticePending=false;
    const activeEl=document.activeElement;
    if(!activeEl||activeEl===document.body||activeEl===doc())focus(firstRow);
  }
  function details(root){
    if(!root||screenNode||doc().hasAttribute('data-tv-live'))return;
    const dialog=root.closest(dialogSelector)||root.querySelector(dialogSelector);
    if(!dialog||dialog.contains(document.activeElement)&&document.activeElement!==dialog)return;
    const actions=Array.from(dialog.querySelectorAll('button,[role=button],a')).filter(b=>isWatch(b)&&valid(b));
    const watch=actions.find(b=>/^assistir( agora)?$/i.test(labelOf(b)))||actions[0];
    if(!watch||watch===watchButton)return;
    watchButton=watch;
    requestAnimationFrame(()=>{
      if(!screenNode&&watch.isConnected&&valid(watch)&&(!dialog.contains(document.activeElement)||document.activeElement===dialog))focus(watch);
    });
  }
  function observePanels(records){
    for(const r of records){
      if(r.type!=='childList')continue;
      for(const node of r.addedNodes){
        if(node.nodeType!==1&&node.nodeType!==3)continue;
        const el=node.nodeType===1?node:node.parentElement;
        if(!el)continue;
        if(doc().hasAttribute('data-tv-live')){
          if(el.closest('.overflow-y-auto')&&!el.closest('.fixed.inset-0,[role=dialog]'))continue;
          const panel=el.closest('.fixed.inset-0,[role=dialog],[role=alertdialog],dialog');
          if(panel||el.querySelector('.fixed.inset-0,[role=dialog],[role=alertdialog],dialog'))dismissMaintenance(panel||el);
        }else if(!watchButton||!watchButton.isConnected)details(el);
      }
    }
    if(noticePending&&!restoreFrame)restoreFrame=requestAnimationFrame(()=>{restoreFrame=0;restoreGuide();});
  }
  function rememberRow(e){
    if(!doc().hasAttribute('data-tv-live')||!e.closest(column))return;
    const ch=e.closest(channels);
    if(ch)channel=ch;
    else if(e.matches('button.text-left'))category=e;
  }
  function switchColumn(toChannels){
    let saved=toChannels?channel:category;
    if(!saved||!valid(saved)){
      const selector=toChannels?'.overflow-y-auto [role=button].group,[role=grid] [role=row]':'.overflow-y-auto button.text-left';
      saved=document.querySelector(selector);
    }
    if(saved)focus(saved);
    return true;
  }
  function liveButton(){
    return Array.from(document.querySelectorAll('nav button,[data-tv-topbar] button,header button')).find(b=>/^ao vivo$/i.test(labelOf(b)));
  }
  function stopRepeat(){
    if(pending)cancelAnimationFrame(pending);
    pending=0;heldDir='';
  }
  function guideStep(a,dir,repeat){
    if(!a||textInput(a)||screenNode)return false;
    if(!doc().hasAttribute('data-tv-live')){
      // Unknown routes need both a channel row and a guide column, never a catalog card alone.
      const candidate=a.closest('.overflow-y-auto [role=button].group');
      if(!candidate||!candidate.closest('.overflow-y-auto').querySelector('[role=button].group ~ [role=button].group')||!liveButton())return false;
    }
    const row=a.closest('[role=button].group,[role=row],[role=option]')||a.closest('button.text-left');
    const box=row&&row.parentElement&&row.parentElement.closest('.overflow-y-auto,[role=grid],[role=listbox]');
    if(modal())return false;
    if(!box){
      if(dir==='down'&&a===liveButton())return switchColumn(true);
      return false;
    }
    const isChannel=row.matches(channels);
    if(dir==='left'||dir==='right'){
      if(repeat)return true;
      if(dir==='left'&&isChannel)return switchColumn(false);
      if(dir==='right'&&!isChannel)return switchColumn(true);
      if(dir==='right'&&isChannel){
        const watch=Array.from(document.querySelectorAll('button:not(.text-left)')).find(e=>!e.closest(column)&&isWatch(e)&&valid(e)&&visible(e));
        if(watch)focus(watch);
      }
      return true;
    }
    const now=performance.now();
    if(!repeat||dir!==heldDir){heldSince=now;heldDir=dir;}
    const kind=row.matches('[role=button].group')?'[role=button].group':row.matches('[role=row]')?'[role=row]':row.matches('[role=option]')?'[role=option]':'button.text-left';
    let item=row;
    while(item.parentElement!==box&&item.parentElement.childElementCount===1)item=item.parentElement;
    const prop=dir==='up'?'previousElementSibling':'nextElementSibling';
    if(!item[prop]&&dir==='up'&&!repeat){
      const top=liveButton();if(top)return focus(top);
      return false;
    }
    if(repeat&&(pending||now-lastGuide<90))return true;
    function step(){
      pending=0;
      if(!a.isConnected||document.activeElement!==a||modal()||!box.contains(row))return;
      lastGuide=performance.now();
      const count=1;
      let target=row;
      for(let it=item[prop],seen=0,moved=0;it&&seen<32&&moved<count;it=it[prop],seen++){
        const n=it.matches(kind)?it:it.querySelector(kind);
        if(!n)continue;
        if(!n.matches(kind)||n.disabled||n.hidden||n.getAttribute('aria-disabled')==='true'||
           n.getAttribute('aria-hidden')==='true'||!n.getClientRects().length)continue;
        if(getComputedStyle(n).visibility==='hidden')continue;
        target=n;moved++;
      }
      if(target===row)return;
      const bounds=box.getBoundingClientRect(),r=target.getBoundingClientRect();
      const bottom=Math.min(innerHeight,bounds.bottom),top=Math.max(0,bounds.top);
      const delta=r.bottom>bottom?Math.ceil(r.bottom-bottom):r.top<top?Math.floor(r.top-top):0;
      if(delta)box.scrollTop+=delta;
      if(target.tabIndex<0)target.tabIndex=0;
      target.focus({preventScroll:true});
    }
    if(repeat)pending=requestAnimationFrame(step);else step();
    return true;
  }
  addEventListener('blur',stopRepeat);
  function move(direction){
    const scope=screenNode||modal();let a=active();
    if(!a||(scope&&!scope.contains(a))||!visible(a)||!rect(a)){
      if(screenNode)return focus(candidates(screenNode).find(e=>valid(e)&&visible(e)));
      return focus(first());
    }
    // The live guide and its category column consist of sibling rows.
    if(!scope&&doc().hasAttribute('data-tv-live')&&(direction==='up'||direction==='down')&&a.parentElement&&a.parentElement.classList.contains('overflow-y-auto')){
      const kind=a.matches('[role=button].group')?'[role=button].group':'button.text-left';
      if(a.matches(kind)){
        const next=direction==='up'?a.previousElementSibling:a.nextElementSibling;
        if(next&&next.matches(kind)&&valid(next))return focus(next);
      }
    }
    const ar=rect(a),ax=(ar.left+ar.right)/2,ay=(ar.top+ar.bottom)/2;
    const horizontal=direction==='left'||direction==='right',sign=(direction==='left'||direction==='up')?-1:1;
    const row=horizontal?xScroller(a):null;
    let best=null, score=Infinity;
    // Horizontal carousel edges: consider clipped neighbors only within that same scroller.
    const all=row&&row.childElementCount<90?candidates(row):candidates(scope);
    for(const e of all){
      if(e===a||!e.isConnected||e.contains(a)||a.contains(e))continue;
      const b=rect(e);if(!b)continue;
      const dx=(b.left+b.right)/2-ax,dy=(b.top+b.bottom)/2-ay;
      const main=(horizontal?dx:dy)*sign,secondary=Math.abs(horizontal?dy:dx);
      if(main<5||!row&&(b.bottom<0||b.top>innerHeight||b.right<0||b.left>innerWidth))continue;
      if(row&&secondary>(ar.height+b.height)*0.55)continue;

      const overlaps=horizontal?Math.min(ar.bottom,b.bottom)>Math.max(ar.top,b.top):Math.min(ar.right,b.right)>Math.max(ar.left,b.left);
      const cost=main+secondary*(overlaps?1.6:4.5)+(overlaps?0:80);
      if(cost<score&&valid(e)&&(row||visible(e))){score=cost;best=e;}
    }
    if(best)return focus(best);
    if(horizontal&&row){row.scrollBy({left:sign*Math.max(120,row.clientWidth*.65),behavior:'instant'});return true;}
    // Scroll a page by a modest amount, maintaining a usable focus after the new items arrive.
    if(!horizontal){
      let scroller=a.parentElement;
      while(scroller&&scroller!==document.body&&!(scroller.scrollHeight>scroller.clientHeight+10&&/auto|scroll/.test(getComputedStyle(scroller).overflowY)))scroller=scroller.parentElement;
      const target=scroller&&scroller!==document.body?scroller:window;
      const prior=target===window?scrollY:target.scrollTop;
      target.scrollBy({top:sign*innerHeight*.42,behavior:'instant'});
      const after=target===window?scrollY:target.scrollTop;
      if(prior!==after){
        requestAnimationFrame(()=>{if(!visible(a)){const items=candidates(modal()).filter(e=>valid(e)&&visible(e));const bodyItems=items.filter(e=>!e.closest('header, [role=banner]'));const list=bodyItems.length?bodyItems:items;focus(sign>0?list[0]:list[list.length-1]);}});
        return true;
      }
    }
    return false;
  }
  document.addEventListener('focusin',e=>{
    rememberRow(e.target);
    if(focused&&focused!==e.target)focused.classList.remove('webtv-focused');
    if(e.target.matches&&e.target.matches(SELECT)){focused=e.target;e.target.classList.add('webtv-focused');}
  },true);
  document.addEventListener('keydown',ev=>{
    if(ev.defaultPrevented)return;
    const direction={ArrowLeft:'left',ArrowRight:'right',ArrowUp:'up',ArrowDown:'down'}[ev.key];
    if(!ev.repeat||heldDir!==direction)stopRepeat();
    if(direction&&!document.fullscreenElement&&
       guideStep(document.activeElement,direction,ev.repeat)){
      ev.preventDefault();ev.stopImmediatePropagation();return;
    }
    let a=active();
    if(direction){
      if(textInput(a)&&(direction==='left'||direction==='right'||a.matches('textarea,select')||a.getAttribute('role')==='combobox'))return;
      if(a&&a.matches('video,iframe')&&!screenNode||document.fullscreenElement)return;
      ev.preventDefault();ev.stopImmediatePropagation();

      const now=performance.now();if(ev.repeat&&now-lastMove<75)return;lastMove=now;move(direction);return;
    }
    if(ev.key==='Enter'||ev.key==='Select'){
      if(!a){ev.preventDefault();consumedEnter=true;focus(first());return;}
      // Some Fire OS WebViews report D-pad OK as Enter without generating a DOM click.
      // Activate semantic controls once for the genuine key event and prevent duplicate native activation.
      if(!textInput(a)&&!a.matches('video,iframe')&&a.matches('button,a[href],input,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]')){
        ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;
        if(!ev.repeat){
          if(doc().hasAttribute('data-tv-live')&&a.matches('button.text-left')&&a.closest(column)){
            channel=null;category=a;
            const old=document.querySelector('.overflow-y-auto [role=button].group');
            if(old)old.closest(column).scrollTop=0;
          }
          a.click();
        }
      }
    }
  },true);
  document.addEventListener('keyup',ev=>{
    if(ev.key==='ArrowUp'||ev.key==='ArrowDown')stopRepeat();
    if((ev.key==='Enter'||ev.key==='Select')&&consumedEnter){ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=false;}
  },true);
  window.__webtvBack=function(){
    if(document.fullscreenElement){document.exitFullscreen().catch(()=>{});return true;}
    armedUntil=0;
    if(screenNode){leaveCinema();return true;}
    const m=modal();if(!m)return false;
    const close=Array.from(m.querySelectorAll('button,[role=button]')).find(e=>valid(e)&&/^(fechar|close|cancelar|cancel|voltar|×|✕)$/i.test((e.getAttribute('aria-label')||e.getAttribute('title')||e.textContent||'').trim()));
    if(close){close.click();return true;}
    return false;
  };
  window.__webtvMediaPlaying=function(){
    if(document.fullscreenElement)return true;
    if(Array.from(document.querySelectorAll('video,audio')).some(v=>!v.paused&&!v.ended))return true;
    return Array.from(document.querySelectorAll('iframe')).some(e=>{const r=rect(e);return r&&r.width>220&&r.height>120&&visible(e);});
  };
  window.__webtvPlayPause=function(){
    const v=Array.from(document.querySelectorAll('video,audio')).find(v=>visible(v));
    if(v){if(v.paused)v.play().catch(()=>{});else v.pause();return true;}return false;
  };
  // Keep the original player and its controls mounted, even for cross-origin frames.
  let screenNode=null,originalFocus=null,outer=[],armedUntil=0,queued=false,previousFrame=null,previousSrc='';
  function leaveCinema(){
    clearTimeout(retryTimer);retryTimer=0;
    armedUntil=0;
    if(!screenNode)return;
    screenNode.removeAttribute('data-tv-screen');
    outer.forEach(e=>e.removeAttribute('data-tv-outer'));outer=[];
    doc().removeAttribute('data-tv-cinema');screenNode=null;
    if(originalFocus&&originalFocus.isConnected)originalFocus.focus({preventScroll:true});
    originalFocus=null;
  }
  let retryTimer=0,retryDelay=200;
  function retryPlayer(){
    if(retryTimer||screenNode||Date.now()>=armedUntil)return;
    retryTimer=setTimeout(()=>{retryTimer=0;queuePlayer();},retryDelay);
    retryDelay=Math.min(2000,retryDelay*2);
  }
  function shortPreview(v){
    return v.tagName==='VIDEO'&&Number.isFinite(v.duration)&&v.duration>0&&v.duration<15;
  }
  function playerVisible(e){
    if(visible(e))return true;
    // Accept a sibling control only inside this player's own wrapper.
    const wrap=e.closest('[data-player],[data-media-player],.video-js,.plyr,.jwplayer,.shaka-video-container');
    const r=wrap&&rect(e);
    return !!r&&wrap.contains(document.elementFromPoint((r.left+r.right)/2,(r.top+r.bottom)/2));
  }
  function playerFrame(){
    let best=null,area=0;
    for(const e of document.querySelectorAll('iframe')){
      if(!valid(e)||!playerVisible(e)||((!e.src||e.src==='about:blank')&&!(e.hasAttribute('srcdoc')&&e.closest('[data-player],[data-media-player]')))||e.closest('aside,[data-ad-slot],[data-ad-unit]'))continue;
      const r=rect(e);
      if(r.width>=300&&r.height>=155&&r.width*r.height>area){area=r.width*r.height;best=e;}
    }
    return best;
  }
  function cinema(media,manual){
    if(!media||screenNode||document.fullscreenElement||!media.isConnected)return false;
    if(!manual&&(shortPreview(media)||Date.now()>armedUntil||doc().hasAttribute('data-tv-live')))return false;
    const dialog=modal();
    if(!manual&&dialog&&(!dialog.contains(media)||Array.from(dialog.querySelectorAll('button')).some(b=>isWatch(b)&&valid(b)&&visible(b))))return false;
    const wrap=media.closest('[data-player],.video-js,.plyr,.jwplayer,.artplayer-app,.vds-player,.shaka-video-container,.aspect-video,[data-media-player]');
    const parent=media.parentElement;
    const container=wrap||(parent&&parent!==document.body&&parent.querySelector('button,[role=slider]')&&parent.clientHeight<=media.clientHeight+90?parent:media);
    if(container===document.body||container===doc())return false;
    originalFocus=document.activeElement;
    clearTimeout(retryTimer);retryTimer=0;
    screenNode=container;armedUntil=0;
    for(let p=container.parentElement;p&&p!==doc();p=p.parentElement){p.setAttribute('data-tv-outer','');outer.push(p);}
    doc().setAttribute('data-tv-cinema','');container.setAttribute('data-tv-screen','');
    if(media.tagName==='VIDEO'&&container===media)media.controls=true;
    media.focus({preventScroll:true});
    return true;
  }
  function queuePlayer(){
    if(queued||Date.now()>armedUntil||doc().hasAttribute('data-tv-live'))return;
    queued=true;
    requestAnimationFrame(()=>{
      queued=false;if(screenNode||Date.now()>armedUntil)return;
      const v=Array.from(document.querySelectorAll('video')).find(e=>!e.paused&&!e.ended&&!(e.muted&&e.autoplay)&&!shortPreview(e)&&valid(e)&&playerVisible(e)&&e.clientWidth>=250);
      if(v){if(!cinema(v,false))retryPlayer();return;}
      const f=playerFrame();
      if(f&&(f!==previousFrame||f.src!==previousSrc||f.closest('[data-player],[data-media-player]')))cinema(f,false);
      retryPlayer();
    });
  }
  // Only the explicit Watch action grants a one-shot transition to cinema.
  function arm(ev){
    if(window.top!==window||doc().hasAttribute('data-tv-live')||screenNode)return;
    const e=ev.target.closest&&ev.target.closest('button,a,[role=button],[data-episode]');
    if(!e)return;
    if(!isWatch(e)){
      if(e.matches('[data-episode]')||(e.closest('nav,header')&&!e.closest(dialogSelector))||/^(episódios?|fechar|voltar|cancelar|trailer)$/i.test(e.title||e.getAttribute('aria-label')||labelOf(e)))armedUntil=0;
      return;
    }
    previousFrame=playerFrame();previousSrc=previousFrame?previousFrame.src:'';
    clearTimeout(retryTimer);retryTimer=0;retryDelay=200;
    armedUntil=Date.now()+45000;queuePlayer();
  }
  document.addEventListener('click',arm,true);
  document.addEventListener('playing',ev=>{
    const v=ev.target;
    if(window.top!==window||v.tagName!=='VIDEO'||v.muted&&v.autoplay||v.clientWidth<250||!valid(v)||!playerVisible(v))return;
    if(Date.now()>armedUntil)return;
    if(!cinema(v,false))retryPlayer();
  },true);
  document.addEventListener('load',ev=>{
    if(ev.target.tagName==='IFRAME'&&armedUntil>Date.now()){previousFrame=null;queuePlayer();}
  },true);
  // Preserve only an explicit Watch action across a same-site document navigation.
  const intentKey='__seeYouWatchOnce';
  if(window.top===window){
    addEventListener('pagehide',()=>{
      try{
        if(armedUntil>Date.now())sessionStorage.setItem(intentKey,String(armedUntil));
        else sessionStorage.removeItem(intentKey);
      }catch(_){}
      armedUntil=0;
    });
    try{
      const until=Number(sessionStorage.getItem(intentKey));
      sessionStorage.removeItem(intentKey);
      if(until>Date.now()&&until<=Date.now()+45000&&document.referrer&&new URL(document.referrer).origin===location.origin){
        armedUntil=until;queuePlayer();
      }
    }catch(_){}
  }
  addEventListener('popstate',leaveCinema);
  window.__webtvScreen=()=>{
    if(screenNode){leaveCinema();return true;}
    return cinema(Array.from(document.querySelectorAll('video')).find(e=>valid(e)&&visible(e))||playerFrame(),true);
  };
  // Install on document start and once DOM is ready on browsers without early injection.
  install();document.addEventListener('DOMContentLoaded',()=>{install();viewport();if(!initial){const e=first();if(e){initial=true;focus(e);}}},{once:true});
  if(document.readyState!=='loading'){const e=first();if(!initial&&e){initial=true;focus(e);}}
})();
