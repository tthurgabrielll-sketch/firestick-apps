import com.acabo.tv.M3u;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
public class M3uTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        String p="#EXTM3U\n#EXTINF:-1 tvg-id=\"test\" group-title=\"News, Local\",Canal de teste\n#EXTVLCOPT:http-user-agent=Demo\nhttps://example.org/one.m3u8\n#EXTINF:-1 tvg-id=\"test\",Canal de teste\n/two.mp4|Referer=https%3A%2F%2Fexample.org\n#EXTINF:-1,Novo\nfile:///etc/passwd\nhttps://example.org/orphan.m3u8\n";
        List<M3u.Channel> out=M3u.parse(new StringReader(p),"https://example.org/path/list.m3u");
        check(out.size()==1,"group by id and invalid protocol");check(out.get(0).streams.size()==2,"fallback");check(out.get(0).group.equals("News, Local"),"quoted group");check(out.get(0).streams.get(0).headers.get("User-Agent").equals("Demo"),"user agent");check(out.get(0).streams.get(1).url.equals("https://example.org/two.mp4"),"relative URL");check(out.get(0).streams.get(1).headers.get("Referer").equals("https://example.org"),"headers");
        if(args.length>0){int files=0,empty=0;long channels=0,streams=0;
            try(ZipFile z=new ZipFile(args[0])){Enumeration<? extends ZipEntry> e=z.entries();while(e.hasMoreElements()){ZipEntry en=e.nextElement();if(!en.getName().endsWith(".m3u"))continue;
                try(Reader r=new InputStreamReader(z.getInputStream(en),StandardCharsets.UTF_8)){
                    List<M3u.Channel> c=M3u.parse(r,"https://iptv-org.github.io/iptv/"+en.getName().substring(en.getName().indexOf('/')+1));
                    files++;if(c.isEmpty())empty++;channels+=c.size();for(M3u.Channel ch:c)streams+=ch.streams.size();
                }}}
            System.out.printf("M3U: %d arquivos; vazios: %d; entradas agrupadas: %d; fontes: %d%n",files,empty,channels,streams);check(files==5050,"snapshot list count");
        }
        System.out.println("PASS: parser");
    }
}

