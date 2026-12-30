(function () {
  'use strict';
  if (window.__internetGuard) return;
  Object.defineProperty(window, '__internetGuard', {value:true});
  const youtube = /(^|\.)youtube(?:-nocookie)?\.com$/i.test(location.hostname);
  const adDomains = ['doubleclick.net','googlesyndication.com','googleadservices.com','adnxs.com',
    'taboola.com','outbrain.com','popads.net','popcash.net','propellerads.com','onclickads.net',
    'adsterra.com','exoclick.com','clickadu.com','monetag.com','trafficjunky.net','googletagmanager.com',
    'static.cloudflareinsights.com','t.dtscout.com','t.dtscdn.com','whos.amung.us','waust.at',
    'cdn77.srv224.com','cdn.tynt.com','tags.crwdcntrl.net','p.mrktmtrcs.net','histats.com',
    'cobjgfhzex.com','rrjriecnmtsf.com','d2klx87bgzngce.cloudfront.net','intelligenceadx.com',
    'tagivi.com','mamshirt.com','createlouisville.org'];
  const isAd = value => {
    try {
      const u = new URL(typeof value === 'string' ? value : value.url || String(value), location.href);
      const h = u.hostname.toLowerCase(), p = u.pathname.toLowerCase();
      const brandHost=h.split('.').some(label=>/^(?:chill-?bet(?:[0-9]+|-(?:br|promo|ads|affiliate|affiliates|bonus|casino|oficial)|affiliates|partners)?|(?:ads|promo|affiliate|afiliados)-chill-?bet)$/.test(label));
      const brandAsset=/(?:^|\/)(?:[^/]*[-_])?chill[-_]?bet(?:[-_](?:ad|ads|banner|bonus|promo|popup|qr|qrcode|affiliate|creative)(?:[-_][a-z0-9]+)*)?\.(?:js|png|jpe?g|webp|gif|svg|html|mp4)$/.test(p)
        || /(?:^|\/)(?:ads|advertising|creatives|banners|popups|affiliates)\/chill[-_]?bet(?:\/|$)/.test(p);
      return brandHost || brandAsset || adDomains.some(d => h === d || h.endsWith('.'+d)) ||
        (/(^|\.)(youtube(?:-nocookie)?\.com|google\.com(?:\.br)?)$/.test(h) &&
        /^\/(pagead\/|api\/stats\/(ads|atr)|get_midroll|youtubei\/v1\/advertising|ptracking|pcs\/click|ads\/)/.test(p)) ||
        (/googlevideo\.com$/.test(h) && (u.searchParams.get('is_ad')==='1' || u.searchParams.has('adformat')));
    } catch (_) { return false; }
  };
  // Prohibit popunder/windows, including calls made without a user gesture.
  try { Object.defineProperty(window,'open',{value:function(){return null;}, configurable:false,writable:false}); } catch (_) {}
  document.addEventListener('click', e => {
    const a = e.target && e.target.closest && e.target.closest('a[href]');
    if (!a) return;
    if (isAd(a.href) || /^(intent|market|javascript|data|file|mailto|tel):/i.test(a.href)) {
      e.preventDefault(); e.stopImmediatePropagation(); return;
    }
    if (a.target && a.target.toLowerCase() === '_blank') a.target='_self';
  }, true);
  const selector = [
    'iframe[src*="doubleclick.net"]','iframe[src*="googlesyndication.com"]','iframe[src*="popads.net"]',
    'iframe[src*="adsterra.com"]','ins.adsbygoogle','[id^="google_ads_iframe"]','[id^="div-gpt-ad"]',
    '[data-ad-slot]','.adsbygoogle',
    // Broader promotional wrappers are handled by the independent cosmetic guard, which preserves challenges.
    ...(youtube ? ['ytd-display-ad-renderer','ytd-promoted-sparkles-web-renderer','ytd-ad-slot-renderer',
      'ytd-in-feed-ad-layout-renderer','ytm-promoted-sparkles-web-renderer','ytm-ad-slot-renderer',
      'ytd-promoted-video-renderer','ytd-action-companion-ad-renderer','ytd-companion-slot-renderer',
      '#masthead-ad','#player-ads','ytm-companion-ad-renderer'] : [])
  ].join(',');
  function style() {
    if (!document.documentElement || document.getElementById('__internetGuardCSS')) return;
    const s=document.createElement('style'); s.id='__internetGuardCSS';
    s.textContent=selector+'{display:none!important;visibility:hidden!important;pointer-events:none!important;}';
    (document.head||document.documentElement).appendChild(s);
  }
  style();
  document.addEventListener('DOMContentLoaded',style,{once:true});
  // CSS rules keep applying to new DOM automatically. Stop observing once the sheet exists.
  try {
    if(!document.getElementById('__internetGuardCSS')){
      const mo=new MutationObserver(()=>{style();if(document.getElementById('__internetGuardCSS'))mo.disconnect();});
      mo.observe(document,{childList:true,subtree:true});
    }
  } catch (_) {}
  // Filter known advertising requests before the network, including fetch.
  const originalFetch=window.fetch;
  if (originalFetch) {
    window.fetch=function(input,init) {
      if (isAd(input)) return Promise.resolve(new Response(null,{status:204}));
      const promise=originalFetch.apply(this,arguments);
      // Remove explicit ad instructions from YouTube player JSON without touching content streams.
      if (!youtube || !isPlayer(input)) return promise;
      return promise.then(async response=>{
        try {
          if (!response.ok || !/json/i.test(response.headers.get('content-type')||'')) return response;
          const data=await response.clone().json();
          clean(data);
          const headers=new Headers(response.headers); headers.delete('content-length'); headers.delete('content-encoding');
          return new Response(JSON.stringify(data),{status:response.status,statusText:response.statusText,headers});
        } catch (_) { return response; }
      });
    };
  }
  function isPlayer(v) {
    try { const u=new URL(typeof v==='string'?v:v.url||String(v),location.href);
      return /(^|\.)youtube(?:-nocookie)?\.com$/i.test(u.hostname) && /\/youtubei\/v1\/(player|next|browse|search)(?:\/|$)/.test(u.pathname);
    } catch (_) {return false;}
  }
  const adKeys=new Set(['adPlacements','playerAds','adSlots','adBreakHeartbeatParams','adBreakParams',
    'adSignalsInfo','adSafetyReason']);
  const adRenderers=new Set(['adSlotRenderer','displayAdRenderer','promotedSparklesWebRenderer',
    'compactPromotedVideoRenderer','inFeedAdLayoutRenderer','promotedVideoRenderer','playerLegacyDesktopWatchAdsRenderer']);
  function clean(value) {
    const seen=new WeakSet(); let budget=30000;
    function visit(obj) {
      if (!obj || typeof obj!=='object' || seen.has(obj) || --budget<0) return;
      seen.add(obj);
      if (Array.isArray(obj)) {
        for (let i=obj.length-1;i>=0;i--) {
          const v=obj[i]; if (v && typeof v==='object' && Object.keys(v).some(k=>adRenderers.has(k))) obj.splice(i,1);
          else visit(v);
        }
        return;
      }
      Object.keys(obj).forEach(k=>{
        if (adKeys.has(k) || adRenderers.has(k)) {try { delete obj[k]; } catch (_) {}}
        else visit(obj[k]);
      });
    }
    visit(value); return value;
  }
  if (youtube) {
    // Register before page scripts when document-start injection is supported.
    const parse=JSON.parse;
    const hasAdFields=/"(?:adPlacements|playerAds|adSlots|adBreakHeartbeatParams|adBreakParams|adSignalsInfo|adSafetyReason|adSlotRenderer|displayAdRenderer|promotedSparklesWebRenderer|compactPromotedVideoRenderer|inFeedAdLayoutRenderer|promotedVideoRenderer|playerLegacyDesktopWatchAdsRenderer)"\s*:/;
    JSON.parse=function(){const value=parse.apply(this,arguments); return typeof arguments[0]==='string'&&!hasAdFields.test(arguments[0])?value:clean(value);};
    ['ytInitialPlayerResponse','ytInitialData'].forEach(key=>{
      try {
        let current=clean(window[key]);
        const desc=Object.getOwnPropertyDescriptor(window,key);
        if (!desc || desc.configurable) Object.defineProperty(window,key,{
          configurable:true, enumerable:true, get:()=>current,set:v=>{current=clean(v);}
        });
      } catch (_) {}
    });
    try {
      const proto=XMLHttpRequest.prototype, open=proto.open;
      const requestUrls=new WeakMap();
      proto.open=function(method,url){requestUrls.set(this,url); return open.apply(this,arguments);};
      const response=Object.getOwnPropertyDescriptor(proto,'response');
      const responseText=Object.getOwnPropertyDescriptor(proto,'responseText');
      if (response && response.configurable) Object.defineProperty(proto,'response',{...response,get:function(){
        const val=response.get.call(this);
        if (!isPlayer(requestUrls.get(this))) return val;
        if (this.responseType==='json') return clean(val);
        if ((!this.responseType||this.responseType==='text') && typeof val==='string' && this.readyState===4) {
          try{return JSON.stringify(clean(parse(val)));}catch(_){}
        }
        return val;
      }});
      if (responseText && responseText.configurable) Object.defineProperty(proto,'responseText',{...responseText,get:function(){
        const val=responseText.get.call(this);
        if (this.readyState===4 && isPlayer(requestUrls.get(this))) {try{return JSON.stringify(clean(parse(val)));}catch(_){}}
        return val;
      }});
    } catch (_) {}
  }
})();
