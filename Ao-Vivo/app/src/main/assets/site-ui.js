(()=>{
'use strict';
const host=location.hostname.toLowerCase(), is=d=>host===d||host.endsWith('.'+d);
const lat=is('brflix.lat'), tv=is('brflix.online'), sv=is('streamverde.net');
if(location.protocol!=='https:'||!(lat||tv||sv)||window.__aoVivoSiteUI)return;
let imagesDone=false,queued=false, last=0, closed=0, lazy=0;const clicked=new WeakSet();
const norm=s=>(s||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/\s+/g,' ').trim().toLowerCase();
const label=e=>norm(e.getAttribute('aria-label')||e.getAttribute('title')||e.textContent);
function visible(e){if(!e||!e.isConnected||e.disabled||e.getAttribute('aria-disabled')==='true')return false;const r=e.getBoundingClientRect(),c=getComputedStyle(e);return r.width>0&&r.height>0&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth&&c.visibility!=='hidden'&&c.display!=='none'&&c.opacity!=='0'&&!e.closest('[hidden],[inert],[aria-hidden="true"]');}
function click(e,labels){if(!e||clicked.has(e)||!labels.includes(label(e))||!visible(e))return false;clicked.add(e);e.click();closed++;return true;}
function closeIn(root){if(!root||!visible(root))return;for(const e of root.querySelectorAll('button,[role=button],a'))if(click(e,['fechar','x','×','agora nao']))return;}
function latRules(){
  click(document.getElementById('rev-ny-intro-skip'),['pular']);
  for(const id of ['rev-promo-free-modal','rev-promo-vip-modal'])closeIn(document.getElementById(id));
  click(document.getElementById('adblock-modal-dismiss'),['continuar assim mesmo']);
  const gate=document.getElementById('brflix-unlock-gate');
  if(gate&&visible(gate))for(const e of gate.querySelectorAll('button,[role=button]'))if(click(e,['continuar com anuncios']))break;
}
function tvRules(){
  const modal=document.getElementById('daily-notice-modal'), submit=document.getElementById('daily-notice-submit-btn');
  if(visible(modal)&&visible(submit)&&label(submit)==='continuar para o brflix tv'&&!clicked.has(submit)){
    const box=document.getElementById('dont-show-today-checkbox');
    if(box&&box.type==='checkbox'&&!box.checked&&!box.disabled)box.click();
    click(submit,['continuar para o brflix tv']);
  }
  if(!document.getElementById('__aoVivoLite')){
    const s=document.createElement('style');s.id='__aoVivoLite';
    s.textContent='[class*="backdrop-blur"],.liquid-glass,.liquid-glass-strong,.liquid-pill{backdrop-filter:none!important;-webkit-backdrop-filter:none!important} [class*="animate-pulse"],[class*="animate-bounce"]{animation-duration:0s!important} html{scroll-behavior:auto!important}';
    (document.head||document.documentElement).appendChild(s);
  }
  // Leave above-fold, explicitly eager and player images untouched.
  if(imagesDone)return;imagesDone=true;
  const defer=window.requestIdleCallback||((fn)=>setTimeout(fn,120));
  defer(()=>{const imgs=document.images;
  for(let i=0;i<Math.min(imgs.length,120);i++){
    const img=imgs[i];if(img.hasAttribute('loading')||img.complete||img.closest('#player-modal,#auth-modal,header,video'))continue;
    if(img.getBoundingClientRect().top>innerHeight*1.75){img.loading='lazy';img.decoding='async';lazy++;}
  }},{timeout:1000});
}
function hideLayer(e){
 if(!e||e===document.body||e===document.documentElement||e.querySelector('video,iframe,main,nav,input[type=password],form'))return;
 if(e.style.display!=='none'){e.style.setProperty('display','none','important');closed++;}
}
// Match the text inside the card, even if the surrounding player has a form or iframe.
function svCard(seed){
 let card=null;
 for(let e=seed,depth=0;e&&depth<12&&e!==document.body&&e!==document.documentElement;e=e.parentElement,depth++){
   if(e.matches('main,nav,article,video,form,header,footer')||e.querySelector('video,iframe,main,nav,input[type=password]'))break;
   const t=norm(e.textContent).replace(/[^a-z0-9]/g,'');
   if(t.length>2300)break;
   if(!t.includes('poxavida')||!t.includes('adblock')||!t.includes('streamverde')||
      !(t.includes('racao')&&t.includes('tigela')||t.includes('listadepermissoes')&&t.includes('assinar')))continue;
   if(card&&e.children.length>1&&!e.matches('dialog,[role=dialog]')&&getComputedStyle(e).position!=='fixed')break;
   card=e;
   if(e.matches('dialog,[role=dialog]')||getComputedStyle(e).position==='fixed')break;
 }
 if(!card)return;
 if(card.tagName==='DIALOG'&&card.open)card.close();
 hideLayer(card);
}
function svFind(root){
 if(!root)return;
 const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
 for(let n=walker.nextNode();n;n=walker.nextNode()){
   const e=n.parentElement;
   if(e&&!e.matches('script,style,noscript,textarea')&&/poxa|tigela|allowlist/i.test(n.nodeValue))svCard(e);
 }
}
let firstSV=true;
const roots=new Set();
function svRules(){
 if(firstSV){svFind(document.body);firstSV=false;}
 else for(const el of roots)if(el&&el.isConnected)svFind(el);
 roots.clear();

 const widget=document.getElementById('fwl-widget-box');
 if(widget){closeIn(widget);if(widget.isConnected)hideLayer(widget);}
 const candidates=document.querySelectorAll('body > div,body > aside,[role=dialog],dialog,[class*="popup"],[class*="modal"],[id*="popup"],[id*="modal"],[style*="fixed"]');
 for(let i=0;i<Math.min(candidates.length,120);i++){
   const e=candidates[i];if(e.childElementCount>20||e.querySelector('video,iframe,main,nav,input[type=password],form'))continue;
   const t=norm((e.textContent||'').slice(0,1800));
   const cat=t.includes('poxa vida')&&t.includes('desativar o adblock')&&t.includes('stream verde');
   const promo=t.includes('acesse o site')&&t.length<200;
   if(!(cat||promo)||!visible(e))continue;
   closeIn(e);
   if(!e.isConnected)continue;
   const pos=getComputedStyle(e).position;
   if((pos==='fixed'||pos==='absolute')&&((cat&&t.includes('racao')&&t.includes('tigela'))||(promo&&/([x×])$/.test(t))))hideLayer(e);
 }
}
function scan(){queued=false;if(document.hidden)return;last=Date.now();if(lat)latRules();if(tv)tvRules();if(sv)svRules();}
function schedule(){if(queued||document.hidden)return;queued=true;if(sv)setTimeout(scan,Math.max(40,220-(Date.now()-last)));else requestAnimationFrame(scan);}
window.__aoVivoSiteUI={metrics(){const n=performance.getEntriesByType('navigation')[0];return {response:n&&n.responseStart>0?Math.round(n.responseStart-n.requestStart):-1,dom:n&&n.domContentLoadedEventEnd>0?Math.round(n.domContentLoadedEventEnd):-1,load:n&&n.loadEventEnd>0?Math.round(n.loadEventEnd):-1,closed,lazy};}};
const targetIds=tv?['daily-notice-modal']:['rev-ny-intro-skip','rev-promo-free-modal','rev-promo-vip-modal','adblock-modal-dismiss','brflix-unlock-gate'];
const observer=new MutationObserver(records=>{
 if(sv){
   for(const r of records){
     if(r.type==='attributes'){
       if(r.target.id==='fwl-widget-box')schedule();
       if(r.target.style.display!=='none'&&r.target.childElementCount<15&&r.target!==document.body&&r.target!==document.documentElement&&/poxa/i.test((r.target.textContent||'').slice(0,1500)))roots.add(r.target);
     }else if(r.type==='characterData'){
       if(/poxa|tigela|adblock|stream verde|allowlist/i.test(r.target.nodeValue))roots.add(r.target.parentElement);
     }else for(const node of r.addedNodes){
       if(node.nodeType===1)roots.add(node.parentElement===document.body?node:node.parentElement);
       else if(node.nodeType===3)roots.add(r.target);
     }
   }
   if(roots.size>64){roots.clear();firstSV=true;}
   if(firstSV||roots.size)schedule();
   return;
 }
 if(queued||document.hidden)return;
 if(!sv&&!targetIds.some(id=>document.getElementById(id)))return;
 for(const r of records){
  if(r.type==='attributes'){
   if(r.target.matches('#daily-notice-submit-btn,#rev-ny-intro-skip,#adblock-modal-dismiss,#brflix-unlock-action-btn,#daily-notice-modal,#rev-newyear-intro,#rev-promo-free-modal,#rev-promo-vip-modal,#adblock-modal,#brflix-unlock-gate,#fwl-widget-box,[role=dialog],dialog')){schedule();return;}
  }else if(r.addedNodes.length&&Array.prototype.some.call(r.addedNodes,e=>e.nodeType===1)){schedule();return;}
 }
});observer.observe(document.documentElement,{childList:true,subtree:true,characterData:sv,attributes:true,attributeFilter:['class','style','hidden','aria-hidden','disabled']});document.addEventListener('visibilitychange',schedule);document.addEventListener('DOMContentLoaded',schedule,{once:true});
if(!sv)document.addEventListener('transitionend',e=>{if(targetIds.includes(e.target.id))schedule()},true);
schedule();
})();
