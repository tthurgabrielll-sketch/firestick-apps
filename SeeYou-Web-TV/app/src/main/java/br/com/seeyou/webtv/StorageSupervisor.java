package br.com.seeyou.webtv;

import android.annotation.TargetApi;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.storage.StorageManager;
import java.io.File;
import java.io.IOException;
import java.util.UUID;

/** Measures this package only. No broad storage permissions or login-data deletion. */
final class StorageSupervisor {
    private static final int MAX_DEPTH=16;
    private static final int MAX_ENTRIES=40000;
    static final class Snapshot {
        final long totalBytes,cacheBytes; final boolean estimated;
        Snapshot(long total,long cache,boolean approx){totalBytes=total;cacheBytes=cache;estimated=approx;}
    }
    private StorageSupervisor(){}
    static Snapshot measure(Context context){
        if(Build.VERSION.SDK_INT>=26){
            try{return measurePlatform(context);}catch(Exception ignored){}
        }
        try{
            ApplicationInfo info=context.getApplicationInfo();
            long app=fileLength(info.sourceDir);
            if(info.splitSourceDirs!=null)for(String split:info.splitSourceDirs)app=StoragePolicy.total(app,fileLength(split));
            long data=bytes(new File(info.dataDir));
            data=StoragePolicy.total(data,bytes(context.getExternalFilesDir(null)));
            data=StoragePolicy.total(data,bytes(context.getExternalCacheDir()));
            long cache=StoragePolicy.total(bytes(context.getCacheDir()),bytes(context.getCodeCacheDir()));
            cache=StoragePolicy.total(cache,bytes(context.getExternalCacheDir()));
            // Platform versions place Chromium disk cache in different cache subdirectories.
            // The estimated total includes all private WebView data but does not read its contents.
            return new Snapshot(StoragePolicy.total(app,data),cache,true);
        }catch(RuntimeException e){return new Snapshot(-1L,-1L,true);}
    }
    @TargetApi(26) private static Snapshot measurePlatform(Context context)throws Exception{
        StorageStatsManager stats=context.getSystemService(StorageStatsManager.class);
        if(stats==null)throw new IOException("Storage statistics unavailable");
        UUID uuid=context.getApplicationInfo().storageUuid;
        if(uuid==null)uuid=StorageManager.UUID_DEFAULT;
        StorageStats s=stats.queryStatsForPackage(uuid,context.getPackageName(),android.os.Process.myUserHandle());
        return new Snapshot(StoragePolicy.total(s.getAppBytes(),s.getDataBytes()),s.getCacheBytes(),false);
    }
    private static long fileLength(String path){return path==null?0L:new File(path).length();}
    private static long bytes(File root){return bytes(root,0,new int[]{MAX_ENTRIES});}
    private static long bytes(File root,int depth,int[] budget){
        if(root==null||depth>MAX_DEPTH||budget[0]--<=0)return 0L;
        if(root.isFile())return root.length();File[] files=root.listFiles();long result=0L;
        if(files!=null)for(File file:files){if(budget[0]<=0)break;result=StoragePolicy.total(result,bytes(file,depth+1,budget));}
        return result;
    }
    /**
     * Only this application's strongly scoped scratch folder is eligible for manual deletion.
     * Chromium cache is cleared by WebView.clearCache(true); other WebView data is never traversed for deletion.
     */
    static void clearOwnedTemp(Context context){
        clearTempIn(context.getCacheDir());
        clearTempIn(context.getExternalCacheDir());
    }
    private static void clearTempIn(File cache){
        if(cache==null)return;
        try{
            File base=cache.getCanonicalFile();
            File scratch=new File(base,"seeyou-web-tmp");
            if(!scratch.getAbsolutePath().equals(scratch.getCanonicalPath()))return;
            if(scratch.isDirectory())deleteWithin(scratch,scratch.getCanonicalPath(),0,new int[]{MAX_ENTRIES});
        }catch(IOException|RuntimeException ignored){}
    }
    private static void deleteWithin(File entry,String root,int depth,int[] budget)throws IOException{
        if(depth>MAX_DEPTH||budget[0]--<=0)return;
        String canonical=entry.getCanonicalPath();
        if(!canonical.equals(root)&&!canonical.startsWith(root+File.separator))return;
        if(!entry.getAbsolutePath().equals(canonical))return;
        if(entry.isDirectory()){File[] files=entry.listFiles();if(files!=null)for(File f:files)deleteWithin(f,root,depth+1,budget);}
        if(!canonical.equals(root))entry.delete();
    }
}
