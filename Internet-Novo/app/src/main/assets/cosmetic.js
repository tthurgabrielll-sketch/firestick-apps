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
    var h=hostOf(href,doc);
    if(gamblingHost(h))return true;
    if(/(^|\.)(?:doubleclick\.net|googlesyndication\.com|adsterra\.com|popads\.net|popcash\.net|propellerads\.com|monetag\.com|adnxs\.com|exoclick\.com|clickadu\.com)$/.test(h))return true;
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
  var KNOWN='[class~="adOverlay"],[id="adOverlay"],[class~="adWrapper"],[id="adWrapper"],[class~="adClose"],[id="adClose"],[class~="closeAd"],[id="closeAd"],[class~="adclose"],[id="adclose"],[class~="ad-overlay-close"],[id="ad-overlay-close"],[class~="ad-close"],[id="ad-close"],[class~="close-ad"],[id="close-ad"],[class~="ad-close-button"],[aria-label="Fechar anúncio"],[aria-label="Close ad"],[class*="chillbet-banner"],[id*="chillbet-banner"],[class*="chillbet-ad"],[id*="chillbet-ad"],[class*="chillbet-popup"],[id*="chillbet-popup"],.mc-bonus-banner,.mc-unitv-banner,[class*="mc-bonus"],[id*="mc-bonus"],[class*="bonus-banner"],[id*="bonus-banner"],[class*="telegram-bonus"],[id*="telegram-bonus"],[class*="casino-ad"],[class*="betting-ad"],.ad-container,.ad-banner,.ad-overlay,.popup-ad,.popunder,.advertisement,.advertising-banner,[data-ad-slot],ins.adsbygoogle';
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
  var CLOSE='button,[role="button"],[class*="close"],[id*="close"],[class*="dismiss"],[aria-label],[title]';
  function blocked(el){return safeAttr(el,'data-internet-blocked')==='1';}
  function closeControl(el){
    var text=normalized(String(el.textContent||'').slice(0,80));
    var name=normalized(safeAttr(el,'aria-label')+' '+safeAttr(el,'title')+' '+safeAttr(el,'class')+' '+safeAttr(el,'id'));
    return /^(?:x|×|✕|✖|✗|close|fechar|dismiss)$/.test(text)||/(?:^|[\s_-])(?:close|dismiss|fechar)(?:[\s_-]|$)/.test(name);
  }
  function adWrapper(el){
    return /(?:^|[\s_-])(?:ad|ads|advert|advertisement|publicidade|chillbet|popunder|bannerads)(?:[\s_-]|$)|(?:ad|ads)(?:overlay|wrapper|container|holder|slot|close|banner)|chillbet/.test(marker(el));
  }
  // Bounded text extraction: textContent on a live catalog/player subtree can
  // allocate enormous strings every time a counter or card changes.
  function shortText(el,limit){
    var out='',walker,n,count=0;
    try{
      walker=el.ownerDocument.createTreeWalker(el,4,null,false);
      while((n=walker.nextNode())&&count++<48&&out.length<limit)out+=' '+String(n.nodeValue||'').slice(0,limit-out.length);
    }catch(e){return '';}
    return out.slice(0,limit);
  }
  function dataFor(doc,el,portal){
    var tag=String(el.tagName||'').toLowerCase(), mark=marker(el);
    var t=shortText(el,900), ownUrl=safeAttr(el,'href')||safeAttr(el,'src');
    var known=safeMatch(el,KNOWN), ownPromo=ownUrl&&isPromoLink(ownUrl,doc);
    var possibleText=chillbetText(t)||containsPromo(t)||gamblingText(t);
    var robot=/robot|robo|captcha/i.test(t);
    // Avoid subtree searches and layout reads for ordinary controls, frames and media updates.
    if(!known&&!ownPromo&&!possibleText&&!robot)return {text:'',trustedChallenge:false};
    var promoLink=!!ownPromo,telegramLink=/^(?:t\.me|telegram\.me|telegram\.org)$/.test(hostOf(ownUrl,doc));
    if(possibleText||robot){
      var links=[];try{links=el.querySelectorAll('a[href]');}catch(e){}
      for(var i=0;i<Math.min(links.length,12);i++){
        var lh=safeAttr(links[i],'href'), host=hostOf(lh,doc);
        promoLink=promoLink||isPromoLink(lh,doc);telegramLink=telegramLink||/^(?:t\.me|telegram\.me|telegram\.org)$/.test(host);
      }
    }
    var overlay=/overlay|popup|modal|dialog/.test(mark)||safeAttr(el,'role')==='dialog'||tag==='dialog';
    if(possibleText&&!overlay){try{var st=doc.defaultView.getComputedStyle(el);overlay=st.position==='fixed'||st.position==='sticky'||st.position==='absolute';}catch(e){}}
    var qr=false,age=false;
    if(robot){
      qr=/(?:\bqr\b|qrcode|qr-code|qr code)/.test(mark+' '+normalized(safeAttr(el,'alt'))+' '+normalized(t));
      age=/\b18\s*\+|(?:^|\s)18(?:\s|$)/.test(normalized(t+' '+safeAttr(el,'aria-label')+' '+safeAttr(el,'alt')));
      var imgs=[];try{imgs=el.querySelectorAll('img,canvas,svg,[aria-label]');}catch(e){}
      for(var j=0;j<Math.min(imgs.length,24);j++){
        var img=imgs[j], a=normalized(safeAttr(img,'alt')+' '+safeAttr(img,'aria-label')+' '+safeAttr(img,'title')+' '+safeAttr(img,'src'));
        if(/qr.?code|\bqr\b/.test(a))qr=true;
        if(/\b18\s*\+|^18$/.test(a))age=true;
        if(!qr)try{var r=img.getBoundingClientRect();if(r.width>=100&&r.height>=100&&Math.abs(r.width-r.height)<=r.width*.2&&/img|canvas|svg/i.test(img.tagName))qr=true;}catch(e){}
      }
    }
    return {text:t,knownPromo:known,gamblingLink:!!ownPromo,isLink:tag==='a'||tag==='iframe',overlay:overlay,hasPromoLink:promoLink,telegramLink:!!telegramLink,
      adEvidence:adWrapper(el)||safeAttr(el,'data-ad-slot')!=='',qr:qr,age:age,portalContext:portal,trustedChallenge:hasKnownChallenge(doc,el)};
  }
  function install(doc){
    if(!doc||!doc.documentElement)return;
    if(doc.documentElement.getAttribute('data-internet-cosmetic')==='1')return;
    doc.documentElement.setAttribute('data-internet-cosmetic','1');
    var root=doc.documentElement,warned=false,portal=portalContext(doc),timer=0,queue=[],seen=typeof WeakSet==='function'?new WeakSet():null;
    var inspected=0,batches=0;
    function warn(){
      if(warned||doc.getElementById('__internetQrWarning'))return;warned=true;
      var n=doc.createElement('div');n.id='__internetQrWarning';n.setAttribute('role','status');
      n.textContent='Atenção: QR code suspeito. Não escaneie nem envie dados.';
      n.style.cssText='position:fixed!important;top:8px!important;left:50%!important;transform:translateX(-50%)!important;z-index:2147483647!important;background:#132738!important;color:#fff!important;padding:10px 14px!important;border-radius:8px!important;font:14px sans-serif!important;pointer-events:none!important;';
      (doc.body||root).appendChild(n);
      doc.defaultView.setTimeout(function(){try{if(n.parentNode)n.parentNode.removeChild(n);}catch(e){}},4500);
    }
    function hasLiveMedia(el,ignore){
      if(matchesMedia(el))return true;
      var nodes=[];try{nodes=el.querySelectorAll('video,audio,iframe');}catch(e){}
      for(var i=0;i<Math.min(nodes.length,25);i++){
        var m=nodes[i];
        if(ignore&&(ignore===m||ignore.contains(m)))continue;
        var parent=m;var inBlocked=false;
        while(parent&&parent!==el){if(blocked(parent)){inBlocked=true;break;}parent=parent.parentElement;}
        if(inBlocked||isPromoLink(safeAttr(m,'src'),doc))continue;
        return true;
      }
      return nodes.length>25;
    }
    function matchesMedia(el){return safeMatch(el,'video,audio');}
    function hideOnly(el){
      if(!el||el===doc.body||el===root||blocked(el)||hasKnownChallenge(doc,el)||hasLiveMedia(el,null))return false;
      el.setAttribute('data-internet-blocked','1');
      try{el.style.setProperty('display','none','important');el.style.setProperty('visibility','hidden','important');el.style.setProperty('pointer-events','none','important');}catch(e){}
      return true;
    }
    // A blocked creative can leave a black bar and a separate X control. Collapse only its own
    // wrapper: confirmed ad descendant, no live player/challenge, and a precise ad marker OR
    // a thin wrapper whose only remaining visible element is the close control.
    function collapseResidual(child){
      var p=child.parentElement;
      for(var depth=0;p&&p!==doc.body&&p!==root&&depth<4;depth++,p=p.parentElement){
        if(blocked(p)){child=p;continue;}
        if(hasKnownChallenge(doc,p)||hasLiveMedia(p,child))break;
        var r;try{r=p.getBoundingClientRect();}catch(e){break;}
        var compact=r.width>=36&&r.height<=Math.min(190,doc.defaultView.innerHeight*.36);
        var close=closeControl(child),other=false,children=p.childNodes||[];
        for(var k=0;k<Math.min(children.length,36);k++){
          var node=children[k];
          if(node===child||node.nodeType===1&&blocked(node)){if(node.nodeType===1&&closeControl(node))close=true;continue;}
          if(node.nodeType===3){if(normalized(node.textContent))other=true;continue;}
          if(node.nodeType!==1)continue;
          if(closeControl(node)){close=true;continue;}
          var c=safeQuery(node,CLOSE);
          if(c&&closeControl(c)&&normalized(node.textContent)===normalized(c.textContent)&&!safeQuery(node,'img,video,audio,iframe')){close=true;continue;}
          if(String(node.textContent||'').trim()||safeMatch(node,'img,canvas,svg,iframe,a,button,input')||safeQuery(node,'img,canvas,svg,iframe,a,button,input'))other=true;
        }
        if(children.length>36)other=true;
        if((adWrapper(p)&&!other)||(compact&&close&&!other)){
          if(hideOnly(p)){child=p;continue;}
        }
        break;
      }
    }
    function hide(el){
      if(hideOnly(el))collapseResidual(el);
    }
    function inspect(el){
      if(!el||el===doc.body||el===root||blocked(el)||!el.isConnected&& !root.contains(el))return;
      inspected++;
      var tag=String(el.tagName||'').toLowerCase();
      if(tag==='iframe'){
        try{if(el.contentDocument)install(el.contentDocument);}catch(e){}
        if(!el.__internetFrameObserved){el.__internetFrameObserved=true;el.addEventListener('load',function(e){try{if(e.target.contentDocument)install(e.target.contentDocument);}catch(_){};});}
      }
      // An ad can add a new X control after the creative was already hidden.
      if(adWrapper(el)||/overlay|popup|banner|promo|dialog/.test(marker(el))||safeMatch(el,'button,[role=dialog]')){
        var hidden=safeQuery(el,'[data-internet-blocked="1"]');if(hidden)collapseResidual(hidden);
      }
      var decision=classify(dataFor(doc,el,portal));
      if(decision==='hide'){hide(el);return;}
      if(decision==='warn'){warn();return;}
      if(tag==='img'||tag==='canvas'){
        var p=el.parentElement;
        for(var i=0;p&&p!==doc.body&&p!==root&&i<3;i++,p=p.parentElement){
          var t=shortText(p,701);if(t.length>700)break;
          if(!/robot|robo|captcha|chillbet/i.test(t))continue;
          var result=classify(dataFor(doc,p,portal));
          if(result==='hide'){hide(p);break;}
          if(result==='warn'){warn();break;}
        }
      }
    }
    var WATCH=CANDIDATES+',a[href],img';
    function enqueue(el,subtree){
      if(!el||el.nodeType!==1||el===root||el===doc.body||blocked(el))return;
      // Streaming widgets frequently replace small unmarked divs/spans. Avoid
      // queuing every leaf; discover candidates for a newly inserted subtree
      // once and only classify relevant elements.
      if(!subtree&&!safeMatch(el,WATCH))return;
      if(subtree&&!safeMatch(el,WATCH)&&!el.firstElementChild)return;
      var priority=safeMatch(el,KNOWN);
      if(queue.length>=180){if(!priority)return;var dropped=queue.pop();if(seen&&dropped)seen.delete(dropped.el);}
      if(!seen||!seen.has(el)){if(seen)seen.add(el);var task={el:el,subtree:subtree};if(priority)queue.unshift(task);else queue.push(task);}
    }
    function schedule(){
      if(!timer&&queue.length)timer=doc.defaultView.setTimeout(flush,750);
    }
    function flush(){
      timer=0;batches++;
      var start=Date.now(),count=0;
      while(queue.length&&count<36&&(count===0||Date.now()-start<7)){
        var item=queue.shift(),el=item.el;if(seen)seen.delete(el);
        if(!root.contains(el)||blocked(el))continue;
        count++;if(safeMatch(el,WATCH))inspect(el);
        if(item.subtree&&!blocked(el)){
          var children=[];try{children=el.querySelectorAll(WATCH);}catch(e){}
          for(var i=0;i<Math.min(children.length,20);i++)enqueue(children[i],false);
        }
      }
      schedule();
    }
    function initial(){
      if(!doc.getElementById('__internetCosmeticCSS')){
        var st=doc.createElement('style');st.id='__internetCosmeticCSS';
        st.textContent='[data-internet-blocked="1"]{display:none!important;visibility:hidden!important;pointer-events:none!important;}';
        (doc.head||root).appendChild(st);
      }
      var exact=[],rest=[];try{exact=doc.querySelectorAll(KNOWN);rest=doc.querySelectorAll(WATCH);}catch(e){}
      // Prioritize known advertisements, and limit the single initial traversal.
      for(var i=0;i<Math.min(exact.length,75);i++)enqueue(exact[i],false);
      for(var j=0;j<Math.min(rest.length,105);j++)enqueue(rest[j],false);
      if(timer){doc.defaultView.clearTimeout(timer);timer=0;}flush();
    }
    // Lightweight diagnostics for automated tests and no immutable user/site data.
    try{Object.defineProperty(doc.defaultView,'__internetCosmeticStats',{value:function(){return {inspected:inspected,batches:batches,pending:queue.length};},configurable:false});}catch(e){}
    doc.addEventListener('click',function(event){
      var el=event.target;
      for(var i=0;el&&el!==root&&el!==doc.body&&i<6;i++,el=el.parentElement){
        if(blocked(el)){event.preventDefault();event.stopImmediatePropagation();return;}
        if(safeMatch(el,WATCH)&&classify(dataFor(doc,el,portal))==='hide'&&!hasLiveMedia(el,null)){
          hide(el);event.preventDefault();event.stopImmediatePropagation();return;
        }
      }
    },true);
    try{
      var observer=new MutationObserver(function(records){
        for(var i=0;i<Math.min(records.length,100);i++){
          var rec=records[i],target=rec.target.nodeType===1?rec.target:rec.target.parentElement;
          if(rec.type==='attributes'){
            if(safeMatch(target,WATCH)&&!blocked(target))enqueue(target,false);
          }else if(rec.type==='characterData'){
            var t=String(rec.target.textContent||'');if(/robot|robo|captcha|chillbet|bonus|apostas/i.test(t))enqueue(target,false);
          }else{
            if(safeMatch(target,CANDIDATES)&&!blocked(target))enqueue(target,false);
            for(var j=0;j<Math.min(rec.addedNodes.length,20);j++){
              var added=rec.addedNodes[j];if(added.nodeType===1&&added.tagName!=='SCRIPT'&&added.tagName!=='STYLE'){
                if(safeMatch(added,CLOSE)&&closeControl(added)&&target){var already=safeQuery(target,'[data-internet-blocked="1"]');if(already)collapseResidual(already);}
                enqueue(added,true);
              }
            }

          }
          if(queue.length>=180)break;
        }
        schedule();
      });
      // Ignore continuously animated style attributes and playback time counters.
      observer.observe(doc,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['class','id','src','href','aria-label','data-ad-slot']});
    }catch(e){}
    initial();
    if(doc.readyState==="loading")doc.addEventListener("DOMContentLoaded",initial,{once:true});
  }
  function boot(){try{install(document);}catch(e){}}
  try{Object.defineProperty(window,'open',{value:function(){return null;},configurable:false,writable:false});}catch(e){}
  if(document.documentElement)boot();else document.addEventListener('DOMContentLoaded',boot,false);
  document.addEventListener('DOMContentLoaded',boot,false);
})();
