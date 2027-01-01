/* Spatial remote navigation for the live site, not a replacement UI. */
(function(){
  'use strict';
  if(window.__webTvRemote)return;
  window.__webTvRemote=true;
  const FAST_TV=window.top===window&&window.__seeyouFastTv===true;
  const LIVE_ONLY=window.top===window&&window.__seeyouLiveOnly===true;
  const SELECT='button,a[href],input:not([type=hidden]),textarea,select,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]:not([tabindex="-1"]),video[controls],iframe';
  const css='.webtv-focused{outline:3px solid #7df4ff!important;outline-offset:3px!important;scroll-margin-top:85px;scroll-margin-bottom:20px}html{scroll-behavior:auto!important}.webtv-media-error{position:fixed;inset:0;background:#101827ed;z-index:2147483647;display:flex;flex-direction:column;justify-content:center;align-items:center;gap:18px;color:white;font:22px sans-serif}.webtv-media-error button{font:18px sans-serif;padding:12px 22px}';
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
    [data-tv-topbar] nav,nav[data-tv-topbar]{min-width:0;overflow-x:auto;scrollbar-width:none;padding:6px;scroll-behavior:auto!important}
    [data-tv-topbar] nav::-webkit-scrollbar,nav[data-tv-topbar]::-webkit-scrollbar{display:none}
    [data-tv-topbar] nav button,nav[data-tv-topbar] button,[data-tv-topbar] .overflow-x-auto button{font-size:25px!important;line-height:1.16!important;padding-inline:7px!important;flex-shrink:0;white-space:nowrap;transition:none!important}
    [data-tv-topbar] nav button.webtv-focused,nav[data-tv-topbar] button.webtv-focused{outline-offset:-3px!important}
    [data-tv-maintenance],[data-tv-live-offnav]{display:none!important}
    html[data-tv-live-boot]::after{content:'Abrindo TV ao vivo…';position:fixed;inset:0;display:flex;align-items:center;justify-content:center;color:#fff;font:26px sans-serif;background:#101827;z-index:2147483645;pointer-events:none}
    html[data-tv-live-only] .overflow-y-auto .group{contain:layout style paint;box-shadow:none!important;will-change:auto!important}
    html[data-tv-live-only] .overflow-y-auto .group *,html[data-tv-live-only] .overflow-y-auto .group{animation:none!important;transition:none!important;filter:none!important;backdrop-filter:none!important}
    html[data-tv-live-only] .overflow-y-auto .webtv-focused{outline:3px solid #7df4ff!important;outline-offset:-3px!important;box-shadow:none!important;background:#154364!important}
    [data-tv-detail]{position:fixed!important;inset:0!important;max-width:none!important;max-height:none!important;width:100vw!important;height:100vh!important;transform:none!important;margin:0!important;padding:24px!important;box-sizing:border-box!important;overflow:auto!important;background:#111b2a!important;z-index:2147483642!important}
    [data-tv-detail] [data-tv-detail-inner]{max-width:none!important;width:100%!important;max-height:none!important;overflow:visible!important}

    html[data-tv-live] .overflow-y-auto,html[data-tv-live] [data-tv-guide]{scroll-behavior:auto!important;overflow-anchor:none;scroll-snap-type:none!important;overscroll-behavior:contain!important;touch-action:pan-y!important}
    html[data-tv-live] .overflow-y-auto .webtv-focused{outline-offset:-3px!important;background:#154364!important;color:white!important;box-shadow:inset 5px 0 #7df4ff!important}
    html[data-tv-live] .overflow-y-auto [role=button].group>.w-64,
    html[data-tv-live] .w-64.shrink-0.pb-2{width:22rem!important}
    html[data-tv-live] .overflow-y-auto [role=button].group .text-sm.font-semibold{font-size:25px!important;line-height:1.15!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[13px]"]{font-size:17px!important;line-height:1.18!important}
    html[data-tv-live] .overflow-y-auto [role=button].group [class~="text-[11px]"],
    html[data-tv-live] .overflow-y-auto [role=button].group .text-xs,
    html[data-tv-live] .overflow-y-auto button .tabular-nums{font-size:15px!important;line-height:1.2!important}
    html[data-tv-live] .overflow-y-auto button.text-left.text-sm{font-size:18px!important;line-height:1.25!important;transition:none!important}
    html[data-tv-live] .overflow-y-auto [role=button].group{contain:layout style;scroll-margin:5px!important;outline-offset:-3px!important}
    html[data-tv-live] [role=listbox] [role=option],html[data-tv-live] [role=grid] [role=row]{scroll-margin:4px!important;outline-offset:-3px!important}
    html[data-tv-live] .overflow-y-auto button.text-left .text-sm{font-size:18px!important}

    /* Only the TV remote's right-hand guide uses a lightweight visual cursor while held.
       The site's real focus is committed once at the end of the hold. */
    html[data-tv-live] [data-tv-fast-guide] .webtv-focused:not(.webtv-guide-cursor){outline:none!important;box-shadow:none!important;background:transparent!important}
    [data-tv-fast-guide] .webtv-guide-cursor{outline:3px solid #7df4ff!important;outline-offset:-3px!important}
    /* Keep descendant styles stable when a hold starts or ends. */
    html[data-tv-live][data-tv-remote-fast] .overflow-y-auto [role=button].group,
    html[data-tv-live][data-tv-remote-fast] .overflow-y-auto [role=button].group *{animation:none!important;will-change:auto!important}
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
  let focusMemory=null, reconcileFrame=0, modalFocus=null, currentDialog=null, navMarked=null;
  let routeAt=location.href;
  let cardSelection=null,detailPanel=null,detailInner=null,detailCheck=0,liveCheck=0,lastLiveTry=0,liveTries=0,liveBootAt=0,liveFailure=null,liveReady=false,liveFocusSet=false,catalogRestore=0,catalogRestoreUntil=0;
  const catalogKey="__seeyouCatalogPosition";
  function saveCatalog(e){try{const t=token(e);delete t.e;const rail=xScroller(e);sessionStorage.setItem(catalogKey,JSON.stringify({url:location.href,t,scrollX:scrollX,scrollY:scrollY,rail:rail?rail.scrollLeft:0}));}catch(_){}}
  function restoreCatalog(){if(LIVE_ONLY||!document.body||screenNode||modal())return false;try{const data=JSON.parse(sessionStorage.getItem(catalogKey)||"null");if(!data||data.url!==location.href)return false;const e=resolve(data.t);if(!e)return false;window.scrollTo(data.scrollX||0,data.scrollY||0);const rail=xScroller(e);if(rail)rail.scrollLeft=data.rail||0;focus(e);sessionStorage.removeItem(catalogKey);catalogRestoreUntil=0;return true;}catch(_){return false;}}
  function scheduleCatalogRestore(){if(LIVE_ONLY)return;try{const data=JSON.parse(sessionStorage.getItem(catalogKey)||"null");if(!data||data.url!==location.href)return;}catch(_){return;}catalogRestoreUntil=Date.now()+5000;if(!catalogRestore)catalogRestore=setTimeout(()=>{catalogRestore=0;restoreCatalog();},200);}
  const liveRoute=()=>/(?:^|\/)(?:live(?:-tv)?|ao-vivo|canais)(?:[/#?]|$)/i.test(location.pathname)||/(?:^|\/)(?:live(?:-tv)?|ao-vivo|canais)(?:[/#?]|$)/i.test(location.hash.slice(1));
  function liveNavControl(){return Array.from(document.querySelectorAll('nav button,nav a[href],header button,header a[href],[role=banner] [role=tab]')).find(e=>/^(?:ao vivo|tv ao vivo|live|canais ao vivo)$/i.test(labelOf(e)||e.getAttribute('aria-label')||''));}
  function liveSelected(){const e=liveNavControl();return !!e&&(e.getAttribute('aria-current')==='page'||e.getAttribute('aria-current')==='true'||e.getAttribute('aria-pressed')==='true'||e.getAttribute('aria-selected')==='true')&&!!document.querySelector(channelCandidates);}
  function scheduleLiveOnly(){if(!LIVE_ONLY||liveCheck)return;liveCheck=setTimeout(()=>{liveCheck=0;prepareLiveOnly();},150);}
  function prepareLiveOnly(){
    if(!LIVE_ONLY||!document.body||!doc())return;
    if(liveRoute()||liveSelected()){
      if(!liveReady){liveReady=true;liveFocusSet=false;liveTries=0;doc().removeAttribute('data-tv-live-boot');if(liveFailure){liveFailure.remove();liveFailure=null;}doc().setAttribute('data-tv-live-only','');syncLive();}
      if(!liveFocusSet&&!screenNode&&!modal()){liveFocusSet=switchColumn(true);}
      const nav=liveNavControl();if(nav){const bar=nav.closest('nav')||nav.closest('header');if(bar)for(const e of bar.querySelectorAll('button,a[href],[role=tab]'))if(e!==nav&&/^(?:in[ií]cio|home|filmes|s[eé]ries|animes|doramas|jogos|explorar|lan[cç]amentos)$/i.test(labelOf(e)))e.setAttribute('data-tv-live-offnav','');}
      return;
    }
    if(liveReady){liveReady=false;liveFocusSet=false;liveBootAt=Date.now();liveTries=0;}
    if(!liveBootAt)liveBootAt=Date.now();
    if(modal()){doc().removeAttribute('data-tv-live-boot');return;}
    if(liveFailure)return;
    doc().setAttribute('data-tv-live-boot','');
    const nav=liveNavControl();if(nav&&valid(nav)&&Date.now()-lastLiveTry>3000&&liveTries<3){lastLiveTry=Date.now();liveTries++;nav.click();}
    if(Date.now()-liveBootAt>18000){doc().removeAttribute('data-tv-live-boot');const p=document.createElement('div');p.className='webtv-media-error';p.setAttribute('role','dialog');const msg=document.createElement('div');msg.textContent='Não foi possível localizar a TV ao vivo.';const b=document.createElement('button');b.textContent='Tentar novamente';b.onclick=()=>location.reload();p.append(msg,b);document.body.append(p);liveFailure=p;focus(b);return;}
    if(!liveCheck)liveCheck=setTimeout(()=>{liveCheck=0;prepareLiveOnly();},500);
  }
  function scheduleDetail(){if(!cardSelection||detailCheck)return;detailCheck=requestAnimationFrame(()=>{detailCheck=0;openDirectDetail();});}
  function clearDetail(){if(detailPanel)detailPanel.removeAttribute('data-tv-detail');if(detailInner)detailInner.removeAttribute('data-tv-detail-inner');detailPanel=detailInner=null;cardSelection=null;}
  function openDirectDetail(){
    if(!cardSelection||Date.now()-cardSelection.at>15000||screenNode||LIVE_ONLY)return;
    const m=modal();if(!m||m===cardSelection.old)return;
    const controls=Array.from(m.querySelectorAll('button,a[href],[role=button]')).filter(e=>valid(e));
    const eps=controls.find(e=>/^(?:epis[oó]dios?|ver epis[oó]dios|lista de epis[oó]dios|temporadas e epis[oó]dios)$/i.test(labelOf(e)||e.getAttribute('aria-label')||''));
    const watch=controls.find(e=>isWatch(e)||isEpisode(e));
    if(!eps&&!watch)return;
    if(!detailPanel||detailPanel!==m){detailPanel=m;m.setAttribute('data-tv-detail','');const inner=Array.from(m.children).find(e=>e.querySelector('button,a[href],[role=button]')&&valid(e));if(inner){detailInner=inner;inner.setAttribute('data-tv-detail-inner','');}}
    // Use a real, page-provided playback link if one exists; never fabricate a title URL.
    const realLink=controls.find(e=>e.matches('a[href]')&&isWatch(e)&&sameSitePlayerLink(e));
    if(realLink&&!cardSelection.followed&&!eps){cardSelection.followed=true;realLink.click();return;}
    if(eps&&!cardSelection.episodes){cardSelection.episodes=true;eps.click();return;}
    const episode=controls.find(e=>isEpisode(e)&&!isWatch(e))||controls.find(e=>isEpisode(e));if(episode&&cardSelection.episodes&&!cardSelection.episodeFocused){cardSelection.episodeFocused=focus(episode);}else if(watch&&!cardSelection.focused&&!cardSelection.episodes){cardSelection.focused=focus(watch);}
  }
  function sameSitePlayerLink(e){try{const u=new URL(e.href,location.href);return u.origin===location.origin&&/(?:^|\/)(?:watch|player|play|assistir|reproduzir|episodio|episode)(?:[\/#?]|$)/i.test(u.pathname+u.hash)&&!/[.](?:mp4|m3u8|mpd|webm)$/i.test(u.pathname);}catch(_){return false;}}
  function rememberCatalogClick(ev){
    if(LIVE_ONLY||doc().hasAttribute('data-tv-live')||screenNode||playbackRoute())return;
    const e=ev.target.closest&&ev.target.closest('a[href],button,[role=button],[data-movie-id],[data-series-id],[data-title]');if(!e)return;if(e.closest('nav,header,[role=banner]')||/^(?:fechar|voltar|cancelar|close)$/i.test(e.getAttribute('aria-label')||labelOf(e))){clearDetail();return;}if(modal()||isWatch(e)||isEpisode(e)||isFull(e)||markedPreview(e))return;
    if(!(e.matches('[data-title],[data-movie-id],[data-series-id]')||e.querySelector('img,[data-title]')||e.matches('a[href]')&&/\/(?:filme|movie|film|serie|series|show|titulo|title)\//i.test(e.getAttribute('href')||'')))return;
    clearDetail();saveCatalog(e);cardSelection={at:Date.now(),old:modal(),token:token(e),followed:false,episodes:false};scheduleDetail();
  }
  document.addEventListener('click',rememberCatalogClick,true);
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
  function markNav(){
    if(window.top!==window||!document.body)return;
    const nav=document.querySelector('header nav,[role=banner] nav,body>nav');
    if(nav&&(!navMarked||!navMarked.isConnected||navMarked!==nav)){navMarked=nav;nav.setAttribute('data-tv-topbar','');}
  }
  function token(e){
    if(!e||e===document.body||e===doc())return null;
    const id=e.id||'',key=e.getAttribute('data-channel-id')||e.getAttribute('data-id')||e.getAttribute('data-episode')||'',href=e.getAttribute('href')||'';
    const live=doc().hasAttribute('data-tv-live')&&e.matches(channels);
    const channelName=live&&!id&&!key?channelKey(e):null;
    const name=channelName||e.getAttribute('aria-label')||e.getAttribute('title')||((id||key)&&doc().hasAttribute('data-tv-live')?'':labelOf(e).slice(0,160));
    return {e,id,key,href,name,tag:e.tagName,channelName};
  }
  function resolve(t,scope=document){
    if(!t)return null;
    const inside=e=>e&&e.isConnected&&(scope===document||scope.contains(e))&&valid(e);
    if(t.channelName){
      if(inside(t.e)&&channelKey(t.e)===t.channelName)return t.e;
      for(const row of scope.querySelectorAll(channels)){
        if(channelKey(row)===t.channelName&&inside(row))return row;
      }
      return null;
    }
    if(inside(t.e))return t.e;
    if(t.id){const e=document.getElementById(t.id);if(inside(e))return e;}
    if(!t.key&&!t.href&&!t.name)return null;
    const nodes=scope.querySelectorAll(SELECT);
    for(let i=0;i<nodes.length&&i<5000;i++){const e=nodes[i];if(e.tagName!==t.tag)continue;const k=e.getAttribute('data-channel-id')||e.getAttribute('data-id')||e.getAttribute('data-episode')||'';
      if((t.key&&k===t.key||t.href&&e.getAttribute('href')===t.href||t.name&&(e.getAttribute('aria-label')||e.getAttribute('title')||labelOf(e).slice(0,160))===t.name)&&inside(e))return e;
    }return null;
  }
  function reconcile(){
    reconcileFrame=0;markNav();syncLive();
    const m=modal();const a=document.activeElement;
    if(!m&&noticePending&&doc().hasAttribute('data-tv-live')){restoreGuide();if(!noticePending)return;}
    if(detailPanel&&(!m||detailPanel!==m)){detailPanel.removeAttribute('data-tv-detail');if(detailInner)detailInner.removeAttribute('data-tv-detail-inner');detailPanel=detailInner=null;}
    if(m!==currentDialog){
      if(m){modalFocus=focusMemory;currentDialog=m;const target=Array.from(m.querySelectorAll(SELECT)).find(e=>isWatch(e)&&valid(e))||candidates(m).find(e=>valid(e)&&visible(e));if(target)focus(target);}
      else{currentDialog=null;const prior=resolve(modalFocus);modalFocus=null;if(!screenNode){if(noticePending){restoreGuide();if(document.activeElement!==document.body)return;}if(prior)focus(prior);else if(doc().hasAttribute('data-tv-live'))switchColumn(true);else focus(first());}}
      return;
    }
    if(m&&(!a||!m.contains(a))){const target=Array.from(m.querySelectorAll(SELECT)).find(e=>isWatch(e)&&valid(e))||candidates(m).find(e=>valid(e)&&visible(e));if(target)focus(target);return;}
    if(!screenNode&&(!a||a===document.body||a===doc()||!a.isConnected)){const prior=resolve(focusMemory);if(prior)focus(prior);else if(initial)focus(first());}
  }
  function scheduleReconcile(){if(!reconcileFrame)reconcileFrame=requestAnimationFrame(reconcile);}
  // Updating program text cannot add/remove rows. Keep structural records,
  // dialog text, route changes and media events on the normal path.
  function structuralRecords(records){
    let keep=null;
    for(let i=0;i<records.length;i++){
      const r=records[i];
      if(r.type==='childList'&&r.target.nodeType===1&&
         !Array.prototype.some.call(r.addedNodes,n=>n.nodeType===1)&&
         !Array.prototype.some.call(r.removedNodes,n=>n.nodeType===1)&&
         r.target.closest(channels+', [data-channel-id]')&&!r.target.closest(dialogSelector)){
        if(!keep)keep=records.slice(0,i);
      }else if(keep)keep.push(r);
    }
    return keep||records;
  }
  function install(){
    if(!doc())return;
    viewport();
    if(!document.getElementById('__webtv_style')){
      const style=document.createElement('style');style.id='__webtv_style';style.textContent=css+(window.top===window?readability:'');(document.head||doc()).appendChild(style);
    }
    if(FAST_TV)doc().setAttribute('data-tv-remote-fast','');
    markNav();syncLive();scheduleLiveOnly();
    if(document.body){dismissMaintenance(document.body);details(document.body);}
    if(observer)return;
    observer=new MutationObserver(records=>{
      if(initial&&routeAt===location.href&&doc().hasAttribute('data-tv-live')&&
         !noticePending&&!screenNode&&armedUntil<=Date.now()&&!currentDialog){
        records=structuralRecords(records);
        if(!records.length)return;
      }
      syncLive();scheduleLiveOnly();
      if(cardSelection&&!screenNode)scheduleDetail();
      if(catalogRestoreUntil>Date.now()&&!catalogRestore)catalogRestore=setTimeout(()=>{catalogRestore=0;restoreCatalog();},100);
      if(detailPanel&&!detailPanel.isConnected){detailPanel=null;detailInner=null;}
      if(screenNode&&(!screenNode.isConnected||!screenMedia||!screenMedia.isConnected||!screenNode.contains(screenMedia)))replaceCinema();
      if(doc().hasAttribute('data-tv-live'))invalidateGuide(records);
      if(armedUntil>Date.now()&&!screenNode&&records.some(r=>r.type==='childList'||r.attributeName==='src'))queuePlayer();
      if(dialogNodes&&records.some(r=>r.attributeName==='role'||r.attributeName==='aria-modal'||r.attributeName==='open'||r.attributeName==='hidden'||r.attributeName==='aria-hidden'||
        (r.type==='childList'&&Array.from(r.addedNodes).some(n=>n.nodeType===1&&(n.matches(dialogSelector)||n.querySelector(dialogSelector))))))dialogNodes=null;
      observePanels(records);
      if(LIVE_ONLY&&liveReady){for(const r of records){if(r.type!=='childList')continue;for(const n of r.addedNodes){if(n.nodeType!==1)continue;const imgs=n.matches('img')?[n]:n.querySelectorAll('img');for(let i=0;i<Math.min(40,imgs.length);i++){const im=imgs[i];if(im.closest(column)&&!im.hasAttribute('loading')){im.setAttribute('loading','lazy');im.setAttribute('decoding','async');}}}}}
      // Dynamic catalog contents change the candidate set. Style animations and focus classes don't.
      if(cache&&records.some(r=>r.type==='childList'||r.attributeName==='disabled'||r.attributeName==='hidden'||r.attributeName==='aria-hidden'))cache=null;
      if(!initial&&document.body){const choice=first();if(choice){initial=true;focus(choice);}}
      if(focused&&!focused.isConnected){focused=null;scheduleReconcile();}
      if(records.some(r=>r.attributeName==='hidden'||r.attributeName==='aria-hidden'||r.attributeName==='open'||r.attributeName==='role'||r.attributeName==='aria-modal'||r.type==='childList'&&(!doc().hasAttribute('data-tv-live')||!r.target.closest||!r.target.closest(column))))scheduleReconcile();
      if(records.some(r=>r.type==='childList'&&Array.from(r.addedNodes).some(n=>n.nodeName==='META')))viewport();
    });
    observer.observe(doc(),{subtree:true,childList:true,attributes:true,attributeFilter:['disabled','hidden','aria-hidden','open','role','aria-modal','src']});
  }
  function syncLive(){
    if(window.top!==window||!doc())return;
    const on=liveRoute()||(LIVE_ONLY&&!!document.body&&liveSelected());
    if(routeAt!==location.href){routeAt=location.href;cache=null;dialogNodes=null;if(detailPanel&&!detailPanel.isConnected)clearDetail();scheduleLiveOnly();scheduleCatalogRestore();}
    if(on!==doc().hasAttribute('data-tv-live')){
      cache=null;
      if(on){cancelCinemaIntent();doc().setAttribute('data-tv-live','');}else{cancelCinemaIntent();stopRepeat();staleAnchor=null;doc().removeAttribute('data-tv-live');noticePending=false;channel=category=null;channelMemory=categoryMemory=null;guideIndex=new WeakMap();}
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
  const dialogSelector='dialog[open],[role="dialog"],[aria-modal="true"],[role="alertdialog"],.fixed.inset-0,.modal';
  let dialogNodes=null;
  function modal(){
    if(!dialogNodes)dialogNodes=Array.from(document.querySelectorAll(dialogSelector));
    if(!dialogNodes.length)return null;
    return dialogNodes.slice().reverse().find(e=>rect(e)&&visible(e)&&!e.hidden&&e.getAttribute('aria-hidden')!=='true'&&((e.matches('dialog,[role=dialog],[role=alertdialog],[aria-modal=true]'))||e.querySelector('button,[role=button]')))||null;
  }
  // Probe visible rows only. A guide can contain thousands of offscreen controls.
  function liveTargets(){
    const found=new Set();
    const search=liveSearch();if(search)found.add(search);
    for(const e of document.querySelectorAll('header button,nav button,[role=banner] a'))found.add(e);
    // Retain visible standalone actions next to the guide, including filtering and fullscreen.
    for(const e of outsideGuideControls()){if(valid(e)&&visible(e))found.add(e);if(found.size>100)break;}
    const boxes=document.querySelectorAll(column);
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
    const scope=modal();
    // Choose the actual upper menu, no added menu or toolbar.
    if(!scope){const nav=document.querySelector('header nav, [role=banner] nav');if(nav){const n=Array.from(nav.querySelectorAll(SELECT)).find(e=>valid(e)&&visible(e));if(n)return n;}}
    return candidates(scope).find(e=>valid(e)&&visible(e))||null;
  }
  function focus(e){
    if(!e||!valid(e))return false;
    if(focused&&focused!==e)focused.classList.remove('webtv-focused');
    if(e.tabIndex<0&&!e.matches('button,a[href],input,textarea,select,iframe,video'))e.tabIndex=0;
    try{e.focus({preventScroll:true});}catch(_){e.focus();}
    e.classList.add('webtv-focused');focused=e;focusMemory=token(e);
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
  let heldSince=0,heldDir='',lastGuide=0,pending=0,holdTimer=0,holdBox=null,holdKind='',guideIndex=new WeakMap();
  let fastRow=null,fastBox=null,fastKey=null,staleAnchor=null;
  // Virtualized guides may reuse the same element for a different channel.
  function channelKey(row){
    const key=row.getAttribute('data-channel-id')||row.getAttribute('data-id')||row.id;
    if(key)return key;
    // The live site's first cell contains the channel name. Program titles
    // in the second cell can change while the viewer is navigating.
    const cell=row.firstElementChild;
    return cell&&cell.classList.contains('w-64')?cell.textContent.trim():null;
  }
  function currentCursor(){return fastRow&&fastBox.contains(fastRow)&&channelKey(fastRow)===fastKey&&guideEligible(fastRow);}
  // A short release gap joins repeated taps without starting hold acceleration.
  const tapGap=160;
  let tapTimer=0,tapAnchor=null,tapDir='',tapUntil=0;
  function releaseGuide(dir){
    if(dir!==heldDir)return;
    const anchor=document.activeElement;
    if(!isFastChannel(rowIn(anchor))||!holdBox||!holdBox.contains(anchor)||performance.now()-heldSince>=280){
      stopRepeat(true);return;
    }
    stopRepeat(false,true);
    tapAnchor=anchor;tapDir=dir;tapUntil=performance.now()+tapGap;
    tapTimer=setTimeout(()=>stopRepeat(true),tapGap);
  }
  function clearFastGuide(commit){
    const row=fastRow,box=fastBox;
    const eligible=commit&&currentCursor()&&!screenNode&&!modal();
    // After a removed selection, OK must not fall through to the old DOM focus.
    if(commit&&row&&!eligible)staleAnchor=document.activeElement;
    fastRow=fastBox=fastKey=null;
    if(row)row.classList.remove('webtv-guide-cursor');
    if(box)box.removeAttribute('data-tv-fast-guide');
    if(eligible){
      if(row.tabIndex<0)row.tabIndex=0;
      try{row.focus({preventScroll:true});}catch(_){row.focus();}
      if(document.activeElement!==row)staleAnchor=document.activeElement;
    }
  }
  function isFastChannel(row){return FAST_TV&&row&&doc().hasAttribute('data-tv-live')&&!row.matches('button.text-left,[data-category-id]');}
  function showFastGuide(box,row){
    if(fastRow===row)return;
    if(fastRow)fastRow.classList.remove('webtv-guide-cursor');
    if(fastBox!==box){if(fastBox)fastBox.removeAttribute('data-tv-fast-guide');fastBox=box;box.setAttribute('data-tv-fast-guide','');}
    fastKey=channelKey(row);fastRow=row;row.classList.add('webtv-guide-cursor');
  }
  const guideKind='[role=button].group,[role=row],[role=option],button.text-left';
  const channels='[role=button].group,[role=row],[role=option]';
  const column='.overflow-y-auto,[role=grid],[role=listbox],[data-tv-guide],[data-channel-list],[data-channels],[data-category-list]';
  const channelCandidates='.overflow-y-auto [role=button].group,[role=grid] [role=row],[role=listbox] [role=option],.overflow-y-auto [data-channel-id],[data-channel-list] [data-channel-id],[data-channels] [data-channel-id]';
  function outsideGuideControls(){
    // Skip entire guide subtrees, including thousands of program buttons.
    const result=[];
    if(!document.body)return result;
    const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_ELEMENT,{
      acceptNode(e){
        if(e.matches(column))return NodeFilter.FILTER_REJECT;
        return e.matches('button:not(.text-left),a[href],[role=button]:not(.group)')?
          NodeFilter.FILTER_ACCEPT:NodeFilter.FILTER_SKIP;
      }
    });
    while(walker.nextNode())result.push(walker.currentNode);
    return result;
  }
  function guideBox(e){if(!e)return null;const known=e.closest(column);if(known)return known;
    for(let p=e.parentElement;p&&p!==document.body;p=p.parentElement){if(p.clientHeight>60&&p.scrollHeight>p.clientHeight+8&&/auto|scroll/.test(getComputedStyle(p).overflowY)){p.setAttribute('data-tv-guide','');return p;}}return null;}
  function rowSelector(row){return row.matches('[data-channel-id]')?'[data-channel-id]':row.matches('[role=button].group')?'[role=button].group':row.matches('[role=row]')?'[role=row]':row.matches('[role=option]')?'[role=option]':row.matches('button.text-left')?'button.text-left':row.matches('[data-category-id]')?'[data-category-id]':'button:not(.text-left)';}
  function rowIn(a){return a&&(a.closest('[data-channel-id],[role=button].group,[role=row],[role=option],[data-category-id],button.text-left')||(a.matches('button')?a:null));}
  function indexFor(box,kind){let idx=guideIndex.get(box);if(idx&&idx.kind===kind)return idx;const rows=Array.from(box.querySelectorAll(kind));const positions=new WeakMap();rows.forEach((e,i)=>positions.set(e,i));idx={kind,rows,positions};guideIndex.set(box,idx);return idx;}
  function invalidateGuide(records){for(const r of records){if(r.type!=='childList')continue;const target=r.target.nodeType===1?r.target:r.target.parentElement;const box=target&&target.closest(column);const idx=box&&guideIndex.get(box);if(!idx)continue;const matches=n=>n.nodeType===1&&(n.matches(idx.kind)||n.querySelector(idx.kind));if(Array.from(r.addedNodes).some(matches)||Array.from(r.removedNodes).some(matches))guideIndex.delete(box);}}
  const labelOf=e=>(e.textContent||'').trim().replace(/\s+/g,' ');
  const previewWords=/\b(?:trailer|teaser|pr[eé]via|preview|clipe|amostra)\b/i;
  const isWatch=e=>!!e&&[labelOf(e),e.title,e.getAttribute('aria-label')].some(t=>{t=(t||'').trim();return !previewWords.test(t)&&/^(?:assistir(?:\b|$)|reproduzir(?:\b|$)|continuar assistindo|continue assistindo|play(?:\b|$)|epis[oó]dio\s*\d+|ep\.?\s*\d+|t\d+\s*e\d+)/i.test(t);});
  const episodeArea='[data-episodes],[data-episode-list],[data-season],[class*="episode-list" i],[class*="episodes-list" i],[class*="episodes-grid" i],[aria-label*="episódios" i],[aria-label*="episodes" i]';
  const isEpisode=e=>!!e&&!previewWords.test(labelOf(e))&&(e.matches('[data-episode],[data-episode-id],[data-episode-number]')||[labelOf(e),e.title,e.getAttribute('aria-label'),e.getAttribute('href')].some(t=>/^(?:pr[oó]xim[oa]\s+epis[oó]dio|next\s+episode|epis[oó]dio\s*(?:n[º°.]?\s*)?\d+|episode\s*\d+|ep\.?\s*\d+|s\d+\s*e\d+|t\d+\s*e\d+)(?:\b|$)/i.test((t||'').trim())||/(?:\/|[?&])(?:episode|episodio|ep)(?:[=/\-])\d+/i.test(t||''))||!!e.closest(episodeArea)&&/^(?:\d+\s*[.\-:–]|\d+$|e\d+\b)/i.test(labelOf(e))||!!e.closest('[data-player],[data-media-player],'+episodeArea)&&/^(?:pr[oó]xim[oa]|next)$/i.test(labelOf(e)));
  const isFull=e=>!!e&&[labelOf(e),e.title,e.getAttribute('aria-label')].some(t=>/^(?:tela cheia|full[ -]?screen|maximizar|ampliar)(?:\b|$)/i.test((t||'').trim()));
  let category=null,channel=null,categoryMemory=null,channelMemory=null,watchButton=null,noticePending=false;
  const acknowledged=new WeakSet();
  let restoreFrame=0,noticeTimer=0;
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
      clearTimeout(noticeTimer);
      noticeTimer=setTimeout(()=>{noticePending=false;},4000);
      b.click();
      requestAnimationFrame(()=>{
        if(panel.isConnected)panel.removeAttribute('data-tv-maintenance');
        restoreGuide();
      });
    }
  }
  function restoreGuide(){
    if(!noticePending||!doc().hasAttribute('data-tv-live')||modal())return;
    const firstRow=firstGuideItem(true);
    if(!firstRow)return;
    clearTimeout(noticeTimer);noticePending=false;
    const activeEl=document.activeElement;
    if(!activeEl||!activeEl.closest(column)||!valid(activeEl))focus(resolve(channelMemory)||firstRow);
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
      if(!screenNode&&watch.isConnected&&valid(watch)&&(!dialog.contains(document.activeElement)||document.activeElement===dialog))scheduleReconcile();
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
          if(el.closest(column)&&!el.closest('.fixed.inset-0,[role=dialog],[role=alertdialog],dialog'))continue;
          const panel=el.closest('.fixed.inset-0,[role=dialog],[role=alertdialog],dialog');
          if(panel||el.querySelector('.fixed.inset-0,[role=dialog],[role=alertdialog],dialog'))dismissMaintenance(panel||el);
        }else if(!watchButton||!watchButton.isConnected)details(el);
      }
    }
    if(noticePending&&!restoreFrame)restoreFrame=requestAnimationFrame(()=>{restoreFrame=0;restoreGuide();});
  }
  function rememberRow(e){
    if(!doc().hasAttribute('data-tv-live')||!e.closest(column))return;
    const row=rowIn(e);if(!row)return;
    if(row.matches('button.text-left,[data-category-id]')){category=row;categoryMemory=token(row);}
    else{channel=row;channelMemory=token(row);}
  }
  function firstGuideItem(toChannels){
    const known=toChannels?channelCandidates:'.overflow-y-auto button.text-left,[data-category-id]';
    const first=document.querySelector(known);
    if(first&&valid(first))return first;
    // Discover unmarked inline scrollers after a category replaces the list.
    const selector=toChannels?channels+',[data-channel-id]':'button.text-left,[data-category-id]';
    for(const item of document.querySelectorAll(selector)){
      if(valid(item)&&guideBox(item))return item;
    }
    return null;
  }
  function switchColumn(toChannels){
    const memory=toChannels?channelMemory:categoryMemory;
    let saved=memory?resolve(memory):(toChannels?channel:category);
    if(!saved||!valid(saved)){
      saved=firstGuideItem(toChannels);
      if(!saved&&toChannels){const boxes=Array.from(document.querySelectorAll('.overflow-y-auto,[role=listbox],[role=grid]'));const box=boxes.find(x=>x.querySelectorAll('button:not(.text-left)').length>1);if(box)saved=Array.from(box.querySelectorAll('button:not(.text-left)')).find(valid);}
    }
    return !!saved&&focus(saved);
  }
  function liveButton(){
    return liveNavControl();
  }
  function stopRepeat(commit=false,keepCursor=false){
    clearTimeout(tapTimer);tapTimer=0;tapAnchor=null;tapDir='';tapUntil=0;
    if(pending)cancelAnimationFrame(pending);if(holdTimer)clearTimeout(holdTimer);
    pending=0;holdTimer=0;heldDir='';holdBox=null;if(!keepCursor)clearFastGuide(commit);
  }
  function guideEligible(e){return e&&e.isConnected&&!e.disabled&&!e.hidden&&e.getAttribute('aria-disabled')!=='true'&&e.getAttribute('aria-hidden')!=='true'&&e.getClientRects().length&&getComputedStyle(e).visibility!=='hidden';}
  function advanceGuide(box,kind,row,dir,count,repeat,visualTap=false){
    if(!box.isConnected||!row||!box.contains(row))return false;
    const sign=dir==='up'?-1:1,fast=(repeat||visualTap)&&isFastChannel(row);
    let target=row,moved=0;
    const next=sign>0?'nextElementSibling':'previousElementSibling';
    // Most channels are consecutive siblings. Stop at group boundaries and
    // fall back to the ordered index for nested or irregular markup.
    if(FAST_TV&&row.matches(kind)){
      let n=row[next];
      for(let seen=0;n&&seen<32&&moved<count&&n.matches(kind);n=n[next],seen++){
        if(!guideEligible(n))continue;
        target=n;moved++;
      }
    }
    if(moved<count){
      let idx=indexFor(box,kind),pos=idx.positions.get(target);
      if(pos===undefined){guideIndex.delete(box);idx=indexFor(box,kind);pos=idx.positions.get(target);}
      if(pos===undefined)return false;
      for(let i=pos+sign,seen=0;i>=0&&i<idx.rows.length&&seen<600&&moved<count;i+=sign,seen++){
        const n=idx.rows[i];
        if(!guideEligible(n))continue;
        target=n;moved++;
      }
    }
    if(target===row){
      // Virtualized lists can mount the following window only after scrolling.
      const before=box.scrollTop,max=box.scrollHeight-box.clientHeight;
      if(repeat&&(sign>0?before<max-3:before>3)){
        box.scrollTop+=sign*Math.max(60,box.clientHeight*.65);
        requestAnimationFrame(()=>{if(!heldDir||holdBox!==box)return;guideIndex.delete(box);const r=box.getBoundingClientRect(),x=Math.max(2,Math.min(innerWidth-2,(r.left+r.right)/2)),y=Math.max(2,Math.min(innerHeight-2,sign>0?r.bottom-8:r.top+8));const hit=document.elementFromPoint(x,y),n=rowIn(hit);if(n&&box.contains(n)){if(fast)showFastGuide(box,n);else focus(n);}});
        return true;
      }
      if(!repeat&&dir==='up'){const top=liveSearch()||liveButton();if(top)return focus(top);}return false;
    }
    const bounds=box.getBoundingClientRect(),r=target.getBoundingClientRect();
    const bottom=Math.min(innerHeight,bounds.bottom)-2,top=Math.max(0,bounds.top)+2;
    const delta=r.bottom>bottom?Math.ceil(r.bottom-bottom):r.top<top?Math.floor(r.top-top):0;
    if(delta){
      // Leave a small margin so a run of taps does not scroll on every key.
      const margin=fast?Math.min(r.height,Math.max(0,(bottom-top-r.height)/3)):0;
      box.scrollTop+=delta+Math.sign(delta)*margin;
    }
    if(fast){showFastGuide(box,target);return true;}
    if(target.tabIndex<0)target.tabIndex=0;
    try{target.focus({preventScroll:true});}catch(_){target.focus();}
    return document.activeElement===target;
  }
  function guideTick(){
    holdTimer=0;if(!heldDir||!holdBox||!holdBox.isConnected||screenNode||modal()){stopRepeat();return;}
    if(fastRow&&!currentCursor()){stopRepeat(true);return;}
    const a=document.activeElement,row=fastRow||rowIn(a);
    if(!row||!holdBox.contains(row)){stopRepeat();return;}
    const held=performance.now()-heldSince;
    // Page-sized travel at long holds, but a short tap is always exactly one row.
    const count=held>2400?6:held>1200?4:held>550?2:1;
    lastGuide=performance.now();advanceGuide(holdBox,holdKind,row,heldDir,count,true);
    if(heldDir)holdTimer=setTimeout(guideTick,isFastChannel(row)?(held>1200?90:held>550?95:110):(held>1200?55:held>550?65:95));
  }
  // A bounded snapshot of the already rendered guide. Android handles all scrolling
  // and selection locally. No network requests, stream URLs or native JS interface.
  function liveSearch(){
    const fields=document.querySelectorAll('input[type="search"],input[placeholder],input[aria-label]');
    let fallback=null;
    for(const input of fields){
      if(input.closest('[role=dialog]')||!textInput(input)||!valid(input))continue;
      if(/cana(?:l|is)|channel/i.test([input.placeholder,input.getAttribute('aria-label')].join(' ')))return input;
      if(input.type==='search'&&!input.closest('header,nav,[role=banner]'))fallback=input;
    }
    return fallback;
  }
  function liveSearchKeys(a,dir){
    if(!doc().hasAttribute('data-tv-live')||screenNode||modal()||document.fullscreenElement)return false;
    if(a&&textInput(a)&&a===liveSearch()){
      if(dir==='down'){
        const first=firstGuideItem(true);
        if(first)focus(first);
        return true;
      }
      if(dir==='up')return focus(liveButton());
      return false;
    }
    if(dir==='down'&&a&&a.matches('button,a,[role=tab]')&&a===liveButton()){
      const field=liveSearch();
      if(field)return focus(field);
    }
    return false;
  }
  function guideStep(a,dir,repeat,burst=false){
    if(a&&!repeat&&(textInput(a)||dir==='down'&&a.closest('nav,header,[role=banner]'))&&liveSearchKeys(a,dir))return true;
    if(!a||textInput(a)||screenNode)return false;
    if(!doc().hasAttribute('data-tv-live')){
      const candidate=a.closest('.overflow-y-auto [role=button].group');
      if(!candidate||!candidate.closest('.overflow-y-auto').querySelector('[role=button].group ~ [role=button].group')||!liveButton())return false;
    }
    const row=rowIn(a),box=row&&guideBox(row);
    if(modal())return false;
    if(!box){
      if(dir==='down'&&a===liveButton())return switchColumn(true);
      if(dir==='left'&&(isWatch(a)||isFull(a)||a.matches('video,iframe'))&&channelMemory)return switchColumn(true);
      return false;
    }
    const isChannel=!row.matches('button.text-left,[data-category-id]');
    if(dir==='left'||dir==='right'){
      if(repeat)return true;
      if(dir==='left'&&isChannel)return switchColumn(false);
      if(dir==='right'&&!isChannel)return switchColumn(true);
      if(dir==='left'&&!isChannel){const search=liveSearch();if(search)return focus(search);const ar=rect(row), br=box.getBoundingClientRect();if(ar){const options=liveTargets()||[];let best=null,cost=Infinity;for(const e of options){if(e===row||e.closest(column)||!valid(e)||!visible(e))continue;const r=rect(e);if(!r||r.right>br.left+4||r.bottom<=ar.top||r.top>=ar.bottom)continue;const d=br.left-r.right;if(d<cost){cost=d;best=e;}}if(best)return focus(best);}return false;}
      if(dir==='right'&&isChannel){
        const action=outsideGuideControls().find(e=>(isWatch(e)||isFull(e))&&valid(e)&&visible(e));
        if(action)return focus(action);
        const media=mainVideo(null)||playerFrame();if(media&&valid(media)&&visible(media)){if(media.tabIndex<0)media.tabIndex=0;return focus(media);}
      }
      return false;
    }
    const kind=rowSelector(row),now=performance.now();
    if(!repeat||dir!==heldDir||holdBox!==box){
      stopRepeat(false,burst);heldSince=now;heldDir=dir;holdBox=box;holdKind=kind;
      lastGuide=now;advanceGuide(box,kind,row,dir,1,false,burst);
      holdTimer=setTimeout(guideTick,280);return true;
    }
    // A single scheduler drives a hold, not the WebView's sometimes very large event queue.
    if(!pending&&now-lastGuide>=85&&now-heldSince<280){pending=requestAnimationFrame(()=>{pending=0;if(!heldDir||holdBox!==box)return;lastGuide=performance.now();const current=rowIn(document.activeElement);if(current)advanceGuide(box,kind,current,dir,1,true);});}
    return true;
  }
  addEventListener('blur',()=>stopRepeat());document.addEventListener('visibilitychange',()=>{if(document.hidden)stopRepeat();});document.addEventListener('pointerdown',()=>{staleAnchor=null;if(tapTimer||fastRow)stopRepeat();},true);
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
    if(horizontal&&row){const before=row.scrollLeft;row.scrollBy({left:sign*Math.max(120,row.clientWidth*.65),behavior:'instant'});if(row.scrollLeft!==before)return true;
      for(const e of candidates(scope)){if(e===a||row.contains(e)||!valid(e)||!visible(e))continue;const b=rect(e);if(!b)continue;const dx=((b.left+b.right)/2-ax)*sign,dy=Math.abs((b.top+b.bottom)/2-ay);if(dx<5)continue;const cost=dx+dy*4;if(cost<score){score=cost;best=e;}}if(best)return focus(best);}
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
    staleAnchor=null;
    if(tapTimer||fastRow)stopRepeat();
    rememberRow(e.target);
    focusMemory=(e.target===channel?channelMemory:e.target===category?categoryMemory:token(e.target))||focusMemory;
    if(focused&&focused!==e.target)focused.classList.remove('webtv-focused');
    if(e.target.matches&&e.target.matches(SELECT)){focused=e.target;e.target.classList.add('webtv-focused');}
  },true);
  document.addEventListener('keydown',ev=>{
    if(ev.defaultPrevented)return;
    if(ev.target&&ev.target.closest&&ev.target.closest('[role=combobox],[role=slider],[role=spinbutton]')&&(ev.key.startsWith('Arrow')||ev.key==='Enter'||ev.key==='Escape'))return;
    const direction={ArrowLeft:'left',ArrowRight:'right',ArrowUp:'up',ArrowDown:'down'}[ev.key];
    // Once a TV guide hold is active, ignore native repeat bursts before doing any DOM work.
    if(FAST_TV&&ev.repeat&&direction&&heldDir===direction&&holdBox&&holdBox.isConnected&&isFastChannel(fastRow||rowIn(document.activeElement))){
      ev.preventDefault();ev.stopImmediatePropagation();return;
    }
    const burst=!ev.repeat&&direction===tapDir&&tapAnchor===document.activeElement&&
      performance.now()<tapUntil&&!document.fullscreenElement&&!screenNode&&!modal()&&
      (!fastRow||(fastBox.contains(tapAnchor)&&currentCursor()));
    const confirmRow=(ev.key==='Enter'||ev.key==='Select')&&fastRow;
    if(!burst&&(!ev.repeat||heldDir!==direction))stopRepeat(true);
    // A refreshed list may remove the highlighted channel before OK arrives.
    if(direction)staleAnchor=null;
    if((confirmRow&&document.activeElement!==confirmRow)||
       ((ev.key==='Enter'||ev.key==='Select')&&staleAnchor&&staleAnchor===document.activeElement)){
      ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;return;
    }
    if(direction&&!document.fullscreenElement&&
       guideStep(burst&&fastRow||document.activeElement,direction,ev.repeat,burst)){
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
      if(FAST_TV&&a&&a===channel&&channelMemory&&channelMemory.channelName&&
         channelKey(a)!==channelMemory.channelName&&!modal()&&!screenNode){
        // React reused the focused node. Require a fresh selection.
        ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;return;
      }
      const m=modal();if(m&&(!a||!m.contains(a))){const target=Array.from(m.querySelectorAll(SELECT)).find(e=>isWatch(e)&&valid(e))||candidates(m).find(e=>valid(e)&&visible(e));if(target){focus(target);a=target;}else{ev.preventDefault();consumedEnter=true;return;}}
      if(!a){ev.preventDefault();consumedEnter=true;focus(first());return;}
      // Some Fire OS WebViews report D-pad OK as Enter without generating a DOM click.
      // Activate semantic controls once for the genuine key event and prevent duplicate native activation.
      if(!textInput(a)&&!a.matches('video,iframe')&&a.matches('button,a[href],input,[role=button],[role=link],[role=tab],[role=menuitem],[tabindex]')){
        ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;
        if(!ev.repeat){
          if(doc().hasAttribute('data-tv-live')&&a.matches('button.text-left')&&a.closest(column)){
            const previouslySelected=a.getAttribute('aria-pressed')==='true'||a.getAttribute('aria-selected')==='true'||a.getAttribute('aria-current')==='true';
            category=a;categoryMemory=token(a);
            if(!previouslySelected){channel=null;channelMemory=null;const old=firstGuideItem(true);if(old&&old.closest(column))old.closest(column).scrollTop=0;}
          }
          a.click();
        }
      }
    }
  },true);
  document.addEventListener('keyup',ev=>{
    if(ev.key==='ArrowUp'||ev.key==='ArrowDown')releaseGuide(ev.key==='ArrowUp'?'up':'down');
    if((ev.key==='Enter'||ev.key==='Select')&&consumedEnter){ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=false;}
  },true);
  window.__webtvBack=function(){
    stopRepeat();
    if(mediaErrorPanel){hideMediaError(true);if(screenNode)leaveCinema();return true;}
    if(document.fullscreenElement){document.exitFullscreen().catch(()=>{});return true;}
    armedUntil=0;
    if(screenNode){leaveCinema();return true;}
    const m=modal();if(!m)return false;
    const close=Array.from(m.querySelectorAll('button,[role=button]')).find(e=>valid(e)&&/^(?:fechar|close|cancelar|cancel|voltar)(?:\b|$)|^[×✕]$/i.test((e.getAttribute('aria-label')||e.getAttribute('title')||e.textContent||'').trim()));
    if(close){clearDetail();close.click();return true;}
    return false;
  };
  window.__webtvMediaPlaying=function(){
    if(document.fullscreenElement)return true;
    if(Array.from(document.querySelectorAll('video,audio')).some(v=>!v.paused&&!v.ended))return true;
    return Array.from(document.querySelectorAll('iframe')).some(e=>{const r=rect(e);return r&&r.width>220&&r.height>120&&visible(e);});
  };
  window.__webtvPlayPause=function(){
    const v=mainVideo(screenNode,true);
    if(v){if(v.paused)v.play().catch(()=>{});else v.pause();return true;}return false;
  };
  // Keep the original player and its controls mounted, even for cross-origin frames.
  let screenNode=null,screenMedia=null,originalFocus=null,originalFocusToken=null,outer=[],armedUntil=0,armedAt=0,armedControl=null,queued=false,previousFrame=null,previousSrc='';
  let sessionActive=false,dismissed=null,previousVideo=null,previousVideoSrc='',playChanged=false,selectionAt=0,endedAt=0;
  const stamp=v=>v?(v.currentSrc||v.getAttribute('src')||v.src||''):'';
  const playbackRoute=()=>/(?:^|[\/#])(?:watch|player|play|assistir|reproduzir|episodio|episode)(?:[\/#?]|$)/i.test(location.pathname+location.hash);
  function cancelCinemaIntent(){sessionActive=false;armedUntil=0;dismissed=null;previousVideo=null;selectionAt=0;endedAt=0;clearTimeout(retryTimer);retryTimer=0;}
  function renewIntent(e){clearTimeout(retryTimer);retryTimer=0;retryDelay=150;sessionActive=true;armedAt=Date.now();armedUntil=armedAt+90000;if(e)armedControl=token(e);queuePlayer();}
  function replaceCinema(){const restore=originalFocusToken;leaveCinema(false);originalFocusToken=restore;previousVideo=null;previousFrame=null;playChanged=true;if(sessionActive)renewIntent(null);}
  function leaveCinema(manual=true){
    clearTimeout(retryTimer);retryTimer=0;
    armedUntil=0;
    if(!screenNode)return;
    if(manual)dismissed={media:screenMedia,src:stamp(screenMedia),container:screenNode};
    screenNode.removeAttribute('data-tv-screen');
    outer.forEach(e=>e.removeAttribute('data-tv-outer'));outer=[];
    doc().removeAttribute('data-tv-cinema');screenNode=null;screenMedia=null;
    if(manual){const restore=resolve(originalFocusToken)||resolve(channelMemory)||resolve(focusMemory)||first();if(restore)focus(restore);originalFocus=null;originalFocusToken=null;armedControl=null;}
  }
  let retryTimer=0,retryDelay=200;
  function retryPlayer(){
    if(retryTimer||screenNode||Date.now()>=armedUntil)return;
    const untilFrame=1800-(Date.now()-armedAt);const delay=untilFrame>0?Math.min(retryDelay,Math.max(100,untilFrame)):retryDelay;
    retryTimer=setTimeout(()=>{retryTimer=0;queuePlayer();},delay);
    retryDelay=Math.min(2000,retryDelay*2);
  }
  function markedPreview(e){const a=e.closest('[data-preview],[data-trailer],[data-teaser],[class*="preview" i],[class*="trailer" i],[id*="preview" i],[id*="trailer" i]');return !!a||[e.title,e.getAttribute('aria-label'),e.getAttribute('src')].some(t=>previewWords.test(t||''));}
  function shortPreview(v){return markedPreview(v)||v.tagName==='VIDEO'&&(Number.isFinite(v.duration)&&v.duration>0&&v.duration<15||v.muted&&v.autoplay&&v.loop);}
  function isDismissed(v){return dismissed&&dismissed.media===v&&dismissed.src===stamp(v);}
  function eligibleAuto(v){return !isDismissed(v)&&(!previousVideo||v!==previousVideo||stamp(v)!==previousVideoSrc||playChanged||!v.paused&&Date.now()-armedAt>4000);}
  function mainVideo(scope,allowAudio=false,allowPaused=true){
    const nodes=Array.from((scope||document).querySelectorAll(allowAudio?'video,audio':'video'));
    if(scope&&scope.matches&&scope.matches(allowAudio?'video,audio':'video'))nodes.unshift(scope);
    const useful=nodes.filter(v=>!shortPreview(v)&&valid(v)&&playerVisible(v)&&(!v.ended)&& (allowPaused||!v.paused));
    useful.sort((a,b)=>Number(a.paused)-Number(b.paused)||((b.clientWidth*b.clientHeight)-(a.clientWidth*a.clientHeight)));
    return useful[0]||null;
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
      if(markedPreview(e)||!valid(e)||!playerVisible(e)||((!e.src||e.src==='about:blank')&&!(e.hasAttribute('srcdoc')&&e.closest('[data-player],[data-media-player]')))||e.closest('aside,[data-ad-slot],[data-ad-unit]'))continue;
      const r=rect(e);
      if(r.width>=300&&r.height>=155&&r.width*r.height>area){area=r.width*r.height;best=e;}
    }
    return best;
  }
  function cinema(media,manual){
    if(!media||screenNode||document.fullscreenElement||!media.isConnected)return false;
    if(shortPreview(media)||(!manual&&Date.now()>armedUntil))return false;
    if(!manual&&(isDismissed(media)||media.tagName==='VIDEO'&&(media.paused||!eligibleAuto(media))))return false;
    const dialog=modal();
    if(!manual&&dialog&&!dialog.contains(media)&&visible(dialog))return false;
    const wrap=media.closest('[data-player],.video-js,.plyr,.jwplayer,.artplayer-app,.vds-player,.shaka-video-container,.aspect-video,[data-media-player]');
    const parent=media.parentElement;
    const container=wrap||(parent&&parent!==document.body&&parent.querySelector('button,[role=slider]')&&parent.clientHeight<=media.clientHeight+90?parent:media);
    if(container===document.body||container===doc())return false;
    originalFocus=document.activeElement;originalFocusToken=originalFocusToken||token(originalFocus)||armedControl;
    clearTimeout(retryTimer);retryTimer=0;
    screenNode=container;screenMedia=media;armedUntil=0;sessionActive=true;dismissed=null;
    for(let p=container.parentElement;p&&p!==doc();p=p.parentElement){p.setAttribute('data-tv-outer','');outer.push(p);}
    doc().setAttribute('data-tv-cinema','');container.setAttribute('data-tv-screen','');
    if(media.tagName==='VIDEO'&&container===media)media.controls=true;
    if(media.tabIndex<0)media.tabIndex=0;try{media.focus({preventScroll:true});}catch(_){media.focus();}
    return true;
  }
  function queuePlayer(){
    if(queued||Date.now()>armedUntil||screenNode)return;
    queued=true;
    requestAnimationFrame(()=>{
      queued=false;if(screenNode||Date.now()>armedUntil)return;
      const videos=Array.from(document.querySelectorAll('video')).filter(v=>!v.paused&&!v.ended&&!shortPreview(v)&&eligibleAuto(v)&&v.clientWidth>=250&&valid(v)&&playerVisible(v)&&(v.duration===Infinity||Number.isFinite(v.duration)&&v.duration>=15));
      videos.sort((a,b)=>Number(b!==previousVideo)-Number(a!==previousVideo)||b.clientWidth*b.clientHeight-a.clientWidth*a.clientHeight);const v=videos[0];
      if(v){if(!cinema(v,false))retryPlayer();return;}
      const f=playerFrame();
      // Give the intended HTML player time to mount. Never enlarge an identified preview frame.
      if(f&&!isDismissed(f)&&Date.now()-armedAt>=1800&&(f!==previousFrame||f.src!==previousSrc||f.closest('[data-player],[data-media-player]')))cinema(f,false);
      retryPlayer();
    });
  }
  // A playback session survives episode changes. Back suppresses only the same media.
  function arm(ev){
    if(window.top!==window)return;
    const e=ev.target.closest&&ev.target.closest('button,a,[role=button],[data-episode],[data-episode-id],[data-episode-number],[tabindex]:not([tabindex="-1"]),[onclick]');
    if(!e)return;
    const row=doc().hasAttribute('data-tv-live')&&e.closest(channels+', [data-channel-id]');
    const liveChoice=row&&e===row || doc().hasAttribute('data-tv-live')&&e.matches('.overflow-y-auto button:not(.text-left)')&&!isFull(e);
    const episode=isEpisode(e);
    if(!isWatch(e)&&!episode&&!liveChoice){
      if((e.closest('nav,header')&&!e.closest(dialogSelector))||/^(fechar|voltar|cancelar|trailer)$/i.test(e.title||e.getAttribute('aria-label')||labelOf(e))){if(!screenNode)cancelCinemaIntent();}
      else if(/^(episódios?|temporadas?)$/i.test(e.title||e.getAttribute('aria-label')||labelOf(e))&&!screenNode)armedUntil=0;
      else if(sessionActive&&!markedPreview(e)&&!e.closest('nav,header')&&!isFull(e))selectionAt=Date.now();
      return;
    }
    previousVideo=mainVideo(null,false,false);previousVideoSrc=stamp(previousVideo);playChanged=false;
    previousFrame=playerFrame();previousSrc=previousFrame?previousFrame.src:'';dismissed=null;
    renewIntent(e);
  }
  document.addEventListener('click',arm,true);
  function mediaStarted(ev){
    const v=ev.target;
    if(window.top!==window||v.tagName!=='VIDEO'||shortPreview(v)||v.clientWidth<250||!valid(v)||!playerVisible(v)||v.paused||v.ended)return;
    if(isDismissed(v))return;
    if(!sessionActive&&Date.now()>armedUntil&&!playbackRoute())return;
    if(dismissed&&Date.now()>armedUntil&&!playbackRoute()&&v!==dismissed.media&&!(dismissed.container&&dismissed.container.contains(v))&&Date.now()-selectionAt>20000&&Date.now()-endedAt>90000)return;
    playChanged=true;
    if(screenNode){if(screenNode.contains(v)){screenMedia=v;return;}replaceCinema();}
    if(Date.now()>armedUntil)renewIntent(null);else queuePlayer();
  }
  document.addEventListener('ended',ev=>{if(sessionActive&&(ev.target===screenMedia||dismissed&&ev.target===dismissed.media))endedAt=Date.now();},true);
  document.addEventListener('playing',mediaStarted,true);
  document.addEventListener('loadedmetadata',mediaStarted,true);
  document.addEventListener('load',ev=>{
    const f=ev.target;if(f.tagName!=='IFRAME'||window.top!==window||markedPreview(f)||isDismissed(f))return;
    if(screenNode&&screenNode.contains(f)){screenMedia=f;return;}
    if(armedUntil>Date.now()||(sessionActive||playbackRoute())&&f!==previousFrame&&f.closest('[data-player],[data-media-player]')&&playerVisible(f)){previousFrame=null;if(Date.now()>armedUntil)renewIntent(null);else queuePlayer();}
  },true);
  // Preserve only an explicit Watch action across a same-site document navigation.
  const intentKey='__seeYouWatchOnce';
  if(window.top===window){
    addEventListener('pagehide',()=>{
      try{
        if(armedUntil>Date.now()||sessionActive&&screenNode)sessionStorage.setItem(intentKey,String(Math.max(armedUntil,Date.now()+90000)));
        else sessionStorage.removeItem(intentKey);
      }catch(_){}
      armedUntil=0;
    });
    try{
      const until=Number(sessionStorage.getItem(intentKey));
      sessionStorage.removeItem(intentKey);
      if(until>Date.now()&&until<=Date.now()+90000&&document.referrer&&new URL(document.referrer).origin===location.origin){
        sessionActive=true;armedAt=Date.now();armedUntil=until;queuePlayer();
      }
    }catch(_){}
  }
  addEventListener('popstate',()=>{if(screenNode)leaveCinema();cancelCinemaIntent();scheduleCatalogRestore();});
  addEventListener('pageshow',e=>{if(e.persisted)scheduleCatalogRestore();});
  window.__webtvScreen=()=>{
    if(screenNode){leaveCinema();return true;}
    return cinema(mainVideo(null)||playerFrame(),true);
  };
  let mediaErrorPanel=null,failedMedia=null;
  function hideMediaError(restore){if(mediaErrorPanel){mediaErrorPanel.remove();mediaErrorPanel=null;}const v=failedMedia;failedMedia=null;if(restore&&v&&v.isConnected){const target=resolve(armedControl)||resolve(channelMemory)||first();if(target)focus(target);}}
  addEventListener('error',ev=>{
    const v=ev.target;if(window.top!==window||!v||v.tagName!=='VIDEO'||shortPreview(v)||!v.error||(!screenNode&&Date.now()>armedUntil)||!playerVisible(v)||mediaErrorPanel)return;
    failedMedia=v;const panel=document.createElement('div');panel.className='webtv-media-error';panel.setAttribute('role','dialog');panel.setAttribute('aria-modal','true');
    const msg=document.createElement('div');msg.textContent='Não foi possível reproduzir este vídeo.';panel.append(msg);
    const retry=document.createElement('button');retry.textContent='Tentar novamente';retry.onclick=()=>{hideMediaError(false);armedAt=Date.now();armedUntil=armedAt+45000;try{v.load();v.play().catch(()=>{});}catch(_){};queuePlayer();};
    const back=document.createElement('button');back.textContent='Voltar';back.onclick=()=>{hideMediaError(true);if(screenNode)leaveCinema();armedUntil=0;};
    panel.append(retry,back);document.body.append(panel);mediaErrorPanel=panel;focus(retry);
  },true);
  addEventListener('playing',ev=>{if(failedMedia===ev.target)hideMediaError(false);},true);
  if(FAST_TV){
    let serial=0, table=null, pending=null;
    let requestedGroup='', requestedAt=0;
    const clean=(s,max=112)=>String(s||'').replace(/\s+/g,' ').trim().slice(0,max);
    const catName=e=>{
      const label=clean(e.getAttribute('aria-label')||e.firstElementChild&&e.firstElementChild.textContent);
      return (label||clean(e.textContent)).replace(/^canais\s*\|\s*/i,'');
    };
    const nameOf=e=>clean(e.firstElementChild&&e.firstElementChild.classList.contains('w-64')?
      e.firstElementChild.textContent:e.getAttribute('aria-label')||e.getAttribute('title')||
      (e.querySelector('[data-channel-name],.text-sm.font-semibold')||e).textContent);
    const identity=e=>[e.getAttribute('data-channel-id')||e.getAttribute('data-id')||e.id||'',nameOf(e)].join('\n');
    function nowPlaying(row){
      const cell=row.children[1];
      if(!cell)return '';
      const block=cell.querySelector('[aria-current="true"],[data-current="true"]')||cell.firstElementChild||cell;
      const lines=block.querySelectorAll('p');
      return clean(lines.length?[lines[0].textContent,lines[1]&&lines[1].textContent].filter(Boolean).join('  ·  '):block.textContent,130);
    }
    function available(){
      return doc().hasAttribute('data-tv-live')&&!screenNode&&!document.fullscreenElement&&!modal()&&
        !document.hidden&&(!document.querySelector('[data-tv-screen]'));
    }
    const usable=e=>e&&e.isConnected&&!e.hidden&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&
      e.getAttribute('aria-hidden')!=='true'&&!e.closest('[hidden],[inert],[aria-hidden=true]');
    function setSearch(s){
      const input=liveSearch();
      if(!input||input.readOnly)return false;
      if(input.value!==s){
        Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(input,s);
        input.dispatchEvent(new Event('input',{bubbles:true}));
        input.dispatchEvent(new Event('change',{bubbles:true}));
      }
      return true;
    }
    function readGuide(){
      const input=liveSearch();
      let rows=Array.from(document.querySelectorAll(channelCandidates)).filter(usable);
      if(!rows.length){
        const first=firstGuideItem(true);
        const box=first&&guideBox(first);
        if(box)rows=Array.from(box.querySelectorAll(rowSelector(first))).filter(usable);
      }
      const cats=Array.from(document.querySelectorAll('.overflow-y-auto button.text-left,[data-tv-guide] button.text-left,[data-category-id]')).filter(usable);
      // Don't hide a loader, login prompt or unrecognized layout with an empty overlay.
      if(!rows.length&&!input)return null;
      if(!rows.length&&!cats.length&&!input.value)return null;
      if(rows.length>4000||cats.length>300)return {state:'unsupported'};
      const groupNames=cats.map(catName);
      let active=cats.findIndex(c=>c.matches('[aria-current=true],[aria-selected=true],[aria-pressed=true],[data-state=active]'));
      if(active<0)active=groupNames.indexOf(requestedGroup);
      if(active<0)active=cats.indexOf(category);
      if(requestedGroup&&Date.now()-requestedAt<2400&&
        (active>=0&&groupNames[active]!==requestedGroup||!rows.length))return null;
      const entries=rows.map(row=>[nameOf(row),nowPlaying(row)]);
      if(rows.length&&!entries[0][0])return {state:'unsupported'};
      table={serial:++serial,rows,cats,groupNames,keys:rows.map(identity)};
      pending=null;
      return {state:'ready',serial,groups:groupNames,active:Math.max(0,active),items:entries,term:input?clean(input.value,80):''};
    }
    window.__tvGuide=(op,version,index,term)=>{
      if(op==='release'){
        table=pending=null;
        return true;
      }
      if(op==='menu'){
        table=pending=null;
        return available()&&focus(liveButton());
      }
      if(!available())return null;
      if(op==='read')return readGuide();
      if(!table||version!==table.serial)return {state:'stale'};
      if(op==='search'){
        const query=clean(term,80);
        return {state:setSearch(query)?'changed':'local'};
      }
      if(op==='category'){
        const target=table.cats[index];
        if(!usable(target)||catName(target)!==table.groupNames[index]||!valid(target))return {state:'stale'};
        const field=liveSearch();
        if(field&&field.value)setSearch('');
        if(!usable(target)||catName(target)!==table.groupNames[index])return {state:'stale'};
        requestedGroup=catName(target);requestedAt=Date.now();
        channel=channelMemory=null;
        category=target;categoryMemory=token(target);
        target.click();
        return {state:'changed'};
      }
      if(op==='prepare'){
        const row=table.rows[index];
        if(!usable(row)||identity(row)!==table.keys[index]||!valid(row))return {state:'stale'};
        stopRepeat();
        if(row.tabIndex<0)row.tabIndex=0;
        row.focus({preventScroll:true});
        if(!usable(row)||document.activeElement!==row||identity(row)!==table.keys[index])return {state:'stale'};
        pending={row,key:table.keys[index],at:Date.now()};
        table=null;
        return {state:'prepared'};
      }
      return null;
    };
    // Preserve WebView's user activation. Android forwards one Enter pair after
    // prepare. Recheck the same element even if the page renders between the two.
    window.addEventListener('keydown',ev=>{
      if(!pending)return;
      const choice=pending;pending=null;
      if(ev.key!=='Enter'&&ev.key!=='Select')return;
      ev.preventDefault();ev.stopImmediatePropagation();consumedEnter=true;
      if(!ev.repeat&&Date.now()-choice.at<2000&&available()&&document.activeElement===choice.row&&
         usable(choice.row)&&identity(choice.row)===choice.key&&valid(choice.row))choice.row.click();
    },true);
  }
  let pointerBox=null;
  window.__webtvPointerScroll=function(x,y,dir,force=false,speed=1){const xx=Math.max(1,Math.min(innerWidth-2,x*innerWidth)),yy=Math.max(1,Math.min(innerHeight-2,y*innerHeight)),e=document.elementFromPoint(xx,yy);let box=guideBox(e);
    if(!box)for(let p=e;p&&p!==document.body;p=p.parentElement){if(p.scrollHeight>p.clientHeight+4&&/auto|scroll/.test(getComputedStyle(p).overflowY)){box=p;break;}}
    if(!box&&pointerBox&&pointerBox.isConnected){const r=pointerBox.getBoundingClientRect();if(xx>=r.left&&xx<=r.right&&yy>=r.top-12&&yy<=r.bottom+12)box=pointerBox;}
    if(box){pointerBox=box;const r=box.getBoundingClientRect(),margin=Math.min(90,Math.max(32,r.height*.2));if(force||dir>0&&yy>=r.bottom-margin||dir<0&&yy<=r.top+margin){box.scrollTop+=dir*Math.max(110,box.clientHeight*.32)*Math.min(3,speed);return true;}return false;}
    pointerBox=null;if(force){window.scrollBy(0,dir*160);return true;}return false;};
  // Install on document start and once DOM is ready on browsers without early injection.
  install();scheduleCatalogRestore();document.addEventListener('DOMContentLoaded',()=>{install();viewport();scheduleCatalogRestore();if(!initial){const e=first();if(e){initial=true;focus(e);}}},{once:true});
  if(document.readyState!=='loading'){const e=first();if(!initial&&e){initial=true;focus(e);}}
})();

