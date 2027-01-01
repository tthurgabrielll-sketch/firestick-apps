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
        System.out.println("PASS: "+checks+" testes de política");
    }
}
