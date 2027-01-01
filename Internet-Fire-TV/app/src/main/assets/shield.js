(function(){
  'use strict';
  if(window.__internetShield)return;
  window.__internetShield=true;
  // Não há ponte JavaScript nativa; páginas não recebem poderes Android.
  function count(){window.__internetPopupCount=(window.__internetPopupCount||0)+1;}
  // Native WebChromeClient rejects new windows, avoiding disruption of user-click handling.
  try { Object.defineProperty(window,'showModalDialog',{value:function(){count();return null;},writable:false,configurable:false}); }catch(e){}
  document.addEventListener('click',function(e){
    const a=e.target && e.target.closest && e.target.closest('a[target],area[target]');
    if(!a)return;
    const target=a.getAttribute('target')||'';
    if(!target||/^(_self|_parent|_top)$/i.test(target))return;
    // A real click on an ordinary HTTP link can open in the same tab; no new window.
    if(e.isTrusted&&/^https?:$/i.test(a.protocol||'')&&a.href){a.setAttribute('target','_self');return;}
    e.preventDefault();e.stopImmediatePropagation();count();
  },true);
  document.addEventListener('submit',function(e){
    const t=e.target&&e.target.getAttribute&&e.target.getAttribute('target');
    if(t&&!/^(_self|_parent|_top)$/i.test(t)){try{const dest=new URL(e.target.action,location.href);if(e.isTrusted&&dest.origin===location.origin){e.target.setAttribute('target','_self');return;}}catch(_){}e.preventDefault();e.stopImmediatePropagation();count();}
  },true);
  const css='.adsbygoogle,iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],[data-ad-slot],.ad-popup,.popunder,[data-ad-client],[data-ad-unit],[data-ad-format],.advertising-banner,.popup-ad,[id^="google_ads_iframe"],iframe[src*="adnxs.com"],iframe[src*="taboola.com"],iframe[src*="popads.net"],iframe[src*="trafficstars.com"],ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-action-companion-ad-renderer{display:none!important;visibility:hidden!important;pointer-events:none!important}';
  function installCSS(){
    if(window.__internetCompat===true)return;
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
  if(!isYoutube||window.__internetCompat===true)return;
  
  // Só atua quando o próprio player sinaliza publicidade. Nunca avança o vídeo principal.
  function skip(){
    if(document.hidden)return;
    const player=document.querySelector('.html5-video-player.ad-showing,.html5-video-player.ad-interrupting');
    if(!player)return;
    const button=player.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button');
    if(button&&button.getClientRects().length&& !button.disabled){button.click();return;}
    // Never mute or seek the content: ad flags can remain during player transitions.
  }
  setInterval(skip,900);
})();
