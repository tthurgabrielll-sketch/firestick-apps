(()=>{if(window.__p||location.protocol=='file:')return;window.__p=1;
const yt=/(^|\.)youtube\.com$/.test(location.hostname);
if(yt){
 const limpa=o=>{for(const x of [o,o&&o.playerResponse])if(x&&typeof x=='object')for(const k of ['adPlacements','playerAds','adSlots','adBreakHeartbeatParams'])delete x[k];return o};
 const P=JSON.parse;JSON.parse=function(){return limpa(P.apply(this,arguments))};
 const J=Response.prototype.json;Response.prototype.json=function(){return J.apply(this,arguments).then(limpa)};
 limpa(window.ytInitialPlayerResponse);
}
const css='ins.adsbygoogle,[id^=google_ads],[id^=div-gpt-ad],[id^=taboola],.OUTBRAIN,.ad-banner,ytd-ad-slot-renderer,ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,.ytp-ad-overlay-container{display:none!important}';
const golpe=/(clique|toque|pressione|click|tap|press).{0,30}(permitir|allow).{0,80}(rob[ôo]|robot|human|continuar|continue)/is;
setInterval(()=>{const b=document.body;if(!b)return;
 if(!document.getElementById('__c')){const s=document.createElement('style');s.id='__c';s.textContent=css;b.appendChild(s)}
 if(yt){const v=document.querySelector('.ad-showing video');if(v&&isFinite(v.duration))v.currentTime=v.duration;
  const k=document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');if(k)k.click();return}
 for(const e of document.querySelectorAll('body>*,body>*>*')){
  if(e.textContent.trim()||e.matches('video,iframe,img,canvas,input,button')||e.querySelector('video,iframe,img,canvas,input,button'))continue;
  const c=getComputedStyle(e),r=e.getBoundingClientRect();
  if((c.position=='fixed'||c.position=='absolute')&&c.zIndex>999&&r.width>innerWidth*.8&&r.height>innerHeight*.8&&(c.backgroundColor=='rgba(0, 0, 0, 0)'||c.opacity<.1))e.remove();
 }
 if(b.innerText.length<1500&&golpe.test(b.innerText))location.href='app://golpe';
},yt?400:1200);
})();
