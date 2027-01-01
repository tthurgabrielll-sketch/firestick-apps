package com.acabo.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;

// Do not equate a timeout/offline network with a broken channel.
// Definite HTTP failures or exhausted playback alternatives are hidden temporarily.
final class Availability {
    private static final long TTL=6*60*60*1000L;
    private final MainActivity a;
    private final SharedPreferences prefs;
    private final ThreadPoolExecutor probes=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<>(48));
    private final Set<String> checked=new HashSet<>();
    private final Map<M3u.Channel,String> keys=Collections.synchronizedMap(new WeakHashMap<>());
    Availability(MainActivity a){this.a=a;prefs=a.getSharedPreferences("live-availability",Context.MODE_PRIVATE);}
    String key(M3u.Channel c){String hit=keys.get(c);if(hit!=null)return hit;List<String> streams=new ArrayList<>();for(M3u.Stream s:c.streams)streams.add(s.url+"|"+new TreeMap<>(s.headers));Collections.sort(streams);String k=Unified.uuid(Unified.liveKey(c)+"|"+String.join("|",streams));keys.put(c,k);return k;}
    boolean hidden(M3u.Channel c){return prefs.getLong(key(c),0)>System.currentTimeMillis();}
    boolean online(){
        try{ConnectivityManager cm=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);return cap!=null&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception ignored){return false;}
    }
    void fail(M3u.Channel c){if(online())prefs.edit().putLong(key(c),System.currentTimeMillis()+TTL).apply();}
    void worked(M3u.Channel c){prefs.edit().remove(key(c)).apply();}
    void clear(){prefs.edit().clear().apply();checked.clear();}
    // HEAD only; do not download broadcast media. A server that refuses HEAD is unknown.
    boolean definitelyGone(M3u.Stream stream){
        if(!stream.url.startsWith("https://")&&!stream.url.startsWith("http://"))return false;
        HttpURLConnection h=null;
        try{h=Catalog.connect(stream.url);h.setRequestMethod("HEAD");h.setConnectTimeout(2500);h.setReadTimeout(3000);for(Map.Entry<String,String> e:stream.headers.entrySet())h.setRequestProperty(e.getKey(),e.getValue());int status=h.getResponseCode();return status==404||status==410;}catch(Exception ignored){return false;}finally{if(h!=null)h.disconnect();}
    }
    void scan(List<M3u.Channel> live){
        if(!online()||probes.isShutdown()||probes.getQueue().remainingCapacity()<4)return;
        int count=0;for(M3u.Channel c:live){if(c.streams.isEmpty()||hidden(c)||!checked.add(key(c)))continue;if(++count>30||probes.getQueue().remainingCapacity()<1){checked.remove(key(c));break;}
            try{probes.execute(()->{if(a.destroyed||!online())return;boolean gone=true;for(M3u.Stream s:c.streams){if(!definitelyGone(s)){gone=false;break;}}if(gone&&online()){fail(c);a.ui.post(()->{if(!a.destroyed){a.renderChannels();if(a.lounge!=null)a.lounge.changed();}});}});}catch(RejectedExecutionException ignored){checked.remove(key(c));break;}
        }
    }
    void close(){probes.shutdownNow();}
}
