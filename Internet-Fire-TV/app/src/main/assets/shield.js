(function(){
  'use strict';
  if(window.__internetShield)return;
  window.__internetShield=true;
  // Não há ponte JavaScript nativa; páginas não recebem poderes Android.
  function count(){window.__internetPopupCount=(window.__internetPopupCount||0)+1;}
  try { Object.defineProperty(window,'open',{value:function(){count();return null;},writable:false,configurable:false}); }catch(e){try{window.open=function(){count();return null;};}catch(_){}}
  try { Object.defineProperty(window,'showModalDialog',{value:function(){count();return null;},writable:false,configurable:false}); }catch(e){}
  document.addEventListener('click',function(e){
    const a=e.target && e.target.closest && e.target.closest('a[target],area[target]');
    if(a && !/^(_self|_parent|_top)$/i.test(a.getAttribute('target')||'')){e.preventDefault();e.stopImmediatePropagation();count();}
    else if(a && /^(intent|market|javascript):/i.test(a.getAttribute('href')||'')){e.preventDefault();e.stopImmediatePropagation();count();}
  },true);
  document.addEventListener('submit',function(e){
    const t=e.target&&e.target.getAttribute&&e.target.getAttribute('target');
    if(t&&!/^(_self|_parent|_top)$/i.test(t)){e.preventDefault();e.stopImmediatePropagation();count();}
  },true);
  const css='.adsbygoogle,iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],[data-ad-slot],.ad-overlay,.ad-popup,.popunder,.advertisement,[data-ad-client],[data-ad-unit],[data-ad-format],.ad-container,.ad-banner,.ad-interstitial,.advertising-banner,.popup-ad,.ads-container,[id^="google_ads_iframe"],iframe[src*="adnxs.com"],iframe[src*="taboola.com"],iframe[src*="popads.net"],iframe[src*="trafficstars.com"],ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-action-companion-ad-renderer{display:none!important;visibility:hidden!important;pointer-events:none!important}';
  function installCSS(){
    if(document.getElementById('internet-shield-css'))return;
    if(!document.documentElement)return;
    const st=document.createElement('style');st.id='internet-shield-css';st.textContent=css;document.documentElement.appendChild(st);
  }
  function watchCSS(){
    installCSS();
    if(document.documentElement&&typeof MutationObserver!=='undefined'){
      const observer=new MutationObserver(function(){installCSS();});
      observer.observe(document.documentElement,{childList:true});
      if(document.head)observer.observe(document.head,{childList:true});
    }
  }
  if(document.documentElement)watchCSS();else document.addEventListener('DOMContentLoaded',watchCSS,{once:true});
  const isYoutube=/(^|\.)youtube\.com$/.test(location.hostname);
  if(!isYoutube)return;
  let mutedVideo=null,oldMuted=false;
  // Só atua quando o próprio player sinaliza publicidade. Nunca avança o vídeo principal.
  function skip(){
    if(document.hidden)return;
    const player=document.querySelector('.html5-video-player.ad-showing,.html5-video-player.ad-interrupting');
    if(!player){if(mutedVideo){mutedVideo.muted=oldMuted;mutedVideo=null;}return;}
    const button=player.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button');
    if(button&&button.getClientRects().length&& !button.disabled){button.click();return;}
    const video=player.querySelector('video');
    if(video&&mutedVideo!==video){if(mutedVideo)mutedVideo.muted=oldMuted;mutedVideo=video;oldMuted=video.muted;video.muted=true;}
  }
  setInterval(skip,900);
})();
