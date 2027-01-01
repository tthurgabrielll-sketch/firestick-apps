package com.firetv.internet;
public class PolicyTest {
    static int checks;
    static void ok(boolean x){checks++;if(!x)throw new AssertionError("teste "+checks);}
    public static void main(String[] a){
        FilterEngine f=new FilterEngine();
        f.add("||ads.example.com^");f.add("@@||allow.ads.example.com^");f.add("||tracker.example.net^$third-party");f.add("||youtube.com/api/stats/ads");f.add("||youtube.com/unsupported$script");f.add("||safe.test^$document");f.add("0.0.0.0 marketing.example.org");
        ok(f.blocks("https://a.ads.example.com/x","https://www.site.com"));
        ok(!f.blocks("https://ads.example.com.evil.test/x",""));
        ok(!f.blocks("https://allow.ads.example.com/x",""));
        ok(f.blocks("https://tracker.example.net/a","https://site.com"));
        ok(!f.blocks("https://tracker.example.net/a","https://www.example.net"));
        ok(f.blocks("https://youtube.com/api/stats/ads?x=1","https://youtube.com"));
        ok(!f.blocks("https://youtube.com/watch?v=1","https://youtube.com"));
        ok(!f.blocks("https://r1.googlevideo.com/videoplayback","https://youtube.com"));
        ok(!f.blocks("https://youtube.com/unsupported",""));
        ok(!f.blocks("https://safe.test/",""));
        ok(f.blocks("http://marketing.example.org/",""));
        ok(Urls.navigationAllowed("https://site.com","https://www.site.com/a",false,false,false));
        ok(!Urls.navigationAllowed("https://site.com","https://other.net",false,false,false));
        ok(Urls.navigationAllowed("https://site.com","https://other.net",true,false,false));
        ok(!Urls.navigationAllowed("https://site.com","intent://app",true,true,false));
        ok(!Urls.navigationAllowed("https://site.com","https://ads.example.com",true,true,true));
        ok(!Urls.web("https://user@evil.com"));
        ok(!Urls.web("javascript:alert(1)"));
        ok(Urls.address("google.com").equals("https://google.com"));
        ok(Urls.address("notícias").startsWith("https://www.google.com/search?q="));
        ok(!Urls.sameSite("https://one.com.br","https://two.com.br"));
        f.add("||tracker.example.net/pixel/*/collect$third-party");
        f.add("||ad.example.com/banner^");f.add("||cdn.example.com/ads/*/video");
        ok(f.blocks("https://tracker.example.net/pixel/a/collect","https://site.com"));
        ok(!f.blocks("https://tracker.example.net/pixel/a/collect","https://example.net"));
        ok(f.blocks("https://ad.example.com/banner?x=1","https://site.com"));
        ok(!f.blocks("https://ad.example.com/bannered","https://site.com"));
        ok(f.blocks("https://cdn.example.com/ads/preroll/video","https://site.com"));
        ok(!f.blocks("https://cdn.example.com/movie/video","https://site.com"));
        ok(!Urls.navigationAllowed("https://site.com","https://random.site.com/a",false,false,false));
        ok(!Urls.navigationAllowed("","https://site.com/a",false,false,false));
        ok(Urls.navigationAllowed("","https://site.com/a",false,true,false));
        System.out.println("PASS: "+checks+" testes de política");
    }
}
