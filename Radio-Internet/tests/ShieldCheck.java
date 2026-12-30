package com.firetv.internet;
public class ShieldCheck {
 static int count=0;static void check(boolean v,String name){if(!v)throw new AssertionError(name);count++;}
 public static void main(String[] a){
  check(Shields.block("https://ads.doubleclick.net/x"),"ad subdomain");
  check(Shields.block("https://ads.adnxs.com/x"),"ad network");
  check(Shields.block("https://www.youtube.com/api/stats/ads"),"youtube stats ads");
  check(Shields.block("https://www.youtube-nocookie.com/pagead/x"),"embedded ads");
  check(Shields.block("https://rr.googlevideo.com/videoplayback?oad=1"),"explicit ad");
  check(Shields.block("https://rr.googlevideo.com/videoplayback?%6fad=1"),"encoded explicit ad");
  check(!Shields.block("https://rr.googlevideo.com/videoplayback?id=legitimate"),"do not block video");
  check(!Shields.block("https://www.youtube.com/youtubei/v1/player"),"do not block player metadata");
  check(!Shields.block("https://www.google.com/search?q=ads"),"do not block search");
  check(!Shields.block("https://doubleclick.net.example.com/"),"domain boundary");
  check(!Shields.allowed("intent://app"),"external intent");
  check(!Shields.sameSite("https://example.com.br","https://other.com.br"),"public suffix");
  check(Shields.sameSite("https://www.example.com.br","https://player.example.com.br"),"same site");
  try{Shields.loadHosts(new java.io.ByteArrayInputStream("new-ad.example\nvideo.googlevideo.com\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));}catch(Exception e){throw new AssertionError(e);}
  check(Shields.block("https://a.new-ad.example/ad"),"extended host/subdomain");
  check(!Shields.block("https://video.googlevideo.com/videoplayback?id=legitimate"),"exclude legitimate CDN from aggregate");
  NavigationGuard guard=new NavigationGuard();guard.approve("https://www.example.com/watch");
  check(guard.permits("https://example.com/next"),"same canonical host");
  check(!guard.permits("https://tracker.example.com/redirect"),"different subdomain not silently trusted");
  check(!guard.permits("http://www.example.com/"),"downgrade");
  check(!guard.permits("https://www.example.com:8443/"),"alternate port");
  guard.approve("https://first.github.io/");check(!guard.permits("https://second.github.io/"),"shared-host tenant isolation");
  guard.approve("http://example.org");check(guard.permits("https://example.org/"),"HTTPS upgrade");
  guard.approve("https://example.org/watch");
  check(guard.acceptInSite("https://example.org/next","",false,true),"initial same-host redirect");
  guard.committed();
  check(!guard.acceptInSite("https://example.org/popunder","https://example.org/watch",false,false),"unsolicited same-host path");
  check(!guard.acceptInSite("https://example.org/popunder","https://example.org/watch",true,true),"gesture inherited by redirect");
  check(guard.acceptInSite("https://example.org/channel","https://example.org/watch",true,false),"intentional same-host selection");
  check(guard.acceptInSite("https://example.org/video","https://example.org/watch",false,true),"redirect after intentional selection");
  check(!guard.acceptInSite("https://other.example/","https://example.org/watch",true,false),"host pin holds");
  check(NavigationGuard.sameDestination("https://example.org/watch#one","https://example.org/watch#two"),"direct link fragment normalized");
  check(!NavigationGuard.sameDestination("https://example.org/watch","https://example.org/ads"),"link destination not forged");
  System.out.println("PASS "+count+" checks");
 }
}

