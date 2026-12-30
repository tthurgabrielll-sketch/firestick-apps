package br.com.internet.novo;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Stateless network and top-level navigation rules. No playback speed or skipping. */
public final class Protection {
    private Protection() {}
    private static final Set<String> AD_HOSTS = new HashSet<>(Arrays.asList(
        "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com",
        "adservice.google.com.br","googleads.g.doubleclick.net","adnxs.com","adsrvr.org",
        "rubiconproject.com","pubmatic.com","openx.net","criteo.com","criteo.net",
        "taboola.com","outbrain.com","smartadserver.com","adsafeprotected.com",
        "advertising.com","amazon-adsystem.com","adform.net","bidswitch.net",
        "yieldmo.com","contextweb.com","casalemedia.com","moatads.com","scorecardresearch.com",
        "zedo.com","adroll.com","adcolony.com","unityads.unity3d.com","inmobi.com",
        "popads.net","popcash.net","propellerads.com","onclickads.net","onclicka.com",
        "adsterra.com","exoclick.com","trafficjunky.net","trafficstars.com","clickadu.com",
        "ad-maven.com","admaven.com","hilltopads.com","bidvertiser.com","juicyads.com",
        "mgid.com","revcontent.com","monetag.com","pushground.com","richads.com",
        "pushub.net","pushwoosh.com","adnium.com","adblade.com","adkernel.com",
        "adskeeper.com","yllix.com","adpushup.com","serving-sys.com","demdex.net",
        "quantserve.com","mathtag.com","branch.io","adjust.com","appsflyer.com",
        "hotjar.com","mouseflow.com","clarity.ms","google-analytics.com","googletagmanager.com",
        "googletagservices.com","connect.facebook.net","bat.bing.com","analytics.tiktok.com",
        // External scripts observed on the supplied home pages; do not block shared CDNs wholesale.
        "static.cloudflareinsights.com","t.dtscout.com","t.dtscdn.com","whos.amung.us","waust.at",
        "cdn77.srv224.com","cdn.tynt.com","tags.crwdcntrl.net","p.mrktmtrcs.net","histats.com",
        "cobjgfhzex.com","rrjriecnmtsf.com","d2klx87bgzngce.cloudfront.net","intelligenceadx.com",
        "tagivi.com","mamshirt.com","createlouisville.org",
        "adforgames.com","adtrue.com","adxpansion.com","adtelligent.com","adplugg.com","adnami.io",
        "adf.ly","shorte.st","linkbucks.com","popmyads.com","popunder.net","push.house"
    ));
    public static String host(String url) {
        try { String h = URI.create(url).getHost(); return h == null ? "" : h.toLowerCase(Locale.ROOT).replaceFirst("\\.$",""); }
        catch (Exception e) { return ""; }
    }
    static boolean domain(String host, String base) { return host.equals(base) || host.endsWith("." + base); }
    public static boolean isHttps(String url) {
        try { URI u=URI.create(url); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null && u.getRawUserInfo()==null; }
        catch (Exception e) { return false; }
    }
    public static boolean isYoutube(String h) { return domain(h,"youtube.com") || domain(h,"youtube-nocookie.com"); }
    /** Brand-label match, not a substring match in arbitrary editorial URLs. */
    static boolean isChillbetHost(String host) {
        if(host==null)return false;
        for(String label:host.toLowerCase(Locale.ROOT).replaceFirst("\\.$","").split("\\."))
            if(label.matches("(?:chill-?bet(?:[0-9]+|-(?:br|promo|ads|affiliate|affiliates|bonus|casino|oficial)|affiliates|partners)?|(?:ads|promo|affiliate|afiliados)-chill-?bet)"))return true;
        return false;
    }
    /** Explicitly branded advertising assets, not news articles or ordinary video URLs. */
    static boolean isChillbetCreative(String path) {
        return path.matches(".*(?:/|^)(?:[^/]*[-_])?chill[-_]?bet(?:[-_](?:ad|ads|banner|bonus|promo|popup|qr|qrcode|affiliate|creative)(?:[-_][a-z0-9]+)*)?\\.(?:js|png|jpe?g|webp|gif|svg|html|mp4)$")
            || path.matches(".*(?:/|^)(?:ads|advertising|creatives|banners|popups|affiliates)/chill[-_]?bet(?:/.*|$)");
    }
    /** Explicit gambling destinations: domain labels and gaming-specific TLDs, never arbitrary "bet" substrings. */
    public static boolean isGamblingHost(String host) {
        if(host==null)return false;
        String h=host.toLowerCase(Locale.ROOT).replaceFirst("\\.$","");
        if(isChillbetHost(h))return true;
        if(h.matches(".*(?:^|\\.)(?:bet|casino)(?:\\.br)?$"))return true;
        for(String label:h.split("\\.")){
            if(label.matches("(?:bet|bets|betting|sportsbet|sportsbook|casino|casinos|cassino|cassinos|aposta|apostas|igaming|bet[0-9]+|[0-9]+x?bet|betano|betnacional|sportingbet|superbet|pixbet|betfair|betsson|betway|kto|esportivabet|novibet|brabet|betfast|betesporte)"))return true;
        }
        return false;
    }
    public static boolean blockResource(String url) {
        if (url == null) return false;
        String h=host(url);
        if (h.isEmpty()) return false;
        if (isGamblingHost(h)) return true;
        for (String rule : AD_HOSTS) if (domain(h,rule)) return true;
        if (h.startsWith("ads.") || h.startsWith("adserver.") || h.startsWith("popunder.") || h.startsWith("adclick.") || h.startsWith("adtrack.")) return true;
        try {
            URI u=URI.create(url);
            String p=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);
            if(isChillbetCreative(p))return true;
            String q=u.getRawQuery()==null?"":u.getRawQuery().toLowerCase(Locale.ROOT);
            if (isYoutube(h) || domain(h,"google.com") || domain(h,"google.com.br")) {
                if (p.startsWith("/pagead/") || p.startsWith("/api/stats/ads") ||
                    p.startsWith("/api/stats/atr") || p.startsWith("/get_midroll") ||
                    p.startsWith("/youtubei/v1/advertising") || p.startsWith("/ptracking") ||
                    p.startsWith("/pcs/click") || p.startsWith("/ads/")) return true;
            }
            // Keep ordinary shared CDN video streams intact. Block only explicit ad-marked media.
            if (domain(h,"googlevideo.com") && (q.matches("(^|.*&)adformat=[^&]+(&.*|$)") ||
                q.matches("(^|.*&)is_ad=1(&.*|$)"))) return true;
            return p.matches(".*(?:/|^)(?:popunder|popunders|pop-under|adserver|adscript|adservice|advertisement|adclick|adredirect|ad-redirect)(?:[./_-].*|$)")
                || p.matches(".*(?:/|^)(?:advertising|ads|adverts|bannerads)/(?:.*\\.(?:js|gif|png|html|php))(?:$)");
        } catch (Exception e) { return false; }
    }
    public static boolean sameSite(String current, String dest) {
        String a=host(current), b=host(dest);
        if(a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b) || domain(a,b) || domain(b,a)) return true;
        // Sibling www/m hosts, not arbitrary public-suffix siblings.
        for (String prefix : new String[]{"www.","m.","mobile."}) {
            if (a.startsWith(prefix)) a=a.substring(prefix.length());
            if (b.startsWith(prefix)) b=b.substring(prefix.length());
        }
        if (a.equals(b)) return true;
        // Only the exact canonical transition observed from the supplied shortcut.
        if (a.equals("multicanais.im") && b.equals("multicanaishd.ad")) return true;
        if ((isYoutube(a) || domain(a,"google.com") || domain(a,"google.com.br")) &&
            (isYoutube(b) || domain(b,"google.com") || domain(b,"google.com.br"))) return true;
        return false;
    }
    /** The supplied portal pages exposed Telegram/short-link promotions. Do not block unrelated Telegram use. */
    public static boolean blockPortalPromoNavigation(String current,String dest){
        String a=host(current),b=host(dest);
        boolean portal=domain(a,"multicanais.im")||domain(a,"multicanaishd.ad")||domain(a,"multicanaishd.download")
            ||domain(a,"futemax.healthcare")||domain(a,"pobreflixtv.services")||domain(a,"filmefavoritos.com")||domain(a,"pobreflix.mba");
        return portal&&(domain(b,"t.me")||domain(b,"telegram.me")||domain(b,"bit.ly")||domain(b,"tinyurl.com"));
    }
    public enum Navigation { ALLOW, BLOCK, CONFIRM }
    public static Navigation navigate(String current,String dest,boolean gesture,boolean direct) {
        if (!isHttps(dest) || blockResource(dest) || blockPortalPromoNavigation(current,dest)) return Navigation.BLOCK;
        if (direct || sameSite(current,dest)) return Navigation.ALLOW;
        return gesture ? Navigation.CONFIRM : Navigation.BLOCK;
    }
}
