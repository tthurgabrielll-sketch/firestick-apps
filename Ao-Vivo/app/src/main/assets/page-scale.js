(function(percent){
 if(!/^https?:$/.test(location.protocol)||!document.documentElement)return;
 if(!window.__aoScale){
  const root=document.documentElement, original=root.style.getPropertyValue('zoom'),priority=root.style.getPropertyPriority('zoom');
  let scale=100;
  function apply(){
   if(document.fullscreenElement||document.webkitFullscreenElement||scale===100){
    if(original)root.style.setProperty('zoom',original,priority);else root.style.removeProperty('zoom');
   }else root.style.setProperty('zoom',String(scale/100),'important');
  }
  document.addEventListener('fullscreenchange',apply);
  document.addEventListener('webkitfullscreenchange',apply);
  window.__aoScale=value=>{if(scale===value)return;scale=value;apply()};
 }
 window.__aoScale(percent);
})
