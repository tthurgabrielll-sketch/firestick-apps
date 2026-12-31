package br.com.seeyou.webtv;
import java.util.*;
public class WebPolicyTest{
 static int n=0;
 static void check(boolean x,String s){if(!x)throw new AssertionError(s);n++;}
 public static void main(String[] a){
  Map<String,String> video=Collections.singletonMap("Sec-Fetch-Dest","video"),script=Collections.singletonMap("Sec-Fetch-Dest","script");
  check(WebPolicy.firstParty("https://seeyou.tube/"),"home");
  check(WebPolicy.livePage("https://seeyou.tube/live"),"live route");
  check(WebPolicy.livePage("https://www.seeyou.tube/tv/ao-vivo?x=1"),"nested live route");
  check(WebPolicy.livePage("https://seeyou.tube/#/live"),"hash live route");
  check(!WebPolicy.livePage("https://seeyou.tube/series/live-action"),"not live route");
  check(!WebPolicy.livePage("https://seeyou.tube.evil.test/live"),"reject spoofed live route");
  check(WebPolicy.firstParty("https://www.seeyou.tube/filmes"),"subdomain");
  check(!WebPolicy.firstParty("https://seeyou.tube.evil.test/"),"lookalike");
  check(!WebPolicy.firstParty("http://seeyou.tube/"),"https only");
  check(!WebPolicy.firstParty("https://user@seeyou.tube/"),"userinfo");
  check(!WebPolicy.topAllowed(WebPolicy.HOME,"https://unknown.example/",true),"no external redirects");
  check(WebPolicy.topAllowed(WebPolicy.HOME,"https://accounts.google.com/",true),"explicit login");
  check(!WebPolicy.topAllowed(WebPolicy.HOME,"https://accounts.google.com/",false),"not unsolicited login");
  check(WebPolicy.topAllowed("https://accounts.google.com/","https://accounts.google.com/next",false),"auth chain");
  check(!WebPolicy.shouldBlock("https://seeyou.tube/catalog","GET",script,CommunityIndex.Match.GENERAL),"catalog");
  check(WebPolicy.shouldBlock("https://doubleclick.net/track","GET",script,CommunityIndex.Match.NONE),"explicit ad");
  check(WebPolicy.shouldBlock("https://chillbet.example/x","GET",script,CommunityIndex.Match.NONE),"bet");
  check(WebPolicy.shouldBlock("https://random.example/ad.js","GET",script,CommunityIndex.Match.STRICT),"strict popup");
  check(WebPolicy.shouldBlock("https://random.example/promo.mp4","GET",video,CommunityIndex.Match.GENERAL),"ad marked media");
  check(!WebPolicy.shouldBlock("https://cdn.example/video.mp4","GET",video,CommunityIndex.Match.GENERAL),"general media safe");
  check(WebPolicy.shouldBlock("https://cdn.example/video.mp4","GET",video,CommunityIndex.Match.STRICT),"strict media remains blocked");
  check(!WebPolicy.shouldBlock("https://cdn.example/video.mp4","GET",video,CommunityIndex.Match.NONE),"allow ordinary media");
  check(!WebPolicy.shouldBlock("about:blank","GET",script,CommunityIndex.Match.NONE),"empty frame");
  check(WebPolicy.shouldBlock("file:///data/secret","GET",script,CommunityIndex.Match.NONE),"no file");
  check(WebPolicy.shouldBlock("http://cdn.example/video.mp4","GET",video,CommunityIndex.Match.NONE),"no mixed content");
  check(StoragePolicy.LIMIT_BYTES==70L*1024*1024,"70 MiB total");
  check(StoragePolicy.shouldClean(StoragePolicy.LIMIT_BYTES,-1,0),"threshold");
  check(!StoragePolicy.shouldClean(StoragePolicy.LIMIT_BYTES-1,-1,0),"under threshold");
  check(!StoragePolicy.shouldClean(StoragePolicy.LIMIT_BYTES,100L,101L),"cooldown");
  check(StoragePolicy.cachePressure(57L*1024*1024,true),"pressure hysteresis");
  check(!StoragePolicy.cachePressure(56L*1024*1024,true),"recovery");
  System.out.println("PASS "+n+" network/storage checks");
 }
}
