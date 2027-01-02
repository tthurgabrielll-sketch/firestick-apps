package com.acabo.tv;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

final class Catalog {
    static final String ROOT="https://iptv-org.github.io/iptv/";
    static final String[] PICKS={"Brasil/0.m3u","Brasil/1.m3u","Brasil/2.m3u","Brasil/3.m3u","Brasil/4.m3u","Brasil/5.m3u","Brasil/6.m3u","Brasil/7.m3u","Filmes/8.m3u","Series/9.m3u","Extras/filmes-series-br.m3u","Filmes/11.m3u","Series/12.m3u","Extras/filmes-hd.m3u","Series/14.m3u","Brasil/15.m3u","countries/br.m3u","Extras/br.m3u","categories/sports.m3u","Extras/movies.m3u","Extras/pt.m3u","Brasil/tblack.m3u","Brasil/alandlon.m3u"};
    static final String[] TITLES={"TV Mundial","TV aberta Brasil","Brasil IPTV","Brasil público","Brasil completo","Abertos regionais","Esportes","Brasil unificado","Cinema mundial","Séries mundiais","Canais de cinema","Filmes Brasil","Doramas","Filmes HD","Séries HD","Brasil gratuito","TV aberta – Brasil","Brasil · Fontes diretas","Esportes internacionais","Cinema e variedades","Portugal · Fontes diretas","TBlack · Brasil","AlanDlon · Brasil"};
    static int kind(String path){return path.startsWith("Filmes/")||path.equals(PICKS[13])?1:path.startsWith("Series/")?2:0;}
    static final Map<String,String> EXTRA=new LinkedHashMap<>();
    static {
        EXTRA.put(PICKS[0],"https://raw.githubusercontent.com/0uand/iptv-mundial/main/tv.m3u");
        EXTRA.put(PICKS[1],"https://raw.githubusercontent.com/0uand/iptv-mundial/main/hubs/tv-aberta-brasil.m3u");
        EXTRA.put(PICKS[2],"https://raw.githubusercontent.com/iptv-com/iptv/main/lists/brazil.m3u");
        EXTRA.put(PICKS[3],"https://raw.githubusercontent.com/Tenentedoexercitodeproplayersemjogos/Listas-IPTV-Brasil/main/listas-prontas/Brasil-PT-BR-Oficial-Publico.m3u");
        EXTRA.put(PICKS[4],"https://raw.githubusercontent.com/Tenentedoexercitodeproplayersemjogos/Listas-IPTV-Brasil/main/listas-prontas/Brasil-PT-BR-Completa.m3u");
        EXTRA.put(PICKS[5],"https://raw.githubusercontent.com/ricardschmidt/Iptv-Brasil-2026/master/listas/ao-vivo/BR-abertos.m3u");
        EXTRA.put(PICKS[6],"https://raw.githubusercontent.com/ricardschmidt/Iptv-Brasil-2026/master/listas/ao-vivo/BR-esportes.m3u");
        EXTRA.put(PICKS[7],"https://raw.githubusercontent.com/barretospti/iptv-unified-br/main/public/playlist.m3u");
        EXTRA.put(PICKS[8],"https://raw.githubusercontent.com/0uand/iptv-mundial/main/filmes.m3u");
        EXTRA.put(PICKS[9],"https://raw.githubusercontent.com/0uand/iptv-mundial/main/series.m3u");
        EXTRA.put(PICKS[10],"https://raw.githubusercontent.com/ricardschmidt/Iptv-Brasil-2026/master/listas/ao-vivo/BR-filmes-series.m3u");
        EXTRA.put(PICKS[11],"https://raw.githubusercontent.com/iptvbrazil2030/iptv/main/filmes.m3u");
        EXTRA.put(PICKS[12],"https://raw.githubusercontent.com/iptvbrazil2030/iptv/main/reserva/series/dorama.m3u");
        EXTRA.put(PICKS[13],"https://raw.githubusercontent.com/Mickagool/IPTV-BR/main/filmes-hd.m3u");
        EXTRA.put(PICKS[14],"https://raw.githubusercontent.com/Mickagool/IPTV-BR/main/series-hd.m3u");
        EXTRA.put(PICKS[15],"https://raw.githubusercontent.com/rmf191084-byte/lista-iptv-brasil-gratuita/main/lista.m3u");
        EXTRA.put(PICKS[21],"https://ewertonmendes.github.io/tblack-iptv/playlist.m3u");
        EXTRA.put(PICKS[22],"https://raw.githubusercontent.com/AlanDlon/iptv-brasil/main/brasil.m3u");
        EXTRA.put("Extras/inspiration.m3u","https://github.com/inspirationlinks/m3u/raw/live/tv.m3u");
        EXTRA.put("Extras/filmes-hd.m3u","https://raw.githubusercontent.com/Mickagool/IPTV-BR/main/filmes-hd.m3u");
        EXTRA.put("Extras/filmes-series-br.m3u","https://raw.githubusercontent.com/ricardschmidt/Iptv-Brasil-2026/master/listas/ao-vivo/BR-filmes-series.m3u");
        EXTRA.put("Extras/movies.m3u","https://iptv-org.github.io/iptv/categories/movies.m3u");
        EXTRA.put("Extras/vip.json","https://700sjro44343.vicp.fun/vip/vip/tv.json");
        EXTRA.put("Extras/mundo.m3u","https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8");
        for(String code:new String[]{"br","pt"})EXTRA.put("Extras/"+code+".m3u","https://raw.githubusercontent.com/iptv-org/iptv/master/streams/"+code+".m3u");
    }
    static String source(String path){if(path.matches("VIP/[0-2][.]m3u"))return Vip.LIVE[path.charAt(4)-48];return EXTRA.containsKey(path)?EXTRA.get(path):ROOT+path;}
    static final String TREE="https://api.github.com/repos/iptv-org/iptv/git/trees/gh-pages?recursive=1";
    static final long TTL=8*60*60*1000L, MAX_BYTES=28*1024*1024, CACHE_LIMIT=96*1024*1024;
    private final Context ctx;
    private final File cache;
    private final SharedPreferences prefs;
    static final Object LOCK=new Object();
    static final java.util.concurrent.ConcurrentHashMap<String,Object> PATH_LOCKS=new java.util.concurrent.ConcurrentHashMap<>();
    Catalog(Context c){ctx=c.getApplicationContext();cache=new File(ctx.getCacheDir(),"playlists");cache.mkdirs();prefs=ctx.getSharedPreferences("catalog",0);}
    String lastPath(){return prefs.getString("lastPath","countries/br.m3u");}
    void lastPath(String path){prefs.edit().putString("lastPath",path).apply();}
    long updated(String path){return prefs.getLong("updated:"+path,0L);}
    private static String key(String path){
        try{byte[] b=MessageDigest.getInstance("SHA-256").digest(path.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static boolean validPath(String p){return "Extras/vip.json".equals(p)||p.matches("[a-zA-Z0-9_./-]+\\.m3u")&&!p.contains("..")&&!p.startsWith("/");}
    static byte[] read(InputStream input,long limit)throws IOException{
        try(InputStream in=input; ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("Arquivo excede o limite");out.write(b,0,n);}return out.toByteArray();}
    }
    static HttpURLConnection connect(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(5500);c.setReadTimeout(12000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","A-Cabo/2.6");return c;
    }
    private static void writeAtomic(File f,byte[] bytes)throws IOException{
        File temp=File.createTempFile("incoming",".tmp",f.getParentFile());try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);}
            if(!temp.renameTo(f))throw new IOException("Não foi possível gravar cache");
        }finally{temp.delete();}
    }
    private void evict(File keep){
        File[] fs=cache.listFiles((dir,n)->n.endsWith(".m3u"));if(fs==null)return;long sum=0;for(File f:fs)sum+=f.length();Arrays.sort(fs,Comparator.comparingLong(File::lastModified));
        for(File f:fs){if(sum<=CACHE_LIMIT)break;if(!f.equals(keep)){long sz=f.length();if(f.delete())sum-=sz;}}
    }
    static final class Result {
        final List<M3u.Channel> channels;final boolean stale;
        Result(List<M3u.Channel> c,boolean s){channels=c;stale=s;}
    }
    boolean fresh(String path){File f=new File(cache,key(path)+".m3u");return f.exists()&&System.currentTimeMillis()-updated(path)<TTL;}
    List<M3u.Channel> cached(String path)throws IOException{return cached(path,false);}
    List<M3u.Channel> cached(String path,boolean liveOnly)throws IOException{if(!validPath(path))return Collections.emptyList();File f=new File(cache,key(path)+".m3u");if(!f.exists())return Collections.emptyList();return parseFile(f,path,liveOnly);}
    Result load(String path,boolean force)throws IOException{return load(path,force,false);}
    Result load(String path,boolean force,boolean liveOnly)throws IOException{
        if(!validPath(path))throw new IOException("Lista inválida");
        File f=new File(cache,key(path)+".m3u");
        synchronized(PATH_LOCKS.computeIfAbsent(path,p->new Object())){
            if(!force&&f.exists()&&System.currentTimeMillis()-updated(path)<TTL)return new Result(parseFile(f,path,liveOnly),false);
            HttpURLConnection connection=null;
            try {
                connection=connect(source(path));String etag=prefs.getString("etag:"+path,"");
                if(!path.endsWith(".json")&&f.exists()&&!etag.isEmpty())connection.setRequestProperty("If-None-Match",etag);
                int code=connection.getResponseCode();
                if(code==304&&f.exists()){prefs.edit().putLong("updated:"+path,System.currentTimeMillis()).apply();f.setLastModified(System.currentTimeMillis());return new Result(parseFile(f,path,liveOnly),false);}
                if(code!=200)throw new IOException("HTTP "+code);
                // Stream large lists to disk; never allocate a second giant String/byte[] for ordinary M3U.
                File temp=File.createTempFile("incoming",".tmp",cache);
                try{
                    try(InputStream in=connection.getInputStream();OutputStream out=new FileOutputStream(temp)){
                        byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>MAX_BYTES)throw new IOException("Arquivo excede o limite");out.write(b,0,n);}
                    }
                    if(!isM3u(temp)&&(path.startsWith("VIP/")||path.startsWith("Extras/"))){
                        String raw;try(InputStream in=new FileInputStream(temp)){raw=new String(read(in,MAX_BYTES),StandardCharsets.UTF_8).replace("\uFEFF","").trim();}
                        String list=Vip.playlist(raw,connection.getURL().toString());
                        try(OutputStream out=new FileOutputStream(temp)){out.write(list.getBytes(StandardCharsets.UTF_8));}
                    }
                    if(!isM3u(temp))throw new IOException("Resposta não é M3U");
                    List<M3u.Channel> cs=parseFile(temp,path,liveOnly);if(cs.isEmpty())throw new IOException("Lista remota vazia");
                    synchronized(LOCK){if(!temp.renameTo(f))throw new IOException("Falha ao gravar cache");evict(f);}
                    String newTag=connection.getHeaderField("ETag");
                    prefs.edit().putLong("updated:"+path,System.currentTimeMillis()).putString("etag:"+path,newTag==null?"":newTag).apply();return new Result(cs,false);
                }finally{temp.delete();}
            }catch(IOException e){if(f.exists())return new Result(parseFile(f,path,liveOnly),true);throw e;}
            finally{if(connection!=null)connection.disconnect();}
        }
    }
    private static boolean isM3u(File f)throws IOException{
        try(InputStream in=new FileInputStream(f)){byte[] header=new byte[1024];int n=in.read(header);return n>0&&new String(header,0,n,StandardCharsets.UTF_8).replace("\uFEFF","").trim().startsWith("#EXTM3U");}
    }
    private static List<M3u.Channel> parseFile(File f,String path,boolean liveOnly)throws IOException{
        try(Reader r=new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8)){int hint=kind(path);return M3u.parse(r,source(path),c->{if(hint!=0)return !liveOnly;int k=Unified.kind(c,0);return k==Unified.LIVE?ChannelPolicy.allowed(c):!liveOnly;});}
    }
    List<String> paths(boolean refresh)throws IOException{
        File f=new File(cache,"catalog.txt");
        if(refresh||!f.exists()||System.currentTimeMillis()-f.lastModified()>TTL){
            HttpURLConnection c=null;
            try{c=connect(TREE);if(c.getResponseCode()!=200)throw new IOException("Catálogo indisponível");JSONObject json=new JSONObject(new String(read(c.getInputStream(),MAX_BYTES),StandardCharsets.UTF_8));if(json.optBoolean("truncated"))throw new IOException("Catálogo incompleto");
                JSONArray arr=json.getJSONArray("tree");TreeSet<String> p=new TreeSet<>();for(int i=0;i<arr.length();i++){String name=arr.getJSONObject(i).optString("path");if(validPath(name))p.add(name);}
                if(p.size()<100)throw new IOException("Catálogo incompleto");StringBuilder b=new StringBuilder();for(String name:p)b.append(name).append('\n');
                synchronized(LOCK){writeAtomic(f,b.toString().getBytes(StandardCharsets.UTF_8));}
            }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
        }
        return localPaths();
    }
    List<String> localPaths() throws IOException {
        File f=new File(cache,"catalog.txt");
        InputStream in=f.exists()?new FileInputStream(f):ctx.getAssets().open("catalog.txt");
        try(BufferedReader br=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){List<String> p=new ArrayList<>(EXTRA.keySet());for(int n=0;n<Vip.LIVE.length;n++)p.add("VIP/"+n+".m3u");String l;while((l=br.readLine())!=null)if(!l.equals("categories/movies.m3u")&&validPath(l)&&!EXTRA.containsKey(l))p.add(l);return p;}
    }
}
