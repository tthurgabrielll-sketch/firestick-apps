package com.acabo.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;

// Per-stream health. A successful video frame is stronger than an HTTP HEAD response.
// Temporary failures are not permanent deletions; new alternatives can recover a favorite.
final class Availability {
    static final long FAILED=20*60*1000L, GONE=6*60*60*1000L, GOOD=3*86400000L;
    private final MainActivity a;
    private final SharedPreferences prefs;
    private final ThreadPoolExecutor probes=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<>(10));
    private final Map<String,Long> nextProbe=new HashMap<>(); // UI thread only
    private final Map<M3u.Stream,String> keys=Collections.synchronizedMap(new WeakHashMap<>());
    Availability(MainActivity a){this.a=a;prefs=a.getSharedPreferences("live-health-v3",Context.MODE_PRIVATE);}
    String streamKey(M3u.Stream stream){String id=keys.get(stream);if(id==null){id=Unified.uuid(stream.url+"|"+new TreeMap<>(stream.headers));keys.put(stream,id);}return id;}
    // Prewarm hashes when the catalogue is built, without touching network.
    String key(M3u.Channel c){for(M3u.Stream stream:c.streams)streamKey(stream);return Unified.liveKey(c);}
    long lastGood(M3u.Stream stream){return prefs.getLong("ok:"+streamKey(stream),0);}
    boolean bad(M3u.Stream stream){return prefs.getLong("bad:"+streamKey(stream),0)>System.currentTimeMillis();}
    boolean hidden(M3u.Channel c){if(c.streams.isEmpty())return true;for(M3u.Stream stream:c.streams)if(!bad(stream))return false;return true;}
    boolean proven(M3u.Channel c){long now=System.currentTimeMillis();for(M3u.Stream stream:c.streams)if(!bad(stream)&&now-lastGood(stream)<GOOD)return true;return false;}
    List<M3u.Stream> candidates(M3u.Channel channel){
        List<M3u.Stream> result=new ArrayList<>();for(M3u.Stream stream:channel.streams)if(!bad(stream))result.add(stream);
        // Stable order: proven working first, then the as-yet untested alternatives.
        result.sort((x,y)->Long.compare(lastGood(y),lastGood(x)));return result;
    }
    boolean online(){
        try{ConnectivityManager cm=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);return cap!=null&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception ignored){return false;}
    }
    void fail(M3u.Stream stream, boolean definite){if(!online())return;String id=streamKey(stream);prefs.edit().putLong("bad:"+id,System.currentTimeMillis()+(definite?GONE:FAILED)).remove("ok:"+id).apply();}
    void worked(M3u.Stream stream){String id=streamKey(stream);prefs.edit().remove("bad:"+id).putLong("ok:"+id,System.currentTimeMillis()).apply();}
    void clear(){prefs.edit().clear().apply();nextProbe.clear();}
    // HEAD metadata only, never fetch broadcast content as part of a scan.
    boolean definitelyGone(M3u.Stream stream){
        if(!stream.url.startsWith("https://")&&!stream.url.startsWith("http://"))return false;
        HttpURLConnection h=null;
        try{h=Catalog.connect(stream.url);h.setRequestMethod("HEAD");h.setConnectTimeout(2200);h.setReadTimeout(2800);for(Map.Entry<String,String> e:stream.headers.entrySet())h.setRequestProperty(e.getKey(),e.getValue());int status=h.getResponseCode();return status==404||status==410;}catch(Exception ignored){return false;}finally{if(h!=null)h.disconnect();}
    }
    void scan(List<M3u.Channel> live){
        if(!online()||probes.isShutdown()||probes.getQueue().remainingCapacity()<3)return;
        long now=System.currentTimeMillis();int count=0;
        List<M3u.Channel> order=new ArrayList<>(live.size());
        for(M3u.Channel item:live)if(a.isFavorite(item))order.add(item);
        for(M3u.Channel item:live)if(!a.isFavorite(item))order.add(item);
        for(M3u.Channel c:order)for(M3u.Stream stream:c.streams){
            if(bad(stream)||now-lastGood(stream)<3600000)continue;
            String id=streamKey(stream);if(nextProbe.getOrDefault(id,0L)>now)continue;
            if(count>=6||probes.getQueue().remainingCapacity()<1)return;
            nextProbe.put(id,now+15*60*1000L);count++;
            try{probes.execute(()->{if(a.destroyed||!online())return;
                if(definitelyGone(stream)&&System.currentTimeMillis()-lastGood(stream)>3600000){
                    fail(stream,true);a.ui.post(()->{if(!a.destroyed)a.healthChanged();});
                }
            });}catch(RejectedExecutionException ignored){nextProbe.remove(id);return;}
        }
    }
    void close(){probes.shutdownNow();}
}
