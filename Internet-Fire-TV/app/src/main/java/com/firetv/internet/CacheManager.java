package com.firetv.internet;
import android.content.Context;
import android.os.*;
import android.webkit.*;
import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Orçamento de cache descartável. Não remove Cookies, Local Storage, IndexedDB ou favoritos. */
final class CacheManager {
    static final long LIMIT=70L*1024*1024;
    private final File root,cache;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    volatile long cacheBytes,profileBytes,quotaUsage;
    private static boolean isLink(File f){try{return android.system.OsConstants.S_ISLNK(android.system.Os.lstat(f.getPath()).st_mode);}catch(android.system.ErrnoException e){return false;}}
    interface CanClear{boolean getAsBoolean();}
    interface Callback{void measured(boolean cleared);}
    CacheManager(Context c){root=new File(c.getApplicationInfo().dataDir,"app_webview");cache=c.getCacheDir();}
    private static long size(File f){
        if(isLink(f))return 0;
        if(f.isFile())return f.length();
        long n=0;File[] children=f.listFiles();if(children!=null)for(File child:children)n+=size(child);return n;
    }
    private static long webCache(File dir){
        if(isLink(dir))return 0;
        if(!dir.isDirectory())return 0;
        String name=dir.getName();
        if(name.equals("Cache")||name.equals("Code Cache")||name.equals("GPUCache")||name.equals("DawnCache")||name.equals("CacheStorage"))return size(dir);
        long n=0;File[] a=dir.listFiles();if(a!=null)for(File f:a)if(f.isDirectory())n+=webCache(f);return n;
    }
    private static void cleanOwn(File f){
        if(isLink(f)){f.delete();return;}
        File[] a=f.listFiles();if(a!=null)for(File child:a)cleanOwn(child);f.delete();
    }
    void check(WebView view,boolean forced,CanClear canClear,Callback callback){
        if(worker.isShutdown()||!busy.compareAndSet(false,true))return;
        // Quota é estimativa de armazenamento de origem, não tamanho de cache.
        try{WebStorage.getInstance().getOrigins(origins->{long total=0;for(Object o:origins.values())if(o instanceof WebStorage.Origin)total+=((WebStorage.Origin)o).getUsage();quotaUsage=total;});}catch(RuntimeException ignored){}
        worker.execute(()->{
            long web=webCache(root),app=size(cache);cacheBytes=web+app;profileBytes=size(root);
            boolean clear=forced||cacheBytes>=LIMIT;
            main.post(()->{
                if(worker.isShutdown()){busy.set(false);return;}
                if(clear&&!forced&&!canClear.getAsBoolean()){busy.set(false);callback.measured(false);return;}
                if(clear&&view!=null){try{view.clearCache(true);}catch(RuntimeException ignored){}}
                // Só diretório temporário que pertence a este app, não arquivos ativos do Chromium.
                if(clear)worker.execute(()->{cleanOwn(new File(cache,"internet-tmp"));cacheBytes=webCache(root)+size(cache);profileBytes=size(root);main.post(()->{busy.set(false);callback.measured(true);});});
                else{busy.set(false);callback.measured(false);}
            });
        });
    }
    void close(){worker.shutdownNow();}
}
