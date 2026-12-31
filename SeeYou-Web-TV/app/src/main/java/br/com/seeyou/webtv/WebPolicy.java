package br.com.seeyou.webtv;

import java.util.Map;

/** Strict top-level app containment; media subresources are not fetched or rewritten by this app. */
final class WebPolicy {
    static final String HOME="https://seeyou.tube/";
    static boolean livePage(String url){
        if(!firstParty(url))return false;
        try{java.net.URI u=new java.net.URI(url);String path=u.getPath()==null?"":u.getPath();String hash=u.getFragment()==null?"":u.getFragment();return (path+"/"+hash).toLowerCase(java.util.Locale.ROOT).matches(".*(?:^|/)(?:live(?:-tv)?|ao-vivo|canais)(?:[/#?].*|$)");}catch(Exception bad){return false;}
    }
    static boolean firstParty(String url){ return Protection.isHttps(url)&&Protection.domain(Protection.host(url),"seeyou.tube"); }
    static boolean googleLogin(String url){ return Protection.isHttps(url)&&"accounts.google.com".equals(Protection.host(url)); }
    static boolean topAllowed(String current,String dest,boolean userGesture){
        if(firstParty(dest))return true;
        return googleLogin(dest)&&(userGesture||googleLogin(current));
    }
    static boolean shouldBlock(String url,String method,Map<String,String> headers,CommunityIndex.Match match){
        if(MediaRequestPolicy.safeEmbeddedInternal(url))return false;
        if(url==null||!Protection.isHttps(url))return true;
        if(Protection.blockResource(url))return true;
        // Do not let a broad community domain match stop the site's own catalog or auth.
        if(firstParty(url)||googleLogin(url))return false;
        return match==CommunityIndex.Match.STRICT ||
               match==CommunityIndex.Match.GENERAL&&!MediaRequestPolicy.identifiedMedia(url,method,headers);
    }
}
