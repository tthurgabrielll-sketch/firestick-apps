(function (rx,ry) {
  'use strict';
  // Installed at document start in each permitted frame, or invoked directly by the remote.
  // Never use a fill/crop scaling mode for an actual player. A video's intrinsic
  // aspect ratio is authoritative; black letter/pillar-boxing is intentional.
  function installFit(doc){
    if(!doc||!doc.documentElement||doc.getElementById('__internetFitCSS'))return;
    var style=doc.createElement('style');style.id='__internetFitCSS';
    style.textContent='video[controls],video[data-internet-fit="1"]{object-fit:contain!important;object-position:50% 50%!important;}'+
      'video:fullscreen{width:100%!important;height:100%!important;max-width:100%!important;max-height:100%!important;object-fit:contain!important;object-position:center!important;transform:none!important;}'+
      ':fullscreen video{object-fit:contain!important;object-position:center!important;}'+
      'video:-webkit-full-screen{width:100%!important;height:100%!important;object-fit:contain!important;object-position:center!important;transform:none!important;}'+
      ':-webkit-full-screen video{object-fit:contain!important;object-position:center!important;}';
    (doc.head||doc.documentElement).appendChild(style);
  }
  function fit(v){
    if(!v||String(v.tagName).toLowerCase()!=='video')return;
    try{
      installFit(v.ownerDocument);v.setAttribute('data-internet-fit','1');
      // Also override an inline object-fit:cover rule in a real player, without
      // changing its bounding box, dimensions, playback speed or source.
      v.style.setProperty('object-fit','contain','important');
      v.style.setProperty('object-position','center','important');
    }catch(e){}
  }
  function attr(el,k){return el&&el.getAttribute?el.getAttribute(k)||'':'';}
  function matches(el,s){try{var f=el.matches||el.webkitMatchesSelector;return !!(f&&f.call(el,s));}catch(e){return false;}}
  var excluded='[data-internet-blocked="1"],.g-recaptcha,.h-captcha,.cf-turnstile,[data-sitekey],.mc-bonus-banner,.mc-unitv-banner,.ad-overlay,.popup-ad,.popunder,[data-ad-slot]';
  function badFrame(el){
    var src=attr(el,'src').toLowerCase();
    return /recaptcha|hcaptcha|turnstile|challenges\.cloudflare|captcha-delivery|arkoselabs|doubleclick|googlesyndication|adsterra|popads|chill[-_]?bet|telegr(?:am|\.me)|(?:^|[./])(?:bet|casino|cassino|apostas)(?:[./]|$)/.test(src);
  }
  function find(doc,x,y,depth){
    if(depth>3)return null;
    var hit=doc.elementFromPoint(x,y);if(!hit)return null;
    var p=hit;
    for(var i=0;p&&i<7;i++,p=p.parentElement)if(matches(p,excluded))return null;
    function visibleAt(el){
      var r=el.getBoundingClientRect();
      return r.width>=120&&r.height>=70&&x>=r.left&&x<=r.right&&y>=r.top&&y<=r.bottom;
    }
    if(String(hit.tagName||'').toLowerCase()==='iframe'){
      if(badFrame(hit)||!visibleAt(hit))return null;
      try{
        var inner=hit.contentDocument,r=hit.getBoundingClientRect();
        if(inner&&inner.defaultView){
          var child=find(inner,(x-r.left)*inner.defaultView.innerWidth/r.width,(y-r.top)*inner.defaultView.innerHeight/r.height,depth+1);
          if(child&&child.video)return {video:child.video,frame:hit,doc:child.doc||inner};
        }
      }catch(e){}
      return {frame:hit,doc:doc};
    }
    var videos=doc.querySelectorAll('video');
    for(var j=0;j<Math.min(videos.length,25);j++){
      var v=videos[j];
      if(visibleAt(v)&&(v===hit||v.parentElement&&v.parentElement.contains(hit)))return {video:v,doc:doc};
    }
    p=hit;
    for(var a=0;p&&a<4;a++,p=p.parentElement){
      var label=(attr(p,'id')+' '+attr(p,'class')+' '+attr(p,'aria-label')).toLowerCase();
      if(/(?:^|[\s_-])(?:video-player|videoplayer|player-container|player-frame|player-wrapper|player)(?:[\s_-]|$)/.test(label)&&visibleAt(p)&&
         !p.querySelector('.g-recaptcha,.h-captcha,.cf-turnstile,[data-sitekey]'))return {region:p,doc:doc};
    }
    return null;
  }
  function play(v){
    // This runs only after an intentional second OK/tap. Never pause, seek, speed up or skip.
    try{
      if(v&&v.paused&&typeof v.play==='function'){
        var promise=v.play();if(promise&&promise.catch)promise.catch(function(){});
      }
    }catch(e){}
  }
  function activate(found){
    if(!found)return 'not-player';
    if(found.video){fit(found.video);play(found.video);}
    var target=found.video||found.frame;
    if(!target)return 'player-fallback';
    if(!found.video&&found.frame&&!target.hasAttribute('allowfullscreen')&&!/\bfullscreen\b/i.test(attr(target,'allow')))return 'player-fallback';
    if(found.doc.fullscreenElement||found.doc.webkitFullscreenElement)return 'fullscreen-active';
    var request=target.requestFullscreen||target.webkitRequestFullscreen||target.webkitRequestFullScreen;
    if(typeof request!=='function')return 'player-fallback';
    try{var result=request.call(target);if(result&&result.catch)result.catch(function(){});return 'fullscreen-requested';}
    catch(e){return 'player-fallback';}
  }
  try{
    if(typeof rx==='number'&&typeof ry==='number'){
      var w=window.innerWidth,h=window.innerHeight;
      return activate(find(document,Math.max(0,Math.min(w-1,w*rx)),Math.max(0,Math.min(h-1,h*ry)),0));
    }
    if(window.__internetPlayerClicks)return 'installed';
    window.__internetPlayerClicks=true;
    installFit(document);
    document.addEventListener('DOMContentLoaded',function(){installFit(document);},{once:true});
    // Capture one play event per actual video instead of polling all frames.
    document.addEventListener('playing',function(e){
      var v=e.target;if(String(v.tagName||'').toLowerCase()!=='video')return;
      var r=v.getBoundingClientRect();if(r.width>=120&&r.height>=70)fit(v);
    },true);
    var last=0,lastX=0,lastY=0;
    document.addEventListener('click',function(e){
      if(!e.isTrusted)return;
      var time=Date.now(),x=e.clientX,y=e.clientY;
      var second=last&&time>last&&time-last<=600&&Math.abs(x-lastX)<=18&&Math.abs(y-lastY)<=18;
      last=second?0:time;lastX=x;lastY=y;
      if(!second)return;
      var target=find(document,x,y,0);
      // Preserve ordinary clicks and unknown/custom controls; only suppress the second
      // toggle when we positively identify a native HTML video in this document.
      if(!target||!target.video)return;
      // A second click on a genuine video must not toggle playback back off.
      e.preventDefault();e.stopImmediatePropagation();
      activate(target);
    },true);
    return 'installed';
  }catch(e){return 'not-player';}
})
