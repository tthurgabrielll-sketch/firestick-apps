package br.navegador;
import java.io.*;
import java.util.*;
import java.nio.file.*;
public final class RulesTest {
    static int checks;
    static void ok(boolean yes){checks++;if(!yes)throw new AssertionError("Caso "+checks);}
    public static void main(String[] args)throws Exception{
        Path p=Paths.get("app/src/main/assets/lista.txt");
        Rules.Index idx;
        try(InputStream in=Files.newInputStream(p)){idx=new Rules.Index(in);}
        ok(idx.count==154233);
        Set<String> core=new HashSet<>(Files.readAllLines(p.resolveSibling("bloqueados.txt")));
        Rules.Additions add=new Rules.Additions();
        add.parse(new BufferedReader(new StringReader("||cdn.example.org^\n||cdn.example.org^\n@@||ok.cdn.example.org^\n||foo.test^$third-party\n127.0.0.1 marketing.invalid\nads.test##.x\n@@||doubleclick.net^\n!#if env_mobile\n||mobile.test^\n!#endif\n")),idx);
        ok(add.block.size()==2&&add.allow.size()==2);
        Rules rules=new Rules(idx,core,add);
        String last="";
        for(String h:Files.readAllLines(p)){
            ok(h.compareTo(last)>0&&idx.contains(h)&&!rules.domain(h).isEmpty());last=h;
        }
        for(String h:core)ok(!rules.domain(h).isEmpty());
        ok(!rules.decide("X.DoubleClick.NET.","/chunk.ts",false).isEmpty());
        ok(rules.domain("ok.cdn.example.org").isEmpty());
        ok(!rules.domain("cdn.example.org").isEmpty());
        ok(rules.domain("mobile.test").isEmpty());
        ok(rules.domain("foo.test").isEmpty());
        ok(rules.domain("notdoubleclick.net").isEmpty());
        ok(rules.cache.size()<=768);
        for(String f:new String[]{"/file.m3u8","/file.mpd","/file.webm","/video.mp4","/seg.ts","/hls/f","/pagead/legit.m4s","/videoplayback"})
            ok(rules.decide("cdn.example.org",f,false).isEmpty());
        for(String h:new String[]{"accounts.google.com","www.youtube.com","i.ytimg.com","www.twitch.tv","github.com","challenges.cloudflare.com","checkout.stripe.com"})
            ok(rules.decide(h,"/watch",true).isEmpty());
        ok(!rules.decide("betano.com","/",true).isEmpty());
        ok(Rules.unwanted("www.tiktok.com","/shop/v"));
        ok(!Rules.unwanted("www.tiktok.com","/watch"));
        ok(!Rules.unwanted("cassinohistorico.org","/"));
        ok(Rules.adPath("/pagead/p.js")&&Rules.adPath("/popunder.js"));
        ok(!Rules.adPath("/video/a.mp4")&&!Rules.adPath("/watch"));
        ok(Rules.suspiciousFile("/foto.jpg.apk")&&!Rules.suspiciousFile("/update.apk"));
        ok(Rules.sensitive("https://e.com/?access_token=1"));
        ok(!Rules.sensitive("https://e.com/watch?v=1"));
        String sha="8f173372af6bc7853850f0c7238cc2d74b07218e12a2fb22477fbc9c4c4d14d8";
        String tag="central-ao-vivo-240/Ao-Vivo-240.apk";
        ok(UpdatePolicy.manifest(240,sha,tag,"2.4.0",1000,UpdatePolicy.PACKAGE,UpdatePolicy.PIN));
        ok(!UpdatePolicy.manifest(240,sha,tag,"2.4.0",1000,"br.navegador.voz.beta23",UpdatePolicy.PIN));
        ok(!UpdatePolicy.manifest(240,sha,tag,"2.4.0",1000,UpdatePolicy.PACKAGE,sha));
        ok(!UpdatePolicy.manifest(240,sha,"https://outro.test/arquivo.apk","2.4.0",1000,UpdatePolicy.PACKAGE,UpdatePolicy.PIN));
        ok(!UpdatePolicy.manifest(241,sha,tag,"2.4.0",1000,UpdatePolicy.PACKAGE,UpdatePolicy.PIN));
        ok(!UpdatePolicy.manifest(240,"xx",tag,"2.4.0",1000,UpdatePolicy.PACKAGE,UpdatePolicy.PIN));
        ok(!UpdatePolicy.manifest(240,sha,tag,"2.4.0",999999999,UpdatePolicy.PACKAGE,UpdatePolicy.PIN));
        System.out.println("Verificações OK: "+checks+" • base indexada em "+(idx.data.length+idx.offsets.length*4)+" bytes de dados e offsets");
    }
}
