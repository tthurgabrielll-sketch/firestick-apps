package com.firetv.internet;
import java.io.*;
import java.util.*;

/** Subconjunto ABP deliberadamente conservador. Imutável após a construção e seguro no worker da WebView. */
final class FilterEngine {
    private final Set<String> block=new HashSet<>(), allow=new HashSet<>(), third=new HashSet<>();
    private final Map<String,List<String>> paths=new HashMap<>(), exceptions=new HashMap<>(), thirdPaths=new HashMap<>();
    private final Map<String,List<java.util.regex.Pattern>> wild=new HashMap<>(), wildThird=new HashMap<>(), wildAllow=new HashMap<>();
    private static final int LIMIT=180000;
    private int count;
    int size(){return count;}
    void read(BufferedReader r)throws IOException{String s;while((s=r.readLine())!=null&&count<LIMIT)add(s);}
    void add(String raw){
        if(count>=LIMIT)return;
        String s=raw.trim().toLowerCase(Locale.ROOT);
        if(s.length()>350 || s.isEmpty() || s.startsWith("!") || s.startsWith("[") || s.contains("##")||s.contains("#@"))return;
        if(s.startsWith("0.0.0.0 ")||s.startsWith("127.0.0.1 ")){String h=s.split("\\s+")[1];if(valid(h)&&block.add(h))count++;return;}
        boolean ex=s.startsWith("@@");if(ex)s=s.substring(2);
        boolean tp=false;int option=s.indexOf('$');
        if(option>=0){String opt=s.substring(option+1);if(!opt.equals("third-party")||ex)return;tp=true;s=s.substring(0,option);}
        if(!s.startsWith("||"))return;
        s=s.substring(2);
        if(s.endsWith("^")&&valid(s.substring(0,s.length()-1))){
            String h=s.substring(0,s.length()-1);if((ex?allow:tp?third:block).add(h))count++;return;
        }
        // Apenas caminhos ancorados; curingas limitados, sem regex arbitrária.
        int slash=s.indexOf('/'); if(slash<1||s.contains("|"))return;
        String h=s.substring(0,slash),p=s.substring(slash);
        if(!valid(h)||p.length()<4)return;
        if(p.contains("*")||p.contains("^")){
            // Host ancorado e padrões simples com no máximo um curinga. Sem regex fornecida por terceiros.
            if(stars(p)>1||p.startsWith("/*")||p.contains("**"))return;
            StringBuilder regex=new StringBuilder("^");StringBuilder literal=new StringBuilder();
            for(char ch:p.toCharArray()){
                if(ch=='*'||ch=='^'){
                    if(literal.length()>0){regex.append(java.util.regex.Pattern.quote(literal.toString()));literal.setLength(0);}
                    regex.append(ch=='*'?".*":"(?:[^a-zA-Z0-9_.%\\\\-]|$)");
                }else literal.append(ch);
            }
            if(literal.length()>0)regex.append(java.util.regex.Pattern.quote(literal.toString()));
            Map<String,List<java.util.regex.Pattern>> map=ex?wildAllow:tp?wildThird:wild;
            List<java.util.regex.Pattern> rules=items(map,h);
            if(rules.size()<256){rules.add(java.util.regex.Pattern.compile(regex.toString()));count++;}
            return;
        }
        items(ex?exceptions:tp?thirdPaths:paths,h).add(p);count++;
    }
    private static int stars(String p){int n=0;for(int i=0;i<p.length();i++)if(p.charAt(i)=='*')n++;return n;}
    private static <T> List<T> items(Map<String,List<T>> m,String h){List<T> a=m.get(h);if(a==null){a=new ArrayList<>();m.put(h,a);}return a;}
    private static boolean valid(String h){return h.length()<254&&h.matches("[a-z0-9][a-z0-9.-]*\\.[a-z0-9-]+")&&!h.contains("..");}
    private static boolean contains(Set<String> list,String h){for(String k=h;!k.isEmpty();){if(list.contains(k))return true;int i=k.indexOf('.');if(i<0)break;k=k.substring(i+1);}return false;}
    private static boolean pathMatches(Map<String,List<String>> rules,String host,String path){for(String h=host;!h.isEmpty();){List<String> a=rules.get(h);if(a!=null)for(String p:a)if(path.startsWith(p))return true;int i=h.indexOf('.');if(i<0)break;h=h.substring(i+1);}return false;}
    private static boolean patternMatches(Map<String,List<java.util.regex.Pattern>> rules,String host,String path){
        if(path.length()>4096)return false;
        for(String h=host;!h.isEmpty();){List<java.util.regex.Pattern> a=rules.get(h);if(a!=null)for(java.util.regex.Pattern p:a)if(p.matcher(path).find())return true;int i=h.indexOf('.');if(i<0)break;h=h.substring(i+1);}return false;
    }
    boolean blocksDomain(String host){String h=host.toLowerCase(Locale.ROOT);return !Urls.mediaHostCritical(h)&&!contains(allow,h)&&contains(block,h);}
    boolean blocks(String url,String page){
        String h=Urls.host(url);if(h.isEmpty())return false;
        if(Urls.mediaCritical(url,page))return false;
        String p;try{java.net.URI u=new java.net.URI(url);p=(u.getRawPath()==null?"":u.getRawPath())+(u.getRawQuery()==null?"":"?"+u.getRawQuery());p=p.toLowerCase(Locale.ROOT);}catch(Exception e){return false;}
        if(contains(allow,h)||pathMatches(exceptions,h,p)||patternMatches(wildAllow,h,p))return false;
        if(contains(block,h)||pathMatches(paths,h,p)||patternMatches(wild,h,p))return true;
        return !page.isEmpty()&&!Urls.sameSite(url,page)&&(contains(third,h)||pathMatches(thirdPaths,h,p)||patternMatches(wildThird,h,p));
    }
}
