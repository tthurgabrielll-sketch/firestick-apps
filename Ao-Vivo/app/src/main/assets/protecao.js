(()=>{
'use strict';
if(window.__aoVivo || !/^https?:$/.test(location.protocol) ||
 /^(?:accounts\.google\.com|accounts\.youtube\.com|login\.live\.com|login\.microsoftonline\.com|appleid\.apple\.com|id\.twitch\.tv|www\.paypal\.com|checkout\.stripe\.com|challenges\.cloudflare\.com)$/.test(location.hostname) ||
 /\/(?:oauth2?|login|checkout|authorize|payment|signin|3ds)(?:\/|$)/i.test(location.pathname))return;
const state=window.__aoVivo={errors:0,covered:0,scam:false};
const yt=/(^|\.)youtube\.com$/.test(location.hostname);
const style=document.createElement('style');
style.textContent='ins.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],[id^="taboola"],.OUTBRAIN,.ad-banner,.ad-interstitial,[data-ad-overlay],.popunder-ad,.push-notification-ad,ytd-ad-slot-renderer,ytd-in-feed-ad-layout-renderer,ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,.ytp-ad-overlay-container{display:none!important}';
(document.head||document.documentElement).appendChild(style);
const retry=new WeakSet();
document.addEventListener('error',e=>{
 const v=e.target;
 if(!(v instanceof HTMLMediaElement)||!v.error)return;
 state.errors++;
 // Só um erro de rede de mídia direta que estava tocando. Não reinicializar MSE ou DRM.
 if(v.error.code!==2||retry.has(v)||yt||v.mediaKeys||!/^https:/.test(v.currentSrc)||v.currentTime<=0||v.paused)return;
 retry.add(v);
 const src=v.currentSrc,pos=v.currentTime;
 setTimeout(()=>{
  if(!v.isConnected||v.currentSrc!==src||!v.error||document.hidden)return;
  v.addEventListener('loadedmetadata',()=>{
   if(isFinite(v.duration)&&v.duration>pos)v.currentTime=pos;
   const play=v.play();if(play)play.catch(()=>{});
  },{once:true});v.load();
 },1800);
},true);
const fraud=/(clique|toque|pressione|click|tap|press)[\s\S]{0,30}(permitir|allow)[\s\S]{0,80}(rob[ôo]|robot|human|continuar|continue)/i;
const quiet='video,iframe,audio,canvas,img,input,button,select,a,form,[role=dialog],[role=button],[aria-modal],[contenteditable]';
function overlay(el){
 if(!el||el.nodeType!==1||el===document.body||el===document.documentElement||
 el.matches(quiet)||el.closest('[class*="player"],[id*="player"],[role=dialog],form')||
 el.childElementCount>3||el.querySelector(quiet)||(el.textContent||'').trim())return;
 const c=getComputedStyle(el);
 if(c.pointerEvents==='none'||!['fixed','absolute'].includes(c.position)||Number(c.zIndex)<1000||isNaN(Number(c.zIndex)))return;
 const r=el.getBoundingClientRect();
 if(r.width<innerWidth*.8||r.height<innerHeight*.8)return;
 if(Number(c.opacity)<.08||c.backgroundColor==='rgba(0, 0, 0, 0)'&&c.backgroundImage==='none'){
   el.style.setProperty('pointer-events','none','important');state.covered++;
 }
}
function scan(){
 if(document.hidden||!document.body)return;
 if(yt){
    const btn=document.querySelector('.ad-showing .ytp-ad-skip-button,.ad-showing .ytp-ad-skip-button-modern,.ad-showing .ytp-skip-ad-button');
    if(btn&&btn.offsetWidth&&!btn.disabled&&!btn.dataset.aoSkipped){btn.dataset.aoSkipped='1';btn.click()}
    return;
 }
 const b=document.body;
 // Amostra limitada. Não ler innerText nem percorrer a árvore inteira a cada mutação.
 for(let node=b.lastElementChild,i=0;node&&i<12;node=node.previousElementSibling,i++)overlay(node);
 if(!state.scam&&b.childElementCount<20&&!b.querySelector('video,iframe,form,audio')&&b.getElementsByTagName('*').length<80){
    const msg=b.textContent;
    if(msg.length<1500&&fraud.test(msg)){
      state.scam=true;
      const warn=document.createElement('div');
      warn.textContent='Possível fraude. Não permita notificações para confirmar que é humano. Use Voltar para sair.';
      warn.style.cssText='position:fixed;left:5%;top:5%;width:90%;background:#65162c;color:white;font:24px sans-serif;padding:14px;z-index:2147483647;pointer-events:none';
      b.appendChild(warn);
    }
 }
}
let pending=0;
const schedule=()=>{if(!pending&&!document.hidden)pending=setTimeout(()=>{pending=0;scan()},yt?450:300)};
const observer=new MutationObserver(schedule);
function start(){
 if(!document.body||document.hidden)return;
 observer.observe(yt?(document.getElementById('movie_player')||document.body):document.body,yt?
 {subtree:true,childList:true,attributes:true,attributeFilter:['class']}:{childList:true});
 scan();
}
document.addEventListener('visibilitychange',()=>{if(document.hidden)observer.disconnect();else start()});
document.addEventListener('pointerdown',e=>{if(!yt)overlay(e.target)},true);
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start,{once:true});else start();
})();
