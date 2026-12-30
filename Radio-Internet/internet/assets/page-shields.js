/* Browser-level popup protection; no injection into media bytes, no TLS interception. */
(function(){
 'use strict';
 if(window.__firetvPageShield)return;
 window.__firetvPageShield=true;
 const adSelector='ins.adsbygoogle,[data-ad-slot],[data-ad-client],[id^="google_ads_iframe"],[id^="div-gpt-ad"],[class~="adsbygoogle"],[class~="ad-container"],[class~="ad-banner"],[class~="advertisement"],iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],iframe[src*="popads.net"],iframe[src*="adsterra.com"]';
 const networks=/(?:^|\.)(doubleclick\.net|googlesyndication\.com|googleadservices\.com|popads\.net|popcash\.net|onclickads\.net|adsterra\.com|propellerads\.com|monetag\.com|exoclick\.com|hilltopads\.net|clickadu\.com|trafficstars\.com|adnxs\.com|juicyads\.com)$/i;
 const adUrl=u=>{try{return networks.test(new URL(u,location.href).hostname)}catch(_){return false}};
 const hide=e=>{if(e&&e.style){e.style.setProperty('display','none','important')}};
 // Even same-origin popup scripts must not open a second browser. Native WebView
 // independently rejects windows, including subframes on older engines.
 try{Object.defineProperty(window,'open',{configurable:false,writable:false,value:function(){return null}})}catch(_){try{window.open=function(){return null}}catch(__){}}
 function install(){
  if(!document.documentElement||document.getElementById('firetv-page-shields'))return;
  const style=document.createElement('style');style.id='firetv-page-shields';style.textContent=adSelector+'{display:none!important;visibility:hidden!important}';
  document.documentElement.appendChild(style);
  // Remove refresh redirects; explicit links remain available.
  document.querySelectorAll('meta[http-equiv]').forEach(e=>{if(String(e.httpEquiv).toLowerCase()==='refresh')e.remove()});
  const inspect=node=>{
   if(!node||node.nodeType!==1)return;
   if(node.matches('meta[http-equiv]')&&String(node.httpEquiv).toLowerCase()==='refresh'){node.remove();return}
   if(node.matches(adSelector)){hide(node);return}
   if(node.matches('iframe[src]')&&adUrl(node.getAttribute('src'))){hide(node);return}
   // Only high-confidence invisible, link-based click interceptors, not player
   // controls, ordinary dialogs, login widgets, or full-screen media surfaces.
   if(node.matches('a[href]')) {
    try{
     const url=new URL(node.href,location.href),s=getComputedStyle(node),r=node.getBoundingClientRect();
     if(adUrl(url.href)||(url.origin!==location.origin&&s.position==='fixed'&&r.width>=innerWidth*.75&&r.height>=innerHeight*.70
       &&Number(s.opacity)<.12&&!node.textContent.trim()&&!node.querySelector('img,svg,video,input,button'))){hide(node)}
    }catch(_){}
   }
  };
  document.querySelectorAll(adSelector+',meta[http-equiv],iframe[src],a[href]').forEach(inspect);
  // Batched incremental work, never scan the entire page for each mutation.
  let work=new Set(),scheduled=false;
  const flush=()=>{scheduled=false;const items=[...work];work.clear();let budget=350;for(const n of items){if(budget--<=0)break;inspect(n);
      if(n.querySelectorAll)for(const c of n.querySelectorAll(adSelector+',meta[http-equiv],iframe[src],a[href]')){if(--budget<0)break;inspect(c)}}};
  new MutationObserver(records=>{for(const r of records){if(r.type==='attributes')work.add(r.target);else for(const n of r.addedNodes)if(n.nodeType===1)work.add(n);}
     if(work.size&&!scheduled){scheduled=true;setTimeout(flush,60)}}).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['href','src','target','http-equiv']});
 }
 function block(e){const el=e.target&&e.target.closest&&e.target.closest('a[href],area[href],form');if(!el)return;
   const url=el.getAttribute('href')||el.getAttribute('action')||'';
   const target=(el.getAttribute('target')||'').toLowerCase();
   if(adUrl(url)||target==='_blank'||(target&&target!=='_self'&&target!=='_top'&&target!=='_parent')){e.preventDefault();e.stopImmediatePropagation();}
 }
 document.addEventListener('click',block,true);
 document.addEventListener('submit',block,true);
 install();
 if(!document.documentElement)document.addEventListener('DOMContentLoaded',install,{once:true});
})();
