package com.acabo.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.HttpURLConnection;
import java.util.*;
import java.util.concurrent.*;

// Source-level health. Never confuse a server's HEAD reply with a decoded video frame.
final class Availability {
    final MainActivity a;
    final SharedPreferences prefs;
    private final ThreadPoolExecutor probes=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<>(12));
    private final Map<String,Long> nextProbe=new HashMap<>(); // UI only
    private final Map<M3u.Stream,String> keys=Collections.synchronizedMap(new WeakHashMap<>());
    private volatile long nextExpiry=Long.MAX_VALUE;
    private int favoriteCursor,otherCursor;
    Availability(MainActivity a){this.a=a;prefs=a.getSharedPreferences("live-health-v3",Context.MODE_PRIVATE);}
    String streamKey(M3u.Stream stream){String id=keys.get(stream);if(id==null){id=Unified.uuid(stream.url+"|"+new TreeMap<>(stream.headers));keys.put(stream,id);}return id;}
    String key(M3u.Channel c){for(M3u.Stream stream:c.streams)streamKey(stream);return Unified.liveKey(c);}
    long lastGood(M3u.Stream stream){return prefs.getLong("ok:"+streamKey(stream),0);}
    boolean knownHls(M3u.Stream stream){return System.currentTimeMillis()-prefs.getLong("hls:"+streamKey(stream),0)<HealthPolicy.GOOD;}
    void rememberHls(M3u.Stream stream){prefs.edit().putLong("hls:"+streamKey(stream),System.currentTimeMillis()).apply();}
    long contacted(M3u.Stream stream){return prefs.getLong("http:"+streamKey(stream),0);}
    boolean bad(M3u.Stream stream){long until=prefs.getLong("bad:"+streamKey(stream),0);long now=System.currentTimeMillis();if(until>now){nextExpiry=Math.min(nextExpiry,until);return true;}return false;}
    boolean hidden(M3u.Channel c){if(c.streams.isEmpty())return true;for(M3u.Stream stream:c.streams)if(!bad(stream))return false;return true;}
    boolean proven(M3u.Channel c){long now=System.currentTimeMillis();for(M3u.Stream stream:c.streams){long t=lastGood(stream);if(!bad(stream)&&t>0&&now-t<HealthPolicy.GOOD)return true;}return false;}
    int usable(M3u.Channel c){int n=0;for(M3u.Stream s:c.streams)if(!bad(s))n++;return n;}
    String state(M3u.Channel c){if(hidden(c))return "Suspenso";if(proven(c))return "Vídeo confirmado";long now=System.currentTimeMillis();for(M3u.Stream s:c.streams)if(!bad(s)&&contacted(s)>0&&now-contacted(s)<HealthPolicy.HEAD_FRESH)return "Servidor respondeu";return "A verificar";}
    String failureReason(M3u.Channel c){for(M3u.Stream s:c.streams)if(bad(s)){String reason=prefs.getString("reason:"+streamKey(s),"");if(!reason.isEmpty())return reason;}return "Sem alternativa disponível";}
    List<M3u.Stream> candidates(M3u.Channel channel){
        List<M3u.Stream> result=new ArrayList<>();for(M3u.Stream stream:channel.streams)if(!bad(stream))result.add(stream);
        long now=System.currentTimeMillis();
        result.sort((x,y)->{int r=Boolean.compare(now-lastGood(x)>=HealthPolicy.GOOD,now-lastGood(y)>=HealthPolicy.GOOD);if(r!=0)return r;int recent=Long.compare(lastGood(y),lastGood(x));if(recent!=0&&Math.max(lastGood(x),lastGood(y))>now-HealthPolicy.GOOD)return recent;int pref=Integer.compare(x.preference,y.preference);return pref!=0?pref:Integer.compare(HealthPolicy.rank(now,lastGood(x),contacted(x),x.url),HealthPolicy.rank(now,lastGood(y),contacted(y),y.url));});return result;
    }
    boolean online(){
        try{ConnectivityManager cm=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);return cap!=null&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception ignored){return false;}
    }
    void fail(M3u.Stream stream, boolean definite){fail(stream,definite,"Falha de reprodução");}
    synchronized void fail(M3u.Stream stream,boolean definite,String reason){
        if(!definite&&!online())return;String id=streamKey(stream);int count=Math.min(7,prefs.getInt("fail:"+id,0)+1);long until=System.currentTimeMillis()+HealthPolicy.quarantine(count,definite);
        nextExpiry=Math.min(nextExpiry,until);
        prefs.edit().putInt("fail:"+id,count).putLong("bad:"+id,until).putString("reason:"+id,reason).remove("ok:"+id).remove("http:"+id).apply();
    }
    synchronized void worked(M3u.Stream stream){String id=streamKey(stream);prefs.edit().remove("bad:"+id).remove("fail:"+id).remove("reason:"+id).putLong("ok:"+id,System.currentTimeMillis()).apply();}
    // Updating lists does not forget previously confirmed working sources.
    void clear(){nextProbe.clear();favoriteCursor=otherCursor=0;}
    void retry(M3u.Channel c){SharedPreferences.Editor e=prefs.edit();for(M3u.Stream s:c.streams){String id=streamKey(s);e.remove("bad:"+id).remove("fail:"+id).remove("reason:"+id);nextProbe.remove(id);}e.apply();}
    boolean tick(){if(System.currentTimeMillis()<nextExpiry)return false;nextExpiry=Long.MAX_VALUE;return true;}
    int head(M3u.Stream stream){
        // Only header requests for existing user-configured HTTP sources; no broadcast body.
        if(!stream.url.startsWith("https://")&&!stream.url.startsWith("http://"))return 0;
        HttpURLConnection h=null;
        try{h=Catalog.connect(stream.url);h.setInstanceFollowRedirects(false);h.setRequestMethod("HEAD");h.setConnectTimeout(1800);h.setReadTimeout(2300);for(Map.Entry<String,String> e:stream.headers.entrySet())h.setRequestProperty(e.getKey(),e.getValue());return h.getResponseCode();}catch(Exception ignored){return 0;}finally{if(h!=null)h.disconnect();}
    }
    private boolean enqueue(M3u.Stream s,long now){
        if(bad(s)||now-lastGood(s)<HealthPolicy.HOUR)return false;
        String id=streamKey(s);if(nextProbe.getOrDefault(id,0L)>now||now-contacted(s)<HealthPolicy.HEAD_FRESH)return false;
        if(probes.getQueue().remainingCapacity()<1)return false;
        nextProbe.put(id,now+15*HealthPolicy.MIN);
        try{probes.execute(()->{if(a.destroyed||a.background||!online())return;int code=head(s);int kind=HealthPolicy.classifyHead(code);
            if(kind==HealthPolicy.ABSENT&&System.currentTimeMillis()-lastGood(s)>HealthPolicy.HOUR){fail(s,true,HealthPolicy.message(code,""));a.ui.post(()->{if(!a.destroyed)a.healthChanged();});}
            else if(kind==HealthPolicy.REACHABLE&&!bad(s)){prefs.edit().putLong("http:"+id,System.currentTimeMillis()).apply();}
        });return true;}catch(RejectedExecutionException e){nextProbe.remove(id);return false;}
    }
    // One source per channel per pass, independent cursors: 4 favorites + 2 remaining
    // per cycle. No permanent starvation by a popular channel with 30 alternatives.
    int round(List<M3u.Channel> list,int cursor,int max,long now){
        if(list.isEmpty())return 0;int checked=0,visited=0,index=Math.floorMod(cursor,list.size());
        while(visited<list.size()&&checked<max&&probes.getQueue().remainingCapacity()>1){M3u.Channel c=list.get(index);for(M3u.Stream s:c.streams)if(enqueue(s,now)){checked++;break;}index=(index+1)%list.size();visited++;}
        return index;
    }
    void scan(List<M3u.Channel> live){
        if(!online()||a.background||probes.isShutdown()||probes.getQueue().remainingCapacity()<4)return;
        long now=System.currentTimeMillis();List<M3u.Channel> fav=new ArrayList<>(),other=new ArrayList<>();
        for(M3u.Channel item:live)(a.isFavorite(item)?fav:other).add(item);
        favoriteCursor=round(fav,favoriteCursor,4,now);otherCursor=round(other,otherCursor,2,now);
        if(nextProbe.size()>40000)nextProbe.entrySet().removeIf(e->e.getValue()<now);
    }
    void close(){probes.shutdownNow();}
}
