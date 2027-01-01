package br.navegador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** O caminho e a query nunca entram no cache. O índice original é compartilhado e imutável. */
final class Rules {
    static final Pattern DOMAIN=Pattern.compile("(?=.{3,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?");
    static final Pattern ADS=Pattern.compile("/(?:pagead/|api/stats/ads(?:/|$)|get_midroll_|pop-?under[^/]*\\.js$|ads?/banner\\.js$|adsbygoogle\\.js$)",Pattern.CASE_INSENSITIVE);
    static final Pattern MEDIA=Pattern.compile("\\.(?:m3u8?|mpd|m4[asv]|mp[34]|ts|aac|opus|webm|vtt|mkv|cmf[av]|ism|m4f)$|/(?:videoplayback|hls|dash|license)(?:/|$)",Pattern.CASE_INSENSITIVE);
    static final Pattern BET=Pattern.compile("(^|\\.)(?:bet365|betano|blaze|tigrinho|fortunetiger|cassino|casino)\\.|\\.(?:bet|casino|bet\\.br)$");
    static final Pattern SHOP=Pattern.compile("(^|\\.)(?:tiktokshop|shopee|aliexpress|temu|shein|mercadolivre|amazon|magalu|kwai)\\.");
    static final Pattern CAPTCHA=Pattern.compile("(^|\\.)(challenges\\.cloudflare\\.com|recaptcha\\.net|hcaptcha\\.com|gstatic\\.com|arkoselabs\\.com)$");
    static final Pattern SENSITIVE=Pattern.compile("(?i)(?:[?&#;]|^)(?:[^&=#]*token|code|password|passwd|senha|signature|sig|key|auth|jwt|session(?:id)?|x-amz-[^&=#]+|email|cpf|secret|state|ticket)=");
    static final Set<String> AUTH=new HashSet<>(Arrays.asList("accounts.google.com","accounts.youtube.com","login.live.com","login.microsoftonline.com","id.twitch.tv","www.paypal.com","checkout.stripe.com","auth.mercadopago.com.br","www.mercadopago.com.br","appleid.apple.com","accounts.spotify.com"));
    static String host(String name) {
        if(name==null)return "";
        String h=name.toLowerCase(Locale.ROOT);
        return h.endsWith(".")?h.substring(0,h.length()-1):h;
    }
    static boolean sensitive(String url){
        return SENSITIVE.matcher(url).find() || url.matches("(?i).*/(?:oauth2?|login|signin|reset-password|callback|authorize)(?:[/?#].*)?");
    }
    static boolean media(String path){return path!=null && MEDIA.matcher(path).find();}
    static boolean unwanted(String h,String p) {
        return BET.matcher(h).find() || SHOP.matcher(h).find() ||
               ((h.equals("tiktok.com")||h.endsWith(".tiktok.com")) && p!=null && p.startsWith("/shop"));
    }
    static boolean adPath(String path){return path!=null && !media(path) && ADS.matcher(path).find();}
    static boolean flow(String h,String p){
        return AUTH.contains(h) || CAPTCHA.matcher(h).find() ||
                (p!=null && p.matches("(?i).*/(?:oauth2?|authorize|signin|login|callback|checkout|payment|3ds)(?:/.*)?"));
    }
    static boolean suspiciousFile(String p){
        return p!=null && p.toLowerCase(Locale.ROOT).matches(".*\\.(?:jpg|png|gif|jpeg|txt|pdf|mp4|webm|docx?)\\.(?:apk|exe|bat|msi|scr|com|js|sh)$");
    }
    static final class Index {
        final byte[] data;
        final int[] offsets;
        final int count;
        Index(InputStream stream)throws IOException {
            ByteArrayOutputStream raw=new ByteArrayOutputStream(3100000);
            byte[] chunk=new byte[32768];
            int n;
            while((n=stream.read(chunk))!=-1){
                if(raw.size()+n>6000000)throw new IOException("Lista muito grande");
                raw.write(chunk,0,n);
            }
            data=raw.toByteArray();
            int lines=0;
            for(byte b:data)if(b==10)lines++;
            if(lines<1||lines>200000||data[data.length-1]!=10)throw new IOException("Lista truncada");
            count=lines; offsets=new int[count+1];
            int j=0;
            for(int i=0;i<data.length;i++)if(data[i]==10)offsets[++j]=i+1;
        }
        boolean contains(String h){
            int lo=0,hi=count-1;
            while(lo<=hi){
                int mid=(lo+hi)>>>1,start=offsets[mid],len=offsets[mid+1]-1-start;
                int cmp=len-h.length();
                for(int i=0;i<Math.min(len,h.length());i++){
                    int d=(data[start+i]&255)-h.charAt(i);if(d!=0){cmp=d;break;}
                }
                if(cmp<0)lo=mid+1;else if(cmp>0)hi=mid-1;else return true;
            }
            return false;
        }
    }
    // Não ampliar sintaxe contextual ou executar scriptlets de terceiros.
    static final class Additions {
        final Set<String> block=new HashSet<>(), allow=new HashSet<>();
        int ignored;
        void parse(BufferedReader input,Index base)throws IOException{
            int size=0,conditional=0;
            for(String row;(row=input.readLine())!=null;){
                size+=row.length()+1;
                if(size>8500000||block.size()+allow.size()>180000)throw new IOException("Lista muito grande");
                String line=row.trim().toLowerCase(Locale.ROOT);
                if(line.startsWith("!#if")){conditional++;continue;}
                if(line.startsWith("!#endif")){conditional=Math.max(0,conditional-1);continue;}
                if(conditional!=0||line.isEmpty()||"!#[".indexOf(line.charAt(0))>=0)continue;
                boolean except=line.startsWith("@@||");
                if(except) line=line.substring(2);
                if(line.startsWith("||")&&line.endsWith("^"))line=line.substring(2,line.length()-1);
                else if(line.startsWith("0.0.0.0 ")||line.startsWith("127.0.0.1 "))line=line.substring(line.indexOf(' ')+1).trim();
                else if(except){ignored++;continue;}
                if(!DOMAIN.matcher(line).matches()||line.matches("[0-9.]+")){ignored++;continue;}
                if(except)allow.add(line);
                else if(base==null || !base.contains(line))block.add(line);
            }
        }
    }

