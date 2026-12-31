/* Spatial remote navigation for the live site, not a replacement UI. */
(function(){
  'use strict';
  if(window.__webTvRemote)return;
  window.__webTvRemote=true;
  const SELECT='button,a[href],input:not([type=hidden]),textarea,select,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),video[controls],iframe';
  const css='.webtv-focused{outline:3px solid #7df4ff!important;outline-offset:3px!important;scroll-margin-top:85px;scroll-margin-bottom:20px}html{scroll-behavior:auto!important}';
  // Keep enlarged navigation inside the available space on narrow TVs.
  const readability=`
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
    html[data-tv-live] .overflow-y-auto{scroll-behavior:auto!important}
    html[data-tv-live] .overflow-y-auto [role=button].group>.w-64,
    html[data-tv-live] .w-64.shrink-0.pb-2{width:22rem!important}
    html[data-tv-live] .overflow-y-auto [role=button].group .text-sm.font-semibold{font-size:25px!important;line-height:1.15!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[13px]"]{font-size:17px!important;line-height:1.18!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[11px]"],
    html[data-tv-live] .overflow-y-auto [role=button].group .text-xs,
    html[data-tv-live] .overflow-y-auto button .tabular-nums{font-size:15px!important;line-height:1.2!important}
    html[data-tv-live] .overflow-y-auto button.text-left.text-sm{font-size:18px!important;line-height:1.25!important;transition:none!important}
    html[data-tv-live] .overflow-y-auto [role=button].group{contain:layout style;content-visibility:auto;contain-intrinsic-size:auto 76px;scroll-margin:5px!important;outline-offset:-3px!important}
    html[data-tv-live] .overflow-y-auto [role=button].group:focus-within{content-visibility:visible}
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
    syncLive();if(observer)return;
    observer=new MutationObserver(records=>{
      syncLive();
      dialogNodes=null;
      // Dynamic catalog contents change the candidate set. Style animations and focus classes don't.
      if(records.some(r=>r.type==='childList'||r.attributeName==='disabled'||r.attributeName==='hidden'||r.attributeName==='aria-hidden'))cache=null;
      if(!initial&&document.body){const choice=first();if(choice){initial=true;focus(choice);}}
      if(focused&&!focused.isConnected){focused=null;}
      if(records.some(r=>r.type==='childList'&&Array.from(r.addedNodes).some(n=>n.nodeName==='META')))viewport();
    });
    observer.observe(doc(),{subtree:true,childList:true,attributes:true,attributeFilter:['disabled','hidden','aria-hidden','open','role','aria-modal']});
  }
  function syncLive(){
    if(window.top!==window||!doc())return;
    const on=/^[/]live(?:[/]|$)/.test(location.pathname);
    if(on!==doc().hasAttribute('data-tv-live')){
      if(on)doc().setAttribute('data-tv-live','');else doc().removeAttribute('data-tv-live');
    }
  }
  addEventListener('popstate',syncLive);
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
  let dialogNodes=null;
  function modal(){
    if(!dialogNodes)dialogNodes=Array.from(document.querySelectorAll('dialog[open],[role="dialog"],[aria-modal="true"]'));
    return dialogNodes.slice().reverse().find(e=>rect(e)&&visible(e))||null;
  }
  function candidates(scope){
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
  const guideKind='[role=button].group,button.text-left';
  function stopRepeat(){
    if(pending)cancelAnimationFrame(pending);
    pending=0;heldDir='';
  }
  function guideStep(a,dir,repeat){
    if(!a||!doc().hasAttribute('data-tv-live')||!a.matches(guideKind)||
       !a.parentElement||!a.parentElement.classList.contains('overflow-y-auto')||modal())return false;
    const now=performance.now(),box=a.parentElement;
    if(!repeat||dir!==heldDir){heldSince=now;heldDir=dir;}
    const kind=a.matches('[role=button].group')?'[role=button].group':'button.text-left';
    const prop=dir==='up'?'previousElementSibling':'nextElementSibling';
    if(!a[prop]&&dir==='up'&&!repeat)return false;
    if(repeat&&(pending||now-lastGuide<70))return true;
    function step(){
      pending=0;
      if(!a.isConnected||document.activeElement!==a||modal()||a.parentElement!==box)return;
      lastGuide=performance.now();
      const count=repeat&&lastGuide-heldSince>900?2:1;
      let target=a;
      for(let n=a[prop],seen=0,moved=0;n&&seen<32&&moved<count;n=n[prop],seen++){
        if(!n.matches(kind)||n.disabled||n.hidden||n.getAttribute('aria-disabled')==='true'||
           n.getAttribute('aria-hidden')==='true'||!n.getClientRects().length)continue;
        if(getComputedStyle(n).visibility==='hidden')continue;
        target=n;moved++;
      }
      if(target===a)return;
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
    const scope=modal();let a=active();
    if(!a||(scope&&!scope.contains(a))||!visible(a)||!rect(a)){return focus(first());}
    // The live guide and its category column consist of sibling rows.
    if(!scope&&doc().hasAttribute('data-tv-live')&&(direction==='up'||direction==='down')&&a.parentElement.classList.contains('overflow-y-auto')){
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
    const all=row?candidates(row):candidates(scope);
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
    if(focused&&focused!==e.target)focused.classList.remove('webtv-focused');
    if(e.target.matches&&e.target.matches(SELECT)){focused=e.target;e.target.classList.add('webtv-focused');}
  },true);
  document.addEventListener('keydown',ev=>{
    if(ev.defaultPrevented)return;
    const direction={ArrowLeft:'left',ArrowRight:'right',ArrowUp:'up',ArrowDown:'down'}[ev.key];
    if(!ev.repeat||heldDir!==direction)stopRepeat();
    if((direction==='up'||direction==='down')&&!document.fullscreenElement&&
       guideStep(document.activeElement,direction,ev.repeat)){
      ev.preventDefault();ev.stopImmediatePropagation();return;
    }
    let a=active();
    if(direction){
      if(textInput(a)&&(direction==='left'||direction==='right'||a.matches('textarea,select')||a.getAttribute('role')==='combobox'))return;
      if(a&&a.matches('video,iframe')||document.fullscreenElement)return;
      ev.preventDefault();ev.stopImmediatePropagation();

      const now=performance.now();if(ev.repeat&&now-lastMove<75)return;lastMove=now;move(direction);return;
    }
    if(ev.key==='Enter'||ev.key==='Select'){
      if(!a){ev.preventDefault();consumedEnter=true;focus(first());return;}
      // Some Fire OS WebViews report D-pad OK as Enter without generating a DOM click.
      // Activate semantic controls once for the genuine key event and prevent duplicate native activation.
      if(!textInput(a)&&!a.matches('video,iframe')&&a.matches('button,a[href],input,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]')){
        ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;
        if(!ev.repeat)a.click();
      }
    }
  },true);
  document.addEventListener('keyup',ev=>{
    if(ev.key==='ArrowUp'||ev.key==='ArrowDown')stopRepeat();
    if((ev.key==='Enter'||ev.key==='Select')&&consumedEnter){ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=false;}
  },true);
  window.__webtvBack=function(){
    if(document.fullscreenElement){document.exitFullscreen().catch(()=>{});return true;}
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
  // Install on document start and once DOM is ready on browsers without early injection.
  install();document.addEventListener('DOMContentLoaded',()=>{install();viewport();if(!initial){const e=first();if(e){initial=true;focus(e);}}},{once:true});
  if(document.readyState!=='loading'){const e=first();if(!initial&&e){initial=true;focus(e);}}
})();
