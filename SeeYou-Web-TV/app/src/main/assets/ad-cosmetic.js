(function(){
  // Only explicitly marked advertising surfaces; never hide arbitrary overlays, players or verification prompts.
  const install=()=>{
    if(document.getElementById('__webtv_ad_css')||!document.documentElement)return;
    const s=document.createElement('style');s.id='__webtv_ad_css';
    s.textContent='.adsbygoogle,ins.adsbygoogle,[data-ad-slot],[data-ad-unit],iframe[src*="doubleclick.net/"],iframe[src*="googlesyndication.com/"],iframe[src*="adsterra.com/"],iframe[src*="popads.net/"]{display:none!important}';
    (document.head||document.documentElement).appendChild(s);
  };
  install();document.addEventListener('DOMContentLoaded',install,{once:true});
})();
