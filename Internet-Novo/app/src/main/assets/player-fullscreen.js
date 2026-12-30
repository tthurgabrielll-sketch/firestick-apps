(function (rx,ry) {
  'use strict';
  try {
    var w=window.innerWidth,h=window.innerHeight;
    var x=Math.max(0,Math.min(w-1,w*rx)),y=Math.max(0,Math.min(h-1,h*ry));
    var hit=document.elementFromPoint(x,y);if(!hit)return 'not-player';
    function attr(el,k){return el&&el.getAttribute?el.getAttribute(k)||'':'';}
    function matches(el,s){try{var f=el.matches||el.webkitMatchesSelector;return f&&f.call(el,s);}catch(e){return false;}}
    var excluded='[data-internet-blocked="1"],.g-recaptcha,.h-captcha,.cf-turnstile,[data-sitekey],.mc-bonus-banner,.mc-unitv-banner,.ad-overlay,.popup-ad,.popunder,[data-ad-slot]';
    function badFrame(el){var src=attr(el,'src').toLowerCase();return /recaptcha|hcaptcha|turnstile|challenges\.cloudflare|captcha-delivery|arkoselabs|doubleclick|googlesyndication|adsterra|popads|telegr(?:am|\.me)|(?:^|[./])(?:bet|casino|cassino|apostas)(?:[./]|$)/.test(src);}
    var p=hit;
    for(var i=0;p&&i<7;i++,p=p.parentElement)if(matches(p,excluded))return 'not-player';
    function visibleAt(el){
      var r=el.getBoundingClientRect();
      return r.width>=120&&r.height>=70&&x>=r.left&&x<=r.right&&y>=r.top&&y<=r.bottom;
    }
    var target=null,frame=false,region=false;
    if(String(hit.tagName||'').toLowerCase()==='iframe'){
      if(badFrame(hit)||!visibleAt(hit))return 'not-player';
      target=hit;frame=true;
    }else{
      var videos=document.querySelectorAll('video');
      for(var j=0;j<Math.min(videos.length,25);j++){
        var v=videos[j];if(!visibleAt(v))continue;
        if(v===hit||v.parentElement&&v.parentElement.contains(hit)){
          target=v;break;
        }
      }
      if(!target){
        p=hit;
        for(var a=0;p&&a<4;a++,p=p.parentElement){
          var label=(attr(p,'id')+' '+attr(p,'class')+' '+attr(p,'aria-label')).toLowerCase();
          if(/(?:^|[\s_-])(?:video-player|videoplayer|player-container|player-frame|player-wrapper|player)(?:[\s_-]|$)/.test(label)&&visibleAt(p)&&!
             p.querySelector('.g-recaptcha,.h-captcha,.cf-turnstile,[data-sitekey]')){
            region=true;break;
          }
        }
      }
    }
    if(!target)return region?'player-fallback':'not-player';
    if(frame&&!target.hasAttribute('allowfullscreen')&&!/\bfullscreen\b/i.test(attr(target,'allow')))return 'player-fallback';
    if(document.fullscreenElement||document.webkitFullscreenElement)return 'fullscreen-active';
    var request=target.requestFullscreen||target.webkitRequestFullscreen||target.webkitRequestFullScreen;
    if(typeof request!=='function')return 'player-fallback';
    try{
      var result=request.call(target);
      if(result&&typeof result.catch==='function')result.catch(function(){});
      return 'fullscreen-requested';
    }catch(e){return 'player-fallback';}
  }catch(e){return 'not-player';}
})
