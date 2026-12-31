package br.com.internet.novo;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Distinguishes narrowly identified GET media from scripts, frames or ad-marked content. */
final class MediaRequestPolicy {
    private static final Pattern MEDIA=Pattern.compile(".*\\.(?:m3u8|mpd|m4s|ts|mp4|m4v|webm|aac|m4a|mp3|ogg|ogv|opus|wav)$");
    private static final Pattern AD_PATH=Pattern.compile("(?:^|[/_.-])(?:ad|ads|advert|advertising|advertisement|adserver|adtag|preroll|midroll|postroll|pre-roll|mid-roll|post-roll|vast|vpaid|sponsored|promo|affiliate|commercial|chillbet|betting)(?:$|[/_.-])");
    private static final Pattern AD_QUERY=Pattern.compile("(?:^|&)(?:ad|ads|is_ad|adformat|adtag|ad_tag|adunit|ad_unit|vast|vpaid|preroll|midroll|postroll|sponsored|affiliate)(?:=|&|$)");
    private MediaRequestPolicy(){}
    static String header(Map<String,String> headers,String wanted){
        if(headers!=null)for(Map.Entry<String,String> e:headers.entrySet())
            if(e.getKey()!=null&&e.getKey().equalsIgnoreCase(wanted))return e.getValue()==null?"":e.getValue().toLowerCase(Locale.ROOT);
        return "";
    }
    static boolean identifiedMedia(String url,String method,Map<String,String> headers){
        if(!"GET".equalsIgnoreCase(method)||!Protection.isHttps(url))return false;
        try{
            URI u=URI.create(url);
            String path=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);
            String query=u.getQuery()==null?"":u.getQuery().toLowerCase(Locale.ROOT);
            if(AD_PATH.matcher(path).find()||AD_QUERY.matcher(query).find()||Protection.blockResource(url))return false;
            String dest=header(headers,"Sec-Fetch-Dest"),accept=header(headers,"Accept"),range=header(headers,"Range");
            if(!dest.isEmpty()&&!dest.equals("empty")&&!dest.equals("audio")&&!dest.equals("video"))return false;
            if(accept.contains("text/html")||accept.contains("javascript")||accept.contains("text/css")||accept.contains("image/"))return false;
            // A file suffix alone is insufficient for unknown legacy callbacks (no request metadata).
            if(dest.equals("video")||dest.equals("audio")||accept.contains("video/")||accept.contains("audio/")||
               accept.contains("application/vnd.apple.mpegurl")||accept.contains("application/x-mpegurl")||accept.contains("application/mpegurl")||accept.contains("application/dash+xml"))return true;
            if(!MEDIA.matcher(path).matches())return false;
            return !dest.isEmpty()||!accept.isEmpty()||range.startsWith("bytes=");
        }catch(Exception e){return false;}
    }
    static boolean safeEmbeddedInternal(String url){
        if("about:blank".equals(url)||"about:srcdoc".equals(url))return true;
        if(url!=null&&url.startsWith("blob:https://")){
            String inner=url.substring(5);
            return Protection.isHttps(inner)&&!Protection.blockResource(inner);
        }
        return false;
    }
}
