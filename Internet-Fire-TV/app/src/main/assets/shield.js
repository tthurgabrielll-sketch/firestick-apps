(function(){
  'use strict';
  if(window.__internetShield)return;
  window.__internetShield=true;
  // Não há ponte JavaScript nativa; páginas não recebem poderes Android.
  try { window.open=function(){window.__internetPopupCount=(window.__internetPopupCount||0)+1;return null;}; }catch(e){}
  document.addEventListener('click',function(e){
    const a=e.target && e.target.closest && e.target.closest('a[target="_blank"],a[target="_new"]');
    if(a){e.preventDefault();window.__internetPopupCount=(window.__internetPopupCount||0)+1;}
  },true);
  const css='.adsbygoogle,iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],[data-ad-slot],.ad-overlay,.ad-popup,.popunder,.advertisement,[id^="google_ads_iframe"],ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer{display:none!important}';
  function installCSS(){
    if(document.getElementById('internet-shield-css'))return;
    if(!document.documentElement)return;
    const st=document.createElement('style');st.id='internet-shield-css';st.textContent=css;document.documentElement.appendChild(st);
  }
  if(document.documentElement)installCSS();else document.addEventListener('DOMContentLoaded',installCSS,{once:true});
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
