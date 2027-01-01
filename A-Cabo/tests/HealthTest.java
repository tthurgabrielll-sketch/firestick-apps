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
  System.out.println("PASS: source health, proof levels and backoff");
 }
}
