(()=>{if(window.__aoVivoProtection||location.protocol==='file:')return;window.__aoVivoProtection=1;
const css='ins.adsbygoogle,[id^=google_ads],[id^=div-gpt-ad],[id^=taboola],.OUTBRAIN,.ad-banner,ytd-ad-slot-renderer,ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,.ytp-ad-overlay-container{display:none!important}';
const golpe=/(clique|toque|pressione|click|tap|press).{0,30}(permitir|allow).{0,80}(rob[ôo]|robot|human|continuar|continue)/is;
const yt=/(^|\.)youtube\.com$/.test(location.hostname);let queued=false,last=0;
function style(){if(!document.getElementById('__c')&&document.documentElement){const s=document.createElement('style');s.id='__c';s.textContent=css;(document.head||document.documentElement).appendChild(s)}}
function scan(){queued=false;if(document.hidden)return;last=Date.now();style();const b=document.body;if(!b)return;
 if(yt){const k=document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');if(k&&k.getBoundingClientRect().width>0)k.click();return;}
 // Inspect a bounded number of top-level overlays. Never alter a player or its controls.
 const candidates=[];
 for(let e=b.firstElementChild;e&&candidates.length<120;e=e.nextElementSibling)candidates.push(e);
 const top=candidates.length;
 for(let j=0;j<top&&candidates.length<120;j++){
  for(let e=candidates[j].firstElementChild;e&&candidates.length<120;e=e.nextElementSibling)candidates.push(e);
 }
 for(let i=0;i<Math.min(candidates.length,120);i++){const e=candidates[i];if(e.childElementCount>8||e.matches('video,iframe,img,canvas,input,button,a,[role=button]')||e.querySelector('video,iframe,img,canvas,input,button,a,[role=button]')||e.closest('[role=dialog]')||e.textContent.trim())continue;
  const c=getComputedStyle(e),r=e.getBoundingClientRect();if((c.position==='fixed'||c.position==='absolute')&&Number(c.zIndex)>999&&r.width>innerWidth*.86&&r.height>innerHeight*.86&&(c.backgroundColor==='rgba(0, 0, 0, 0)'||Number(c.opacity)<.08))e.style.setProperty('pointer-events','none','important');
 }
 if(b.childElementCount>24||b.querySelector('input,video,iframe'))return;
 let text='';const walker=document.createTreeWalker(b,NodeFilter.SHOW_TEXT);
 for(let n=walker.nextNode();n;n=walker.nextNode()){
  if(n.parentElement.matches('script,style,noscript'))continue;
  if(text.length+n.length>=5000)return;
  text+=n.nodeValue;
 }
 if(golpe.test(text)&&golpe.test(b.innerText))location.href='app://golpe';
}
function schedule(){if(queued||document.hidden)return;queued=true;setTimeout(scan,Math.max(250,750-(Date.now()-last)));}
style();const observer=new MutationObserver(schedule);observer.observe(document.documentElement,{childList:true,subtree:yt});if(!yt&&document.body)observer.observe(document.body,{childList:true});document.addEventListener('visibilitychange',schedule);schedule();
})();
