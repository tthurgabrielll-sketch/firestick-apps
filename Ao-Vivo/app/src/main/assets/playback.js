/* Read-only playback diagnostics. No player API, manifest or stream is modified. */
(()=>{if(window.__aoVivoMedia)return;
 const collect=()=>{const media=[];const walk=(doc,depth)=>{if(depth>2||!doc)return;for(const v of doc.querySelectorAll('video,audio')){if(media.length>=16)break;media.push(v)}if(depth<2)for(const f of Array.from(doc.querySelectorAll('iframe')).slice(0,12)){try{walk(f.contentDocument,depth+1)}catch(e){}}};walk(document,0);return media};
 const video=()=>{const m=collect();return m.find(x=>!x.paused&&!x.ended&&x.videoWidth)||m.find(x=>!x.paused&&!x.ended)||m.find(x=>x.videoWidth)||m[0]};
 const probe=()=>{const v=video();if(!v)return null;let q={};try{q=v.getVideoPlaybackQuality?v.getVideoPlaybackQuality():{}}catch(e){}
 return {width:v.videoWidth||0,height:v.videoHeight||0,ready:v.readyState,paused:v.paused,ended:v.ended,position:Math.round((v.currentTime||0)*1000),dropped:q.droppedVideoFrames||0,frames:q.totalVideoFrames||0};};
 const fit=()=>{const v=video();if(!v||!v.videoWidth)return false;v.style.setProperty('object-fit','contain','important');return true};
 const fullscreen=()=>{const v=video();if(!v||!v.videoWidth)return false;try{if(v.requestFullscreen){const p=v.requestFullscreen();if(p&&p.catch)p.catch(()=>{});return true}if(v.webkitEnterFullscreen){v.webkitEnterFullscreen();return true}}catch(e){}return false};
 // Preserve site handlers and never synthesize a second click on links or controls.
 let prev=null,at=0,px=0,py=0;
 document.addEventListener('click',e=>{
   const v=e.target;
   if(!e.isTrusted||e.defaultPrevented||!v||v.tagName!=='VIDEO'||!v.videoWidth||v.closest('a,button,[role=button]'))return;
   const time=performance.now();
   if(prev===v&&time-at<450&&Math.abs(px-e.clientX)<28&&Math.abs(py-e.clientY)<28){
     prev=null;
     if(document.fullscreenElement||document.webkitFullscreenElement||v.ontogglefullscreen)return;
     try{if(v.requestFullscreen){const pending=v.requestFullscreen();if(pending&&pending.catch)pending.catch(()=>{});}else if(v.webkitEnterFullscreen)v.webkitEnterFullscreen();}catch(_){}
   }else{prev=v;at=time;px=e.clientX;py=e.clientY;}
 },false);
 window.__aoVivoMedia={probe,fit,fullscreen};
})();
