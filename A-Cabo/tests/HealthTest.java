package com.acabo.tv;
public final class HealthTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  long now=1000000000L;
  check(HealthPolicy.classifyHead(200)==HealthPolicy.REACHABLE,"HEAD only responds");
  check(HealthPolicy.classifyHead(405)==HealthPolicy.UNKNOWN,"HEAD unsupported");
  check(HealthPolicy.classifyHead(403)==HealthPolicy.UNKNOWN,"HEAD not authorized is not proof of playback failure");
  check(HealthPolicy.classifyHead(404)==HealthPolicy.ABSENT,"dead 404");
  check(HealthPolicy.classifyHead(410)==HealthPolicy.ABSENT,"dead 410");
  check(HealthPolicy.classifyHead(302)==HealthPolicy.UNKNOWN,"don't infer result from redirect");
  check(HealthPolicy.definitivePlayback(403)&&!HealthPolicy.definitivePlayback(503),"actual auth failure vs temporary");
  check(HealthPolicy.quarantine(1,false)<HealthPolicy.quarantine(3,false),"progressive backoff");
  check(HealthPolicy.quarantine(50,false)<=2*HealthPolicy.HOUR,"bounded backoff");
  check(HealthPolicy.rank(now,now-1000,0,"x")<HealthPolicy.rank(now,0,now-1000,"x"),"video outranks header");
  check(HealthPolicy.rank(now,0,now-1000,"x")<HealthPolicy.rank(now,0,0,"x"),"responding source outranks untested");
  check(HealthPolicy.prefix(200,"\uFEFF#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=50\nlow.m3u8")==HealthPolicy.HLS,"master");
  check(HealthPolicy.prefix(206,"#EXTM3U\n#EXTINF:4,\ns.ts")==HealthPolicy.HLS,"media");
  check(HealthPolicy.prefix(200,"  <!DOCTYPE HTML>")==HealthPolicy.PAGE,"web page disguised as TV");
  check(HealthPolicy.prefix(200,"")==HealthPolicy.UNKNOWN,"empty transient");
  check(HealthPolicy.prefix(403,"<html>")==HealthPolicy.UNKNOWN,"authorization needs playback test");
  check(HealthPolicy.prefix(404,"")==HealthPolicy.ABSENT,"confirmed missing on GET");
  check(HealthPolicy.afterFailure(now,now-35000,true)>now,"recover even after a long viewing session");
  check(HealthPolicy.afterFailure(now,now-35000,false)==now-35000,"avoid unbounded startup");
  check(HealthPolicy.waitMs(false,true,true,99999)<HealthPolicy.waitMs(false,true,false,99999),"faster fallback");
  check(HealthPolicy.waitMs(false,false,true,2000)==2000,"respect remaining budget");
  check(!HealthPolicy.missingManifest(404,true)&&HealthPolicy.missingManifest(404,false),"segment vs channel failure");
  System.out.println("PASS: source health, proof levels and backoff");
 }
}
