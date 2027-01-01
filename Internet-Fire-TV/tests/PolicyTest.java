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
        ok(f.blocksDomain("a.ads.example.com"));ok(!f.blocksDomain("allow.ads.example.com"));ok(!f.blocksDomain("youtube.com"));ok(!f.blocksDomain("tracker.example.net"));
        byte[] dns=new byte[]{0x12,0x34,1,0,0,1,0,0,0,0,0,0,3,'a','d','s',7,'e','x','a','m','p','l','e',3,'c','o','m',0,0,1,0,1};
        byte[] ip=new byte[28+dns.length];ip[0]=0x45;DnsPacket.put(ip,2,ip.length);ip[9]=17;ip[12]=10;ip[13]=111;ip[15]=2;ip[16]=10;ip[17]=111;ip[19]=1;DnsPacket.put(ip,20,32100);DnsPacket.put(ip,22,53);DnsPacket.put(ip,24,8+dns.length);System.arraycopy(dns,0,ip,28,dns.length);
        DnsPacket p=DnsPacket.parse(ip,ip.length);ok(p!=null&&p.name.equals("ads.example.com"));ok(p.port==32100);
        byte[] nx=p.error(3);ok((nx[3]&15)==3&&p.validResponse(nx));byte[] reply=p.reply(nx);ok(DnsPacket.checksum(reply,0,20)==0&&DnsPacket.u16(reply,22)==32100);ok(reply[15]==1&&reply[19]==2);
        ok(DnsPacket.parse(ip,ip.length-1)==null);ip[40]=(byte)0xc0;ok(DnsPacket.parse(ip,ip.length)==null);
        ok(Urls.navigationAllowed("https://www.youtube.com","https://m.youtube.com/",false,false,false));
        ok(Urls.navigationAllowed("https://site.com","https://m.site.com/",false,false,false));
        ok(Urls.navigationAllowed("https://www.youtube.com","https://consent.google.com/",false,false,false));
        ok(Urls.navigationAllowed("https://consent.google.com","https://www.youtube.com/",false,false,false));
        ok(!Urls.navigationAllowed("https://youtube.com","https://youtube.com.evil.test/",false,false,false));
        ok(!Urls.navigationAllowed("https://youtube.com","https://ads.example.com/",false,false,false));
        f.add("||googlevideo.com^");f.add("||youtubei.googleapis.com^");f.add("||youtube.com/youtubei/v1/player");
        ok(!f.blocks("https://r1.googlevideo.com/videoplayback","https://m.youtube.com/watch?v=x"));
        ok(!f.blocks("https://www.youtube.com/youtubei/v1/player","https://m.youtube.com"));
        ok(!f.blocks("https://youtubei.googleapis.com/youtubei/v1/player","https://www.youtube.com"));
        ok(f.blocks("https://youtube.com/api/stats/ads","https://youtube.com"));
        ok(f.blocks("https://r1.googlevideo.com/videoplayback","https://ordinary.test"));
        ok(!f.blocksDomain("r1.googlevideo.com"));
        java.util.List<String> order=new java.util.ArrayList<>(java.util.Arrays.asList("Outro A","Multicanais • 2","YouTube","FuteMAX • 1","Google","Pobreflix • 2","Multicanais • 1","Outro B"));
        BookmarkOrder.prioritize(order,x->x);
        ok(order.equals(java.util.Arrays.asList("Google","YouTube","Pobreflix • 2","Multicanais • 1","FuteMAX • 1","Multicanais • 2","Outro A","Outro B")));
        ok(BookmarkOrder.addIndex(order.size())==6);ok(BookmarkOrder.sourceIndex(6,6)==-1);ok(BookmarkOrder.sourceIndex(7,6)==6);ok(BookmarkOrder.sourceIndex(5,6)==5);ok(BookmarkOrder.addIndex(2)==2);
        byte[] bad=nx.clone();bad[13]='z';ok(!p.validResponse(bad));bad=nx.clone();bad[bad.length-1]=2;ok(!p.validResponse(bad));ok(!p.validResponse(java.util.Arrays.copyOf(nx,12)));
        byte[] tcp=new byte[40];tcp[0]=0x45;tcp[9]=6;tcp[16]=10;tcp[17]=111;tcp[19]=1;DnsPacket.put(tcp,22,53);ok(DnsPacket.tcpDns(tcp,tcp.length));ok(!DnsPacket.tcpDns(tcp,3));
        byte[] probe=DnsPacket.probe();ok(!DnsPacket.validProbe(probe));probe=java.util.Arrays.copyOf(probe,probe.length+16);probe[2]=(byte)0x81;probe[3]=(byte)0x80;DnsPacket.put(probe,6,1);ok(DnsPacket.validProbe(probe));
        ok(Urls.requiresExternalConfirmation("https://example.org/player","https://random.net/landing"));
        ok(!Urls.requiresExternalConfirmation("https://example.org/player","https://www.example.org/watch"));
        ok(!Urls.requiresExternalConfirmation("https://www.google.com/search","https://example.org/page"));
        ok(!Urls.requiresExternalConfirmation("https://youtube.com/watch","https://accounts.google.com/"));
        ok(Urls.requiresExternalConfirmation("https://youtube.com/watch","https://fake-login.example/"));
        ok(Urls.allowsSiteAds("site.test","https://SITE.test/movie"));
        ok(!Urls.allowsSiteAds("site.test","https://site.test.evil.com/movie"));
        ok(!Urls.allowsSiteAds("site.test","https://sub.site.test/"));
        ok(!Urls.allowsSiteAds("",""));
        ok(Urls.host("https://WWW.SITE.TEST./v").equals("www.site.test"));
        FilterEngine seed=new FilterEngine();
        try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.FileReader("app/src/main/assets/seed_filters.txt"))){seed.read(in);}
        catch(java.io.IOException e){throw new AssertionError(e);}
        for(String h:new String[]{"www.youtube.com","m.youtube.com","www.youtube-nocookie.com","youtubei.googleapis.com"}){
            String u="https://"+h+"/youtubei/v1/";
            ok(seed.blocks(u+"ad_break?x=1","https://www.youtube.com"));
            ok(seed.blocks(u+"get_midroll_info","https://www.youtube.com"));
            ok(!seed.blocks(u+"player?x=1","https://www.youtube.com"));
            ok(!seed.blocks(u+"next","https://www.youtube.com"));
            ok(!seed.blocks(u+"ad_breakfast","https://www.youtube.com"));
        }
        ok(!seed.blocks("https://r1.googlevideo.com/videoplayback?range=0-20","https://www.youtube.com"));
        ok(!seed.blocks("https://youtube.com/api/timedtext?lang=pt","https://www.youtube.com"));
        ok(!seed.blocks("https://movie.test/youtubei/v1/ad_break","https://www.youtube.com"));
        System.out.println("PASS: "+checks+" testes de política");
    }
}
