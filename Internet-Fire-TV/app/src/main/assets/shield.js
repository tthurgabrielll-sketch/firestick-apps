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
  if(window.__internetSiteAds===true)return;
  const css='.adsbygoogle,iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],[data-ad-slot],.ad-popup,.popunder,[data-ad-client],[data-ad-unit],[data-ad-format],.advertising-banner,.popup-ad,[id^="google_ads_iframe"],iframe[src*="adnxs.com"],iframe[src*="taboola.com"],iframe[src*="popads.net"],iframe[src*="trafficstars.com"],ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,ytd-in-feed-ad-layout-renderer,ytd-action-companion-ad-renderer{display:none!important;visibility:hidden!important;pointer-events:none!important}';
  function installCSS(){
    if(window.__internetCompat===true)return;
    if(document.getElementById('internet-shield-css'))return;
    if(!document.documentElement)return;
    const st=document.createElement('style');st.id='internet-shield-css';st.textContent=css;document.documentElement.appendChild(st);
  }
  function watchCSS(){
    installCSS();
    if(!window.__internetCompat&&document.documentElement&&typeof MutationObserver!=='undefined'){
      const observer=new MutationObserver(function(){installCSS();});
      observer.observe(document.documentElement,{childList:true});
      if(document.head)observer.observe(document.head,{childList:true});
    }
  }
  if(document.documentElement)watchCSS();else document.addEventListener('DOMContentLoaded',watchCSS,{once:true});
  if(!/(^|\.)youtube(?:-nocookie)?\.com$/i.test(location.hostname)||window.__internetCompat===true)return;
  // Only player descriptors on YouTube. Keep playback, consent, authentication and captions intact.
  const fields=['adPlacements','playerAds','adSlots'];
  function strip(object){
    if(!object||typeof object!=='object'||Array.isArray(object))return false;
    let changed=false;
    for(const key of fields){
      if(!Object.prototype.hasOwnProperty.call(object,key)||!Array.isArray(object[key]))continue;
      try{delete object[key];changed=true;}catch(_){}
    }
    return changed;
  }
  function clean(data){
    if(!data||typeof data!=='object')return false;
    let changed=strip(data);
    if(strip(data.playerResponse))changed=true;
    if(data.response&&strip(data.response.playerResponse))changed=true;
    if(Array.isArray(data)&&data.length<=16)for(const part of data)if(part&&strip(part.playerResponse))changed=true;
    return changed;
  }
  function cleanText(text){
    if(typeof text!=='string'||text.length>5000000||!/"(?:adPlacements|adSlots|playerAds)"\s*:/.test(text))return text;
    try{
      const prefix=text.match(/^\)\]\}'[^\n]*\n/),lead=prefix?prefix[0]:'';
      const data=JSON.parse(text.slice(lead.length));
      if(clean(data))return lead+JSON.stringify(data);
    }catch(_){}
    return text;
  }
  // The first document often carries the player data before any API request.
  try{
    const key='ytInitialPlayerResponse',desc=Object.getOwnPropertyDescriptor(window,key);
    if(!desc||(desc.configurable&&desc.writable)){
      let value=window[key];clean(value);
      Object.defineProperty(window,key,{configurable:true,enumerable:true,get:function(){return value;},set:function(v){clean(v);value=v;}});
    }
  }catch(_){}
  function playerRequest(input){
    try{
      const raw=typeof input==='string'?input:input&&input.url||String(input);
      if(raw.indexOf('youtubei/v1/')<0)return false;
      const u=new URL(raw,location.href);
      return u.protocol==='https:'&&(/(^|\.)youtube(?:-nocookie)?\.com$/i.test(u.hostname)||u.hostname==='youtubei.googleapis.com')&&
        /^\/youtubei\/v1\/(?:player|next)\/?$/.test(u.pathname);
    }catch(_){return false;}
  }
  function attach(response){
    if(!response||response.ok===false)return response;
    try{
      const originalJson=response.json,originalText=response.text;
      if(originalJson)Object.defineProperty(response,'json',{configurable:true,writable:true,value:function(){
        return originalJson.apply(this,arguments).then(function(data){clean(data);return data;});
      }});
      if(originalText)Object.defineProperty(response,'text',{configurable:true,writable:true,value:function(){
        return originalText.apply(this,arguments).then(cleanText);
      }});
    }catch(_){}
    return response;
  }
  // Don't clone responses or proxy media, scripts or requests from unrelated sites.
  if(typeof window.fetch==='function')try{
    const fetch=window.fetch;
    window.fetch=function(input){
      const promise=fetch.apply(this,arguments);
      return playerRequest(input)?promise.then(attach):promise;
    };
  }catch(_){}
  if(typeof XMLHttpRequest!=='undefined')try{
    const proto=XMLHttpRequest.prototype,open=proto.open,wrapped=new WeakSet();
    const getters=['response','responseText'].map(function(key){return Object.getOwnPropertyDescriptor(proto,key).get;});
    proto.open=function(method,url){
      if(wrapped.has(this)){delete this.response;delete this.responseText;wrapped.delete(this);}
      const result=open.apply(this,arguments);
      if(!playerRequest(url))return result;
      let raw,processed;
      const read=function(get){
        const data=get.call(this);
        if(this.readyState!==4||this.status!==200)return data;
        if(typeof data==='string'){
          if(raw!==data){raw=data;processed=cleanText(data);}
          return processed;
        }
        if(this.responseType==='json')clean(data);
        return data;
      };
      try{
        Object.defineProperties(this,{
          response:{configurable:true,get:function(){return read.call(this,getters[0]);}},
          responseText:{configurable:true,get:function(){return read.call(this,getters[1]);}}
        });
        wrapped.add(this);
      }catch(_){}
      return result;
    };
  }catch(_){}
  // Observe only the player, and its skip controls while it reports an ad. No polling.
  if(typeof MutationObserver==='undefined')return;
  let player=null,queued=false,watchingAd=false,clicked=null;
  const controls=new MutationObserver(queue);
  const changes=new MutationObserver(queue);
  function queue(){
    if(document.hidden||queued)return;
    queued=true;requestAnimationFrame(check);
  }
  function connect(){
    const next=document.querySelector('.html5-video-player');
    if(next!==player){
      changes.disconnect();controls.disconnect();player=next;watchingAd=false;clicked=null;
      if(player)changes.observe(player,{attributes:true,attributeFilter:['class']});
    }
    if(player)queue();
  }
  function check(){
    queued=false;
    if(document.hidden||!player||!player.isConnected)return;
    const ad=player.matches('.ad-showing,.ad-interrupting');
    if(ad!==watchingAd){
      controls.disconnect();watchingAd=ad;clicked=null;
      if(ad)controls.observe(player,{childList:true,subtree:true,attributes:true,attributeFilter:['class','hidden','disabled','aria-disabled','style']});
    }
    if(!ad)return;
    for(const b of player.querySelectorAll('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button')){
      if(b===clicked||b.disabled||b.getAttribute('aria-disabled')==='true'||!b.getClientRects().length||getComputedStyle(b).visibility==='hidden')continue;
      clicked=b;b.click();break;
    }
  }
  for(const evt of ['DOMContentLoaded','yt-navigate-finish','yt-player-updated','visibilitychange','playing'])document.addEventListener(evt,connect,true);
  if(document.readyState!=='loading')connect();
})();
