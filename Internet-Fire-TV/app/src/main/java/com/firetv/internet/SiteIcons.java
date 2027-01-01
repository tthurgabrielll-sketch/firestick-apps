package com.firetv.internet;
import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** Ícones armazenados localmente só de páginas visitadas; sem consulta a serviços de favicon terceiros. */
final class SiteIcons {
    private final File dir;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Set<String> attempted=Collections.synchronizedSet(new HashSet<>());
    SiteIcons(Context c){dir=new File(c.getCacheDir(),"site-icons");dir.mkdirs();}
    private File path(String url){
        if(url==null)return null;String host=Urls.host(url);if(host.isEmpty())return null;
        try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(host.getBytes("UTF-8"));StringBuilder s=new StringBuilder();for(byte b:digest)s.append(String.format(Locale.ROOT,"%02x",b&255));return new File(dir,s+".png");}catch(Exception e){return null;}
    }
    Bitmap get(String url){File f=path(url);return f!=null&&f.isFile()&&f.length()<131072?BitmapFactory.decodeFile(f.getPath()):null;}
    void remember(String url,Bitmap icon){File f=path(url);if(f==null||icon.isRecycled()||worker.isShutdown())return;try{Bitmap scaled=Bitmap.createScaledBitmap(icon,64,64,true);Bitmap copy=scaled.copy(Bitmap.Config.ARGB_8888,false);if(copy==null)return;worker.execute(()->save(f,copy));}catch(Exception ignored){}}
    private void save(File f,Bitmap b){
        if(b==null)return;dir.mkdirs();File tmp=new File(dir,f.getName()+".tmp");try(FileOutputStream out=new FileOutputStream(tmp)){b.compress(Bitmap.CompressFormat.PNG,100,out);}catch(Exception e){tmp.delete();return;}if(!tmp.renameTo(f))tmp.delete();
    }
    void fetchVisited(String url){
        File f=path(url);if(f==null||f.exists()||worker.isShutdown())return;if(attempted.size()>=256)attempted.clear();if(!attempted.add(f.getName()))return;
        String host=Urls.host(url);if(host.isEmpty()||!host.matches("[a-z0-9.-]+")||!url.startsWith("https://"))return;
        try{worker.execute(()->{
            if(f.exists())return;HttpURLConnection conn=null;
            try{
                conn=(HttpURLConnection)new URL("https://"+host+"/favicon.ico").openConnection(Proxy.NO_PROXY);
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(2200);conn.setReadTimeout(2200);
                if(conn.getResponseCode()!=200||conn.getContentLength()>131072)return;
                ByteArrayOutputStream buf=new ByteArrayOutputStream();try(InputStream in=conn.getInputStream()){byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;){if(buf.size()+n>131072)return;buf.write(b,0,n);}}
                byte[] raw=buf.toByteArray();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,o);
                if(o.outWidth<1||o.outHeight<1||o.outWidth>512||o.outHeight>512)return;
                Bitmap icon=BitmapFactory.decodeByteArray(raw,0,raw.length);if(icon!=null)save(f,Bitmap.createScaledBitmap(icon,64,64,true));
            }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
        });}catch(RejectedExecutionException ignored){}
    }
    void close(){worker.shutdownNow();}
}
