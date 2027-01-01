package com.firetv.internet;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Locale;

final class Urls {
    static String host(String url) {
        try { return normalizedHost(new URI(url)); }catch(Exception e){return "";}
    }
    static String normalizedHost(URI uri){
        String h=uri.getHost();if(h==null)return "";
        h=h.toLowerCase(Locale.ROOT);
        return h.endsWith(".")?h.substring(0,h.length()-1):h;
    }
    static boolean allowsSiteAds(String exception,String page){
        return !exception.isEmpty()&&exception.equals(host(page));
    }
    static boolean web(String raw) {
        try { URI u=new URI(raw); return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme())) && u.getHost()!=null && u.getUserInfo()==null; }
        catch(Exception e){return false;}
    }
    static boolean suffix(String host,String domain){return host.equals(domain)||host.endsWith("."+domain);}
    static String site(String host){
        if(host.matches("[0-9.]+")||host.contains(":"))return host;
        String[] p=host.split("\\.");int n=p.length;
        if(n<3)return host;
        boolean compound=p[n-1].length()==2 && p[n-2].matches("co|com|net|org|gov|ac|edu");
        return compound?p[n-3]+"."+p[n-2]+"."+p[n-1]:p[n-2]+"."+p[n-1];
    }
    static boolean sameSite(String a,String b){String h=host(a),i=host(b);return !h.isEmpty()&&!i.isEmpty()&&site(h).equals(site(i));}
    static String address(String input){
        String s=input.trim(); if(web(s))return s;
        if(s.matches("(?i)[a-z0-9.-]+\\.[a-z]{2,}(:[0-9]+)?(?:/[^\\s]*)?")&&web("https://"+s))return "https://"+s;
        try{return "https://www.google.com/search?q="+URLEncoder.encode(s,"UTF-8");}catch(Exception e){return "https://www.google.com";}
    }
    static boolean youtubeHost(String h){return suffix(h,"youtube.com")||suffix(h,"youtu.be")||suffix(h,"youtube-nocookie.com");}
    static boolean googleNavigationHost(String h){return h.equals("google.com")||h.equals("www.google.com")||h.equals("google.com.br")||h.equals("www.google.com.br")||h.equals("consent.google.com")||h.equals("accounts.google.com");}
    private static String alias(String h){return h.replaceFirst("^(www|m|mobile)\\.","");}
    static boolean mediaHostCritical(String h){return youtubeHost(h)||suffix(h,"googlevideo.com")||suffix(h,"ytimg.com")||h.equals("youtubei.googleapis.com");}
    // Só protege recursos essenciais ao player quando a página já é YouTube; endpoints de publicidade continuam filtrados.
    static boolean mediaCritical(URI uri,String h,String top){
        if(!youtubeHost(top))return false;
        if(suffix(h,"googlevideo.com")||suffix(h,"ytimg.com"))return true;
        try{
            String p=uri.getPath();if(p==null)return false;
            if(h.equals("youtubei.googleapis.com")||youtubeHost(h)){
                return p.equals("/")||p.equals("/watch")||p.startsWith("/embed/")||p.startsWith("/s/player/")||
                    p.startsWith("/youtubei/v1/player")||p.startsWith("/youtubei/v1/browse")||p.startsWith("/youtubei/v1/next")||
                    p.startsWith("/api/timedtext")||p.startsWith("/shorts/")||p.equals("/results");
            }
        }catch(Exception ignored){}
        return false;
    }
    static boolean requiresExternalConfirmation(String from,String to){
        String a=host(from),b=host(to);
        if(a.isEmpty()||b.isEmpty()||sameSite(from,to))return false;
        if(youtubeHost(a)&&(youtubeHost(b)||b.equals("consent.google.com")||b.equals("accounts.google.com")))return false;
        // User-clicked search results and Google's own authentication links stay usable.
        if(googleNavigationHost(a))return false;
        return true;
    }
    static boolean navigationAllowed(String from,String to,boolean gesture,boolean trusted,boolean blocked){
        if(!web(to)||blocked)return false;
        if(trusted||gesture)return true;
        String a=host(from),b=host(to);
        if(a.isEmpty()||b.isEmpty())return false;
        // Permite canonicalização www no mesmo host; outros subdomínios exigem ação real.
        if(alias(a).equals(alias(b)))return true;
        if(youtubeHost(a)&&(youtubeHost(b)||b.equals("consent.google.com")||b.equals("accounts.google.com")))return true;
        if(googleNavigationHost(a)&&(googleNavigationHost(b)||youtubeHost(b)))return true;
        return false;

    }
}
