/* Internet: independent ES5-compatible cosmetic layer. Never solve/skip CAPTCHA or change playback speed. */
(function () {
  'use strict';
  function normalized(value) {
    var t=String(value||'').toLowerCase();
    try { if(t.normalize)t=t.normalize('NFD').replace(/[\u0300-\u036f]/g,''); } catch(e){}
    return t.replace(/\s+/g,' ').replace(/^\s+|\s+$/g,'');
  }
  function gamblingHost(host) {
    var h=normalized(host).replace(/\.$/,'');
    if(/(^|\.)(bet|casino)(\.br)?$/.test(h))return true;
    var labels=h.split('.');
    for(var i=0;i<labels.length;i++){
      if(/^(?:chill-?bet(?:[0-9]+|-(?:br|promo|ads|affiliate|affiliates|bonus|casino|oficial)|affiliates|partners)?|(?:ads|promo|affiliate|afiliados)-chill-?bet)$/.test(labels[i]))return true;
      if(/^(?:bet|bets|betting|sportsbet|sportsbook|casino|casinos|cassino|cassinos|aposta|apostas|igaming|bet[0-9]+|[0-9]+x?bet|betano|betnacional|sportingbet|superbet|pixbet|betfair|betsson|betway|kto|esportivabet|novibet|brabet|betfast|betesporte)$/.test(labels[i]))return true;
    }
    return false;
  }
  function hostOf(url,doc){
    try{
      if(typeof URL==='function')return new URL(String(url),doc&&doc.location?doc.location.href:'https://example.test/').hostname.toLowerCase();
      if(doc){var a=doc.createElement('a');a.href=url;return a.hostname.toLowerCase();}
    }catch(e){}return '';
  }
  function isPromoLink(href,doc){
    if(!href)return false;
    if(gamblingHost(hostOf(href,doc)))return true;
    try{
      var p=new URL(String(href),doc&&doc.location?doc.location.href:'https://example.test/').pathname.toLowerCase();
      return /(?:^|\/)(?:[^/]*[-_])?chill[-_]?bet(?:[-_](?:ad|ads|banner|bonus|promo|popup|qr|qrcode|affiliate|creative)(?:[-_][a-z0-9]+)*)?\.(?:js|png|jpe?g|webp|gif|svg|html|mp4)$/.test(p)
        || /(?:^|\/)(?:ads|advertising|creatives|banners|popups|affiliates)\/chill[-_]?bet(?:\/|$)/.test(p);
    }catch(e){return false;}
  }
  function chillbetText(text){return /\bchill[\s_-]*bet\b/.test(normalized(text));}
  function portalHost(h){return /(^|\.)(multicanais\.im|multicanaishd\.ad|multicanaishd\.download|futemax\.healthcare|pobreflixtv\.services|filmefavoritos\.com|pobreflix\.mba)$/.test(normalized(h));}
  function portalContext(doc){
    try{
      if(portalHost(doc.location.hostname)||portalHost(hostOf(doc.referrer,doc)))return true;
      var origins=doc.location.ancestorOrigins;
      for(var i=0;origins&&i<origins.length&&i<8;i++)if(portalHost(hostOf(origins[i],doc)))return true;
    }catch(e){}
    return false;
  }
  function containsPromo(text){
    var t=normalized(text);
    return /\bganhe\b.{0,55}(?:r\$\s*[0-9]+|bonus)/.test(t)&&/\bbonus\b|telegram|apost[ae]/.test(t)
      || /\bbonus\b.{0,70}\btelegram\b/.test(t)
      || /\btelegram\b.{0,70}\bbonus\b/.test(t);
  }
  function gamblingText(text){
    return /\b(?:aposte|apostas|cassino|casino|sportsbook|freebet|rodadas gratis|bonus de cadastro|bonus de deposito|casa de apostas)\b/.test(normalized(text));
  }
  function classify(data){
    if(data.trustedChallenge)return 'allow';
    if(data.knownPromo||data.gamblingLink)return 'hide';
    if(chillbetText(data.text)&&(data.overlay||data.adEvidence||data.hasPromoLink))return 'hide';
    if(containsPromo(data.text)&&(data.isLink||data.overlay||data.adEvidence||data.telegramLink))return 'hide';
    if(gamblingText(data.text)&&(data.isLink||data.overlay||data.adEvidence)&&data.hasPromoLink)return 'hide';
    var t=normalized(data.text);
    var robot=/confirm\s+(?:you(?:'|’)re|you are)\s+not\s+a\s+robot|prove\s+(?:you(?:'|’)re|you are)\s+human|confirme que voce nao e (?:um )?robo/.test(t);
    if(robot&&data.qr&&data.age){
      // A QR with age badge is suspicious, but text/appearance alone is not proof of an advertisement.
      if(data.adEvidence||data.hasPromoLink||containsPromo(data.text)||chillbetText(data.text))return 'hide';
      // User-reported advertising signature: exact phrase + QR + age badge on these portals.
      // Never match an ordinary challenge, or apply this portal-specific rule globally.
      if(data.portalContext&&/confirm\s+(?:you(?:'|’)re|you are)\s+not\s+a\s+robot/.test(t))return 'hide';
      return 'warn';
    }
    return 'allow';
  }
  if(typeof document==='undefined'){
    if(typeof module!=='undefined'&&module.exports)module.exports={classify:classify,gamblingHost:gamblingHost,containsPromo:containsPromo,isPromoLink:isPromoLink,portalHost:portalHost};
    return;
  }
  var KNOWN='[class*="chillbet-banner"],[id*="chillbet-banner"],[class*="chillbet-ad"],[id*="chillbet-ad"],[class*="chillbet-popup"],[id*="chillbet-popup"],.mc-bonus-banner,.mc-unitv-banner,[class*="mc-bonus"],[id*="mc-bonus"],[class*="bonus-banner"],[id*="bonus-banner"],[class*="telegram-bonus"],[id*="telegram-bonus"],[class*="casino-ad"],[class*="betting-ad"],.ad-container,.ad-banner,.ad-overlay,.popup-ad,.popunder,.advertisement,.advertising-banner,[data-ad-slot],ins.adsbygoogle';
  var CHALLENGE='.g-recaptcha,.h-captcha,.cf-turnstile,[data-sitekey],iframe[src*="challenges.cloudflare.com"],iframe[src*="hcaptcha.com"],iframe[src*="recaptcha.net"],iframe[src*="google.com/recaptcha"],iframe[src*="arkoselabs.com"],iframe[src*="captcha-delivery.com"]';
  var CANDIDATES=KNOWN+',img[src*="chillbet"],a[href*="chillbet"],[class*="chillbet"],[id*="chillbet"],iframe[src],[role="dialog"],dialog,[class*="overlay"],[id*="overlay"],[class*="popup"],[id*="popup"],[class*="bonus"],[id*="bonus"],[class*="promo"],[id*="promo"],[class*="advert"],[id*="advert"],[class*="banner"],[id*="banner"],[class*="captcha"],[id*="captcha"],[class*="qr"],[id*="qr"],[class*="telegram"],[id*="telegram"],img[alt*="QR"],img[alt*="qr"],canvas';
  function safeQuery(root,selector){try{return root.querySelector(selector);}catch(e){return null;}}
  function safeMatch(el,selector){try{var f=el.matches||el.webkitMatchesSelector;return !!(f&&f.call(el,selector));}catch(e){return false;}}
  function safeAttr(el,name){try{return el.getAttribute(name)||'';}catch(e){return '';}}
  function hasKnownChallenge(doc,el){
    try{
      var h=String(doc.location.hostname||'').toLowerCase(),p=String(doc.location.pathname||'').toLowerCase();
      if(/(^|\.)(hcaptcha\.com|recaptcha\.net|arkoselabs\.com|funcaptcha\.com|captcha-delivery\.com|friendlycaptcha\.com|challenges\.cloudflare\.com)$/.test(h))return true;
      if(/(^|\.)google\.com$/.test(h)&&p.indexOf('/recaptcha')===0)return true;
      if(safeMatch(el,CHALLENGE)||safeQuery(el,CHALLENGE))return true;
      var cur=el;for(var i=0;cur&&i<4;i++,cur=cur.parentElement){if(safeMatch(cur,CHALLENGE))return true;}
    }catch(e){}
    return false;
  }
  function marker(el){
    return normalized(safeAttr(el,'class')+' '+safeAttr(el,'id')+' '+safeAttr(el,'data-ad-type')+' '+safeAttr(el,'aria-label'));
  }
  function dataFor(doc,el){
    var tag=String(el.tagName||'').toLowerCase(), mark=marker(el);
    var t=String(el.textContent||'').slice(0,900), ownUrl=safeAttr(el,'href')||safeAttr(el,'src');
    var promoLink=ownUrl&&isPromoLink(ownUrl,doc), telegramLink=/^(?:t\.me|telegram\.me|telegram\.org)$/.test(hostOf(ownUrl,doc));
    var links=[];try{links=el.querySelectorAll('a[href]');}catch(e){}
    var i;for(i=0;i<Math.min(links.length,12);i++){
      var lh=safeAttr(links[i],'href'), host=hostOf(lh,doc);
      promoLink=promoLink||isPromoLink(lh,doc);telegramLink=telegramLink||/^(?:t\.me|telegram\.me|telegram\.org)$/.test(host);
    }
    var style;try{style=doc.defaultView.getComputedStyle(el);}catch(e){}
    var overlay=!!(style&&(style.position==='fixed'||style.position==='sticky'||style.position==='absolute'))||/overlay|popup|modal|dialog/.test(mark)||safeAttr(el,'role')==='dialog'||tag==='dialog';
    var qr=/(?:\bqr\b|qrcode|qr-code|qr code)/.test(mark+' '+normalized(safeAttr(el,'alt'))+' '+normalized(t));
    var age=/\b18\s*\+|(?:^|\s)18(?:\s|$)/.test(normalized(t+' '+safeAttr(el,'aria-label')+' '+safeAttr(el,'alt')));
    var imgs=[];try{imgs=el.querySelectorAll('img,canvas,svg,[aria-label]');}catch(e){}
    for(i=0;i<Math.min(imgs.length,30);i++){
      var img=imgs[i], a=normalized(safeAttr(img,'alt')+' '+safeAttr(img,'aria-label')+' '+safeAttr(img,'title')+' '+safeAttr(img,'src'));
      if(/qr.?code|\bqr\b/.test(a))qr=true;
      if(/\b18\s*\+|^18$/.test(a))age=true;
      try{var rect=img.getBoundingClientRect();if(rect.width>=100&&rect.height>=100&&Math.abs(rect.width-rect.height)<=rect.width*.2&&/img|canvas|svg/i.test(img.tagName))qr=true;}catch(e){}
    }
    return {text:t,knownPromo:safeMatch(el,KNOWN),gamblingLink:!!(ownUrl&&isPromoLink(ownUrl,doc)),
      isLink:tag==='a'||tag==='iframe',overlay:overlay,hasPromoLink:!!promoLink,telegramLink:!!telegramLink,
      adEvidence:/(?:^|[\s_-])(?:ad|ads|advert|advertisement|popunder|adslot|sponsored|publicidade)(?:[\s_-]|$)/.test(mark)||safeAttr(el,'data-ad-slot')!=='',
      qr:qr,age:age,portalContext:portalContext(doc),trustedChallenge:hasKnownChallenge(doc,el)};
  }
  function install(doc){
    if(!doc||!doc.documentElement)return;
    if(doc.documentElement.getAttribute('data-internet-cosmetic')==='1')return;
    doc.documentElement.setAttribute('data-internet-cosmetic','1');
    var scanTimer=0,observer=null,root=doc.documentElement,warned=false;
    function warn(){
      if(warned||doc.getElementById('__internetQrWarning'))return;warned=true;
      var n=doc.createElement('div');n.id='__internetQrWarning';n.setAttribute('role','status');
      n.textContent='Atenção: QR code suspeito. Não escaneie nem envie dados.';
      n.style.cssText='position:fixed!important;top:8px!important;left:50%!important;transform:translateX(-50%)!important;z-index:2147483647!important;background:#132738!important;color:#fff!important;padding:10px 14px!important;border-radius:8px!important;font:14px sans-serif!important;pointer-events:none!important;';
      (doc.body||root).appendChild(n);
      doc.defaultView.setTimeout(function(){try{if(n.parentNode)n.parentNode.removeChild(n);}catch(e){}},4500);
    }
    function hide(el){
      if(!el||el===doc.body||el===root||safeAttr(el,'data-internet-blocked')==='1')return;
      // Never hide an entire functioning player or actual security verification.
      if(safeQuery(el,'video,audio')||hasKnownChallenge(doc,el))return;
      el.setAttribute('data-internet-blocked','1');
      try{el.style.setProperty('display','none','important');el.style.setProperty('visibility','hidden','important');el.style.setProperty('pointer-events','none','important');}catch(e){}
    }
    function inspect(el){
      if(!el||el===doc.body||el===root||safeAttr(el,'data-internet-blocked')==='1')return;
      var data=dataFor(doc,el),decision=classify(data);
      if(decision==='hide'){hide(el);return;}
      if(decision==='warn'){warn();return;}
      // Image/canvas QR may be placed next to a short robot message. Only inspect nearby ancestors.
      var tag=String(el.tagName||'').toLowerCase();
      if(tag==='img'||tag==='canvas'){
        var p=el.parentElement;
        for(var i=0;p&&p!==doc.body&&p!==root&&i<3;i++,p=p.parentElement){
          if(String(p.textContent||'').length>700)break;
          var info=dataFor(doc,p),result=classify(info);
          if(result==='hide'){hide(p);break;}
          if(result==='warn'){warn();break;}
        }
      }
    }
    function scan(){
      scanTimer=0;var style=doc.getElementById('__internetCosmeticCSS');
      if(!style){
        style=doc.createElement('style');style.id='__internetCosmeticCSS';
        // Rules use explicit promo class names; challenge DOM is not matched by these selectors.
        style.textContent='[data-internet-blocked="1"]{display:none!important;visibility:hidden!important;pointer-events:none!important;}';
        (doc.head||root).appendChild(style);
      }
      var exact=[];try{exact=doc.querySelectorAll(KNOWN);}catch(e){}
      for(var e=0;e<Math.min(exact.length,100);e++)inspect(exact[e]);
      var all=[];try{all=doc.querySelectorAll(CANDIDATES);}catch(e){}
      for(var i=0;i<Math.min(all.length,220);i++)inspect(all[i]);
      // Check links by cheap URL/text signals first. Inspect last links too (floating promos often append late).
      var anchors=[];try{anchors=doc.querySelectorAll('a[href]');}catch(e){}
      for(var k=0;k<Math.min(anchors.length,100);k++){
        var a=anchors[k],h=safeAttr(a,'href');
        if(isPromoLink(h,doc)||containsPromo(a.textContent))inspect(a);
      }
      for(var z=Math.max(100,anchors.length-100);z<anchors.length;z++){
        var b=anchors[z],bh=safeAttr(b,'href');
        if(isPromoLink(bh,doc)||containsPromo(b.textContent))inspect(b);
      }
      // Unknown QR images may have no descriptive alt. Only look at images near short robot text.
      var images=[];try{images=doc.querySelectorAll('img');}catch(e){}
      for(var q=Math.max(0,images.length-45);q<images.length;q++){
        var parent=images[q].parentElement;
        for(var depth=0;parent&&parent!==doc.body&&parent!==root&&depth<3;depth++,parent=parent.parentElement){
          var nearby=String(parent.textContent||'');
          if(nearby.length>900)break;
          if(/robot|robo|captcha/i.test(nearby)){inspect(images[q]);break;}
        }
      }
      var frames=[];try{frames=doc.querySelectorAll('iframe');}catch(e){}
      for(var j=0;j<Math.min(frames.length,30);j++){
        var f=frames[j];try{if(f.contentDocument)install(f.contentDocument);}catch(e){}
        if(!f.__internetFrameObserved){
          f.__internetFrameObserved=true;
          f.addEventListener('load',function(event){try{if(event.target.contentDocument)install(event.target.contentDocument);}catch(e){}});
        }
      }
    }
    function schedule(){if(!scanTimer)scanTimer=doc.defaultView.setTimeout(scan,550);}
    doc.addEventListener('click',function(event){
      var el=event.target;
      for(var i=0;el&&el!==root&&i<6;i++,el=el.parentElement){
        if(safeAttr(el,'data-internet-blocked')==='1'){
          event.preventDefault();event.stopImmediatePropagation();return;
        }
        if((safeMatch(el,KNOWN)||String(el.tagName||'').toLowerCase()==='a'||containsPromo(el.textContent)||chillbetText(el.textContent))&&
           !safeQuery(el,'video,audio')&&classify(dataFor(doc,el))==='hide'){
          hide(el);event.preventDefault();event.stopImmediatePropagation();return;
        }
      }
    },true);
    try{observer=new MutationObserver(schedule);observer.observe(doc,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['class','id','src','href','style','aria-label']});}catch(e){}
    scan();
  }
  function boot(){try{install(document);}catch(e){}}
  try{Object.defineProperty(window,'open',{value:function(){return null;},configurable:false,writable:false});}catch(e){}
  if(document.documentElement)boot();else document.addEventListener('DOMContentLoaded',boot,false);
  document.addEventListener('DOMContentLoaded',boot,false);
})();
