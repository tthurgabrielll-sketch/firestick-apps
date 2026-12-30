package com.firetv.internet;
import java.net.URI;

/** Top-level navigation remains pinned until the user explicitly approves another host. */
final class NavigationGuard {
 private volatile String approved="";
 void approve(String url){approved=Shields.allowed(url)?url:"";}
 String approved(){return approved;}
 boolean permits(String url){
  if(!Shields.allowed(url)||approved.isEmpty())return false;
  try {
   URI from=new URI(approved),to=new URI(url);
   String a=Shields.host(approved),b=Shields.host(url);
   // Do not trust sibling hosts on shared public domains (github.io, pages.dev, etc).
   // Only allow the exact host or its ordinary www alias without asking.
   if(!withoutWww(a).equals(withoutWww(b)))return false;
   if("https".equalsIgnoreCase(from.getScheme())&&!"https".equalsIgnoreCase(to.getScheme()))return false;
   return effectivePort(from)==effectivePort(to)
       || ("http".equalsIgnoreCase(from.getScheme()) && "https".equalsIgnoreCase(to.getScheme())
         && effectivePort(from)==80 && effectivePort(to)==443);
  }catch(Exception e){return false;}
 }
 private static String withoutWww(String h){return h.startsWith("www.")?h.substring(4):h;}
 private static int effectivePort(URI u){return u.getPort()!=-1?u.getPort():("https".equalsIgnoreCase(u.getScheme())?443:80);}
}
