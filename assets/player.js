(function(){
 if(window.__tvInstalled)return;
 window.__tvInstalled=true;
 var style=document.createElement('style');
 style.textContent='.ad-placeholder,.adsbygoogle,.ad-container:empty,.ad-close-button,.video-ad-overlay,.ytp-ad-overlay-container,.ytp-ad-overlay-close-button,ytd-promoted-video-renderer,ytd-display-ad-renderer,iframe[src*="doubleclick.net"]{display:none!important} video:fullscreen,:fullscreen video{object-fit:contain!important}video:-webkit-full-screen{object-fit:contain!important}';
 document.documentElement.appendChild(style);
 var last=0,target,active;
 function track(v){
  if(v.tagName!=='VIDEO')return;
  active=v;
  var player=document.getElementById('movie_player');
  if(player&&player.contains(v)&&player.setPlaybackQualityRange&&(!navigator.connection||(!navigator.connection.saveData&&navigator.connection.downlink>=5))){
   try{player.setPlaybackQualityRange('hd720','highres');}catch(err){}
  }
 }
 var initial=document.querySelectorAll('video');
 for(var i=0;i<initial.length;i++){
  if(!initial[i].paused&&!initial[i].ended)track(initial[i]);
 }
 function activate(e){
  var v=e.target;
  if(v.closest('button,a,input,select,[role=button],textarea'))return;
  if(v.tagName!='VIDEO'){
   var box=v.closest('.video-js,.html5-video-player,.jwplayer,.plyr,[data-player]');
   v=box&&box.querySelector('video');
  }
  if(!v)return;
  var now=Date.now();
  if(v===target&&now-last<400){
   last=0;e.stopImmediatePropagation();e.preventDefault();
   try{var p=v.play();if(p)p.catch(function(){});}catch(err){}
   var full=v.requestFullscreen||v.webkitRequestFullscreen;
   if(full&&!document.fullscreenElement&&!document.webkitFullscreenElement){
    var promise=full.call(v);if(promise)promise.catch(function(){});
   }
  }else{target=v;last=now;}
 }
 document.addEventListener('click',activate,true);
 document.addEventListener('dblclick',function(e){if(target&&last===0&&e.target===target)e.stopImmediatePropagation();},true);
 document.addEventListener('playing',function(e){track(e.target);},true);
 window.__tvPlaying=function(){return !!(active&&document.contains(active)&&!active.paused&&!active.ended&&active.readyState>=3&&active.currentTime>0);};
})();
