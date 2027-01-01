(function(){
  'use strict';
  if(window.__internetVideo)return;
  // Work with the existing decoder and controls. No reparenting, source changes or Java bridge.
  const frame=window!==window.top, marker='data-internet-tv-', prefix='internet-tv:fit:';
  const wrappers='[data-player],[data-media-player],.video-js,.jwplayer,.plyr,.html5-video-player,.shaka-video-container,.artplayer-app,.vds-player,.dplayer,.clappr-player,[data-player-container]';
  const excluded='aside,[data-ad-slot],[data-ad-unit],.adsbygoogle,[id^="google_ads_iframe"],[aria-hidden="true"]';
  const controls='a[href],input,select,textarea,[contenteditable=true],[role=slider],button,[role=button]';
  const modes=['contain','cover','fill'];
  let active=null,media=null,parents=[],mode=0,watch=null,style=null,press=null,queued=false;
  function nativeFull(){return document.fullscreenElement||document.webkitFullscreenElement;}
  function install(){
    if(style&&style.isConnected)return;
    style=document.createElement('style');
    style.textContent=
      '[data-internet-tv-outer]{transform:none!important;filter:none!important;perspective:none!important;contain:none!important;will-change:auto!important;clip:auto!important;clip-path:none!important;overflow:visible!important;isolation:auto!important;opacity:1!important;z-index:2147483646!important}'+
      'html[data-internet-tv-open],html[data-internet-tv-open] body{overflow:hidden!important;overscroll-behavior:none!important}'+
      '[data-internet-tv-screen]{position:fixed!important;top:0!important;left:0!important;right:auto!important;bottom:auto!important;box-sizing:border-box!important;width:100vw!important;height:100vh!important;min-width:0!important;min-height:0!important;max-width:none!important;max-height:none!important;margin:0!important;padding:0!important;border:0!important;clip:auto!important;clip-path:none!important;transform:none!important;aspect-ratio:auto!important;z-index:2147483647!important;background:#000!important;overflow:hidden!important}'+
      '[data-internet-tv-screen] video[data-internet-tv-media]{position:absolute!important;left:0!important;top:0!important;width:100%!important;height:100%!important;max-width:none!important;max-height:none!important;margin:0!important;transform:none!important}'+
      'video:fullscreen,:fullscreen video{object-fit:contain!important;object-position:center!important}'+
      'video[data-internet-tv-fit]{object-fit:contain!important;object-position:center!important}'+
      'video:-webkit-full-screen{object-fit:contain!important;object-position:center!important}';
    (document.head||document.documentElement).appendChild(style);
  }
  function improve(v){
    if(!v||v.tagName!=='VIDEO'||v===media||v.closest(excluded))return;
    const s=getComputedStyle(v);
    if(s.objectFit==='cover'&&v.clientWidth>=180&&v.clientHeight>=95){
      install();v.setAttribute(marker+'fit','');
    }
  }
  function visible(e){
    if(e.closest(excluded))return null;
    const r=e.getBoundingClientRect(),w=Math.min(innerWidth,r.right)-Math.max(0,r.left),h=Math.min(innerHeight,r.bottom)-Math.max(0,r.top);
    if(w<Math.min(innerWidth*.5,170)||h<Math.min(innerHeight*.45,95))return null;
    const s=getComputedStyle(e);
    if(s.visibility!=='visible'||s.opacity==='0')return null;
    if(e.tagName==='IFRAME'&&(!e.src&&!e.hasAttribute('srcdoc')||/doubleclick\.net|googlesyndication\.com|\/recaptcha\//i.test(e.src)))return null;
    return {r:r,area:w*h};
  }
  // Evaluate bounds only on explicit commands. The menu may choose a visible player away from the pointer.
  function choose(x,y,any){
    x=Math.max(0,Math.min(innerWidth-1,Math.round(x*innerWidth)));
    y=Math.max(0,Math.min(innerHeight-1,Math.round(y*innerHeight)));
    const hit=document.elementFromPoint(x,y);
    if(!any&&hit&&hit.closest(controls)&&hit.tagName!=='VIDEO')return null;
    let best=null,rank=-1;
    for(const e of document.querySelectorAll('video,iframe')){
      const b=visible(e);if(!b)continue;
      const r=b.r,under=x>=r.left&&x<r.right&&y>=r.top&&y<r.bottom;
      if(!under&&!any)continue;
      let score=b.area;
      if(under)score*=2;
      if(e===hit)score*=2;
      if(e.tagName==='VIDEO')score*=e.paused?1.5:6;
      if(score>rank){best=e;rank=score;}
    }
    return best;
  }
  function tell(child,value){
    // Commands only travel down to the chosen frame. Never read its DOM or pass page data.
    try{if(child.contentWindow)child.contentWindow.postMessage(prefix+value,'*');}catch(_){}
  }
  let saved=[],addedControls=false;
  function override(e,k,v){
    saved.push([e,k,e.style.getPropertyValue(k),e.style.getPropertyPriority(k),v]);
    e.style.setProperty(k,v,'important');
  }
  function restore(){
    for(const [e,k,v,p,set] of saved){
      if(e.style.getPropertyValue(k)===set&&e.style.getPropertyPriority(k)==='important'){
        if(v)e.style.setProperty(k,v,p);else e.style.removeProperty(k);
      }
    }
    saved=[];
  }
  function fit(){
    if(!media)return;
    if(media.tagName==='IFRAME'){tell(media,mode);return;}
    restore();
    override(media,'object-fit',modes[mode]);override(media,'object-position','50% 50%');
  }
  function leave(){
    if(!active)return false;
    if(watch){watch.disconnect();watch=null;}
    if(media.tagName==='IFRAME')tell(media,-1);
    restore();
    if(addedControls){media.controls=false;addedControls=false;}
    for(const p of parents)p.removeAttribute(marker+'outer');
    parents=[];active.removeAttribute(marker+'screen');media.removeAttribute(marker+'media');
    document.documentElement.removeAttribute(marker+'open');active=media=null;
    return true;
  }
  function expand(e){
    if(!e||nativeFull()||!e.isConnected)return false;
    if(media===e){fit();return true;}
    leave();install();
    const wrapper=e.tagName==='VIDEO'&&e.closest(wrappers);
    active=wrapper&&wrapper!==document.body&&wrapper!==document.documentElement?wrapper:e;
    media=e;
    if(active===e&&e.tagName==='VIDEO'&&!e.controls){addedControls=true;e.controls=true;}
    for(let p=active.parentElement;p;p=p.parentElement){parents.push(p);p.setAttribute(marker+'outer','');}
    document.documentElement.setAttribute(marker+'open','');
    active.setAttribute(marker+'screen','');e.setAttribute(marker+'media','');fit();
    // Only observe the direct chain while open. A replaced player must release the page.
    watch=new MutationObserver(function(){if(active&&(!active.isConnected||!media.isConnected||!active.contains(media)))leave();});
    for(let p=e.parentElement;p;p=p.parentElement)watch.observe(p,{childList:true});
    if(e.tagName==='VIDEO'&&press&&press.v===e&&press.playing&&e.paused&&!e.ended&&performance.now()-press.at<1000){
      try{const result=e.play();if(result)result.catch(function(){});}catch(_){}
    }
    press=null;
    return true;
  }
  function command(action,x,y){
    if(action==='exit')return leave();
    if(nativeFull())return true;
    if(action==='toggle'&&active)return leave();
    if(action==='menu'&&active)return leave();
    if(typeof action==='number'&&modes[action]){
      mode=action;
      if(active){fit();return true;}
    }else if(action!=='toggle'&&action!=='menu')return false;
    return expand(choose(x,y,action!=='toggle'));
  }
  window.__internetVideo=command;
  document.addEventListener('playing',function(ev){improve(ev.target);},true);
  function remember(ev){
    const t=ev.target;
    if(!t||!t.closest||t.closest(controls))return;
    const w=t.closest(wrappers),v=t.tagName==='VIDEO'?t:w&&w.querySelector('video');
    if(v)press={v:v,playing:!v.paused&&!v.ended,at:performance.now()};
  }
  document.addEventListener('touchstart',remember,{capture:true,passive:true});
  document.addEventListener('mousedown',remember,true);
  document.addEventListener('dblclick',function(ev){
    if(!ev.isTrusted||ev.defaultPrevented||nativeFull()||ev.target.closest(controls))return;
    if(command('toggle',ev.clientX/innerWidth,ev.clientY/innerHeight)){ev.preventDefault();ev.stopImmediatePropagation();}
  },true);
  document.addEventListener('load',function(ev){if(ev.target===media&&media.tagName==='IFRAME')fit();},true);
  function fullscreen(){if(nativeFull()){leave();install();}}
  document.addEventListener('fullscreenchange',fullscreen);
  document.addEventListener('webkitfullscreenchange',fullscreen);
  window.addEventListener('pagehide',leave);
  window.addEventListener('popstate',leave);
  if(frame){
    let requested=-1;
    function apply(){
      queued=false;
      if(requested<0||nativeFull())return;
      mode=requested;expand(choose(.5,.5,true));
    }
    function schedule(){if(!queued&&requested>=0){queued=true;requestAnimationFrame(apply);}}
    window.addEventListener('message',function(ev){
      if(ev.source!==parent||typeof ev.data!=='string'||ev.data.indexOf(prefix)!==0)return;
      const value=ev.data.slice(prefix.length);
      if(!/^(?:-1|[012])$/.test(value))return;
      requested=Number(value);
      if(requested<0)leave();else schedule();
    });
    document.addEventListener('playing',schedule,true);
    document.addEventListener('loadedmetadata',schedule,true);
    window.addEventListener('resize',schedule);
  }
  if(document.readyState!=='loading')for(const v of document.querySelectorAll('video'))if(!v.paused)improve(v);
})();
