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
    static final Map<String,String> EXTRA=new LinkedHashMap<>();
    static {
        EXTRA.put("Extras/inspiration.m3u","https://github.com/inspirationlinks/m3u/raw/live/tv.m3u");
        EXTRA.put("Extras/filmes-hd.m3u","https://raw.githubusercontent.com/Mickagool/IPTV-BR/main/filmes-hd.m3u");
        EXTRA.put("Extras/filmes-series-br.m3u","https://raw.githubusercontent.com/ricardschmidt/Iptv-Brasil-2026/master/listas/ao-vivo/BR-filmes-series.m3u");
        EXTRA.put("Extras/movies.m3u","https://iptv-org.github.io/iptv/categories/movies.m3u");
        EXTRA.put("Extras/vip.json","https://700sjro44343.vicp.fun/vip/vip/tv.json");
        EXTRA.put("Extras/mundo.m3u","https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8");
        for(String code:new String[]{"br","pt"})EXTRA.put("Extras/"+code+".m3u","https://raw.githubusercontent.com/iptv-org/iptv/master/streams/"+code+".m3u");
    }
    static String source(String path){return EXTRA.containsKey(path)?EXTRA.get(path):ROOT+path;}
    static final String TREE="https://api.github.com/repos/iptv-org/iptv/git/trees/gh-pages?recursive=1";
    static final long TTL=8*60*60*1000L, MAX_BYTES=12*1024*1024, CACHE_LIMIT=96*1024*1024;
    private final Context ctx;
    private final File cache;
    private final SharedPreferences prefs;
    static final Object LOCK=new Object();
    Catalog(Context c){ctx=c.getApplicationContext();cache=new File(ctx.getCacheDir(),"playlists");cache.mkdirs();prefs=ctx.getSharedPreferences("catalog",0);}
    String lastPath(){return prefs.getString("lastPath","countries/br.m3u");}
    void lastPath(String path){prefs.edit().putString("lastPath",path).apply();}
    long updated(String path){return prefs.getLong("updated:"+path,0L);}
    private static String key(String path){
        try{byte[] b=MessageDigest.getInstance("SHA-256").digest(path.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static boolean validPath(String p){return "Extras/vip.json".equals(p)||p.matches("[a-zA-Z0-9_./-]+\\.m3u")&&!p.contains("..")&&!p.startsWith("/");}
    private static byte[] read(InputStream input,long limit)throws IOException{
        try(InputStream in=input; ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("Arquivo excede o limite");out.write(b,0,n);}return out.toByteArray();}
    }
    private static HttpURLConnection connect(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","A-Cabo/1.0");return c;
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
    // Only consume the live playlist, never remote code or parser definitions.
    private static byte[] vipPlaylist(byte[] doc) throws IOException {
        try {
            JSONArray lives=new JSONObject(new String(doc,StandardCharsets.UTF_8)).getJSONArray("lives");
            for(int i=0;i<Math.min(lives.length(),32);i++){
                JSONObject item=lives.optJSONObject(i);
                if(item==null)continue;
                String address=item.optString("url","").trim();
                if(!address.startsWith("https://cdn.jsdelivr.net/gh/Guovin/iptv-api@")||
                   !address.endsWith("/output/result.m3u")||address.contains(".."))continue;
                HttpURLConnection feed=connect(address);
                try{
                    if(feed.getResponseCode()!=200)continue;
                    return read(feed.getInputStream(),MAX_BYTES);
                }finally{feed.disconnect();}
            }
            throw new IOException("Catálogo sem lista HTTPS compatível");
        }catch(JSONException e){throw new IOException("Catálogo JSON inválido",e);}
    }
    Result load(String path,boolean force)throws IOException{
        if(!validPath(path))throw new IOException("Lista inválida");
        File f=new File(cache,key(path)+".m3u");
        synchronized(LOCK){
            if(!force&&f.exists()&&System.currentTimeMillis()-updated(path)<TTL)return new Result(parseFile(f,path),false);
            HttpURLConnection connection=null;
            try {
                connection=connect(source(path));String etag=prefs.getString("etag:"+path,"");
                if(!path.endsWith(".json")&&f.exists()&&!etag.isEmpty())connection.setRequestProperty("If-None-Match",etag);
                int code=connection.getResponseCode();
                if(code==304&&f.exists()){prefs.edit().putLong("updated:"+path,System.currentTimeMillis()).apply();f.setLastModified(System.currentTimeMillis());return new Result(parseFile(f,path),false);}
                if(code!=200)throw new IOException("HTTP "+code);
                byte[] bytes=read(connection.getInputStream(),MAX_BYTES);
                if(path.endsWith(".json"))bytes=vipPlaylist(bytes);
                String txt=new String(bytes,StandardCharsets.UTF_8);
                if(!txt.replace("\uFEFF","").trim().startsWith("#EXTM3U"))throw new IOException("Resposta não é M3U");
                List<M3u.Channel> cs=M3u.parse(new StringReader(txt),source(path));
                if(cs.isEmpty())throw new IOException("Lista remota vazia");
                writeAtomic(f,bytes);String newTag=connection.getHeaderField("ETag");
                prefs.edit().putLong("updated:"+path,System.currentTimeMillis()).putString("etag:"+path,newTag==null?"":newTag).apply();evict(f);
                return new Result(cs,false);
            }catch(IOException e){if(f.exists())return new Result(parseFile(f,path),true);throw e;}
            finally{if(connection!=null)connection.disconnect();}
        }
    }
    private static List<M3u.Channel> parseFile(File f,String path)throws IOException{
        try(Reader r=new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8)){return M3u.parse(r,source(path));}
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
        try(BufferedReader br=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){List<String> p=new ArrayList<>(EXTRA.keySet());String l;while((l=br.readLine())!=null)if(!l.equals("categories/movies.m3u")&&validPath(l)&&!EXTRA.containsKey(l))p.add(l);return p;}
    }
}