    final Index index;
    final Set<String> permanent;
    final Additions extra;
    final Map<String,String> cache=Collections.synchronizedMap(new LinkedHashMap<String,String>(256,0.75f,true){
        protected boolean removeEldestEntry(Map.Entry<String,String> e){return size()>768;}
    });
    Rules(Index i,Set<String> core,Additions e){index=i;permanent=core;extra=e;}
    String domain(String h){
        if(h.isEmpty()||h.length()>253||AUTH.contains(h)||CAPTCHA.matcher(h).find())return "";
        String prev=cache.get(h);
        if(prev!=null)return prev;
        String answer="";
        boolean except=false;
        for(String d=h;d.indexOf('.')>0;d=d.substring(d.indexOf('.')+1)){
            if(permanent.contains(d)){answer="base • "+d;break;}
            if(index!=null&&index.contains(d)){answer="lista • "+d;break;}
            except|=extra.allow.contains(d);
            if(extra.block.contains(d)&&answer.isEmpty())answer="assinatura • "+d;
        }
        if(except&&answer.startsWith("assinatura"))answer="";
        cache.put(h,answer);return answer;
    }
    String decide(String host, String path, boolean main){
        String h=host(host);
        if(AUTH.contains(h)||CAPTCHA.matcher(h).find())return "";
        if(BET.matcher(h).find())return "apostas";
        String why=domain(h);
        if(!why.isEmpty() && !(why.startsWith("assinatura") && media(path)))return why;
        if(!main && adPath(path))return "caminho publicitário";
        if(suspiciousFile(path))return "dupla extensão";
        return "";
    }
}
