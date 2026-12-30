package br.com.internet.novo;
public final class ProtectionTest {
    private static int n;
    static void check(boolean result,String label){if(!result)throw new AssertionError(label);n++;}
    public static void main(String[] args) {
        check(Protection.blockResource("https://googleads.g.doubleclick.net/pagead/id"),"ad host");
        check(Protection.blockResource("https://www.youtube.com/api/stats/ads?x=1"),"YouTube ad telemetry");
        check(Protection.blockResource("https://www.youtube.com/get_midroll?x=1"),"YouTube midroll");
        check(Protection.blockResource("https://www.youtube.com/pagead/id"),"YouTube pagead");
        check(Protection.blockResource("https://r12.googlevideo.com/videoplayback?foo=bar&is_ad=1&x=2"),"explicit ad media");
        check(Protection.blockResource("https://r12.googlevideo.com/videoplayback?adformat=banner"),"explicit adformat");
        check(Protection.blockResource("https://popads.net/popup.js"),"popunder host");
        check(Protection.blockResource("https://abc.criteo.com/script"),"host suffix");
        check(!Protection.blockResource("https://evilcriteo.com/article"),"domain boundary");
        check(!Protection.blockResource("https://www.youtube.com/watch?v=abc"),"watch content allowed");
        check(!Protection.blockResource("https://r12.googlevideo.com/videoplayback?mime=video%2Fmp4&v=xyz"),"ordinary video allowed");
        check(!Protection.blockResource("https://i.ytimg.com/vi/abc/hqdefault.jpg"),"thumb allowed");
        check(!Protection.blockResource("https://www.youtube.com/youtubei/v1/player"),"player request preserved");
        check(Protection.navigate("https://example.com","https://example.com/video",false,false)==Protection.Navigation.ALLOW,"same site");
        check(Protection.navigate("https://example.com","https://ads.example.com/x",true,false)==Protection.Navigation.BLOCK,"ad subdomain");
        check(Protection.navigate("https://example.com","https://other.example.org/x",false,false)==Protection.Navigation.BLOCK,"automatic cross-site");
        check(Protection.navigate("https://example.com","https://other.example.org/x",true,false)==Protection.Navigation.CONFIRM,"gesture cross-site requires confirmation");
        check(Protection.navigate("https://example.com","https://other.example.org/x",false,true)==Protection.Navigation.ALLOW,"explicit address");
        check(Protection.navigate("https://example.com","intent://bad",true,true)==Protection.Navigation.BLOCK,"external app");
        check(Protection.navigate("https://example.com","http://other.example.org/x",true,true)==Protection.Navigation.BLOCK,"plaintext");
        check(!Protection.isHttps("https://example.com@evil.org/"),"userinfo");
        check(Protection.sameSite("https://www.youtube.com","https://accounts.google.com"),"Google auth redirect");
        check(!Protection.sameSite("https://google.com.evil.org","https://google.com"),"lookalike not same site");
        check(!Protection.sameSite("https://example.com","https://example.com.evil.org"),"domain confusion");
        check(Protection.blockResource("https://cdn77.srv224.com/ee314b03.js"),"observed third-party script");
        check(Protection.blockResource("https://tagivi.com/20"),"observed script");
        check(Protection.blockResource("https://d2klx87bgzngce.cloudfront.net/SH/bTreant.min.js"),"specific observed CDN distribution");
        check(!Protection.blockResource("https://other-distribution.cloudfront.net/movie.mp4"),"other CDN not blanket blocked");
        check(Protection.blockResource("https://t.dtscout.com/i/"),"tracking script");
        check(Protection.navigate("https://multicanais.im/","https://multicanaishd.ad/",false,false)==Protection.Navigation.ALLOW,"observed canonical transition");
        check(Protection.navigate("https://multicanais.im/","https://multicanaishd.ad.evil.test/",false,false)==Protection.Navigation.BLOCK,"canonical redirect must match exact host");
        System.out.println(n+" checks passed");
    }
}
