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
    private final Map<String,Long> blocked=new ConcurrentHashMap<>();
    private final Set<String> suspectPages=new HashSet<>();
    private final Set<String> requested=new HashSet<>();
    private final Map<String,Long> contactedNow=new ConcurrentHashMap<>();
    final Set<String> manifests=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
    private final Set<String> tested=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
    int checked(){return tested.size();}
    int found(){return manifests.size();}
    Availability(MainActivity a){this.a=a;prefs=a.getSharedPreferences("live-health-v3",Context.MODE_PRIVATE);
        long now=System.currentTimeMillis();
        for(Map.Entry<String,?> e:prefs.getAll().entrySet()){
            if(e.getKey().startsWith("bad:")&&e.getValue() instanceof Long&&(Long)e.getValue()>now){
                long until=(Long)e.getValue();
                blocked.put(e.getKey().substring(4),until);nextExpiry=Math.min(nextExpiry,until);
            }
        }
    }
    String streamKey(M3u.Stream stream){String id=keys.get(stream);if(id==null){id=Unified.uuid(stream.url+"|"+new TreeMap<>(stream.headers));keys.put(stream,id);}return id;}
    String key(M3u.Channel c){for(M3u.Stream stream:c.streams)streamKey(stream);return Unified.liveKey(c);}
    long lastGood(M3u.Stream stream){return prefs.getLong("ok:"+streamKey(stream),0);}
    boolean knownHls(M3u.Stream stream){return System.currentTimeMillis()-prefs.getLong("hls:"+streamKey(stream),0)<HealthPolicy.GOOD;}
    void rememberHls(M3u.Stream stream){prefs.edit().putLong("hls:"+streamKey(stream),System.currentTimeMillis()).apply();}
    long contacted(M3u.Stream stream){String id=streamKey(stream);Long t=contactedNow.get(id);return t==null?prefs.getLong("http:"+id,0):t;}
    boolean bad(M3u.Stream stream){if(blocked.isEmpty())return false;Long until=blocked.get(streamKey(stream));return until!=null&&until>System.currentTimeMillis();}
    boolean hidden(M3u.Channel c){if(c.streams.isEmpty())return true;for(M3u.Stream stream:c.streams)if(!bad(stream))return false;return true;}
    boolean hasManifest(M3u.Channel c){for(M3u.Stream s:c.streams)if(!bad(s)&&manifests.contains(streamKey(s)))return true;return false;}
    boolean proven(M3u.Channel c){long now=System.currentTimeMillis();for(M3u.Stream stream:c.streams){long t=lastGood(stream);if(!bad(stream)&&t>0&&now-t<HealthPolicy.GOOD)return true;}return false;}
    int usable(M3u.Channel c){int n=0;for(M3u.Stream s:c.streams)if(!bad(s))n++;return n;}
    String state(M3u.Channel c){if(hidden(c))return "Suspenso";if(proven(c))return "Vídeo confirmado";for(M3u.Stream s:c.streams)if(!bad(s)&&manifests.contains(streamKey(s)))return "Lista de vídeo válida";long now=System.currentTimeMillis();for(M3u.Stream s:c.streams)if(!bad(s)&&contacted(s)>0&&now-contacted(s)<HealthPolicy.HEAD_FRESH)return "Servidor respondeu";return "A verificar";}
    String failureReason(M3u.Channel c){for(M3u.Stream s:c.streams)if(bad(s)){String reason=prefs.getString("reason:"+streamKey(s),"");if(!reason.isEmpty())return reason;}return "Sem alternativa disponível";}
    List<M3u.Stream> candidates(M3u.Channel channel){
        List<M3u.Stream> result=new ArrayList<>();for(M3u.Stream stream:channel.streams)if(!bad(stream))result.add(stream);
        long now=System.currentTimeMillis();
        // Order by evidence, then list preference. Rotate servers within a tier before
        // trying another rendition from the same potentially unavailable server.
        Map<M3u.Stream,Integer> tiers=new IdentityHashMap<>();
        Map<M3u.Stream,Long> dates=new IdentityHashMap<>();
        for(M3u.Stream s:result){
            long good=lastGood(s);dates.put(s,good);
            int rank=HealthPolicy.rank(now,good,contacted(s),s.url);
            tiers.put(s,rank==0?0:manifests.contains(streamKey(s))?1:ChannelPolicy.sampled(s)?2:rank+2);
        }
        result.sort((x,y)->{
            int t=Integer.compare(tiers.get(x),tiers.get(y));if(t!=0)return t;
            if(tiers.get(x)==0){int r=Long.compare(dates.get(y),dates.get(x));if(r!=0)return r;}
            return Integer.compare(x.preference,y.preference);
        });
        if(result.size()<3)return result;
        List<M3u.Stream> ordered=new ArrayList<>(),later=new ArrayList<>();
        Set<String> hosts=new HashSet<>();int tier=-1;
        for(M3u.Stream s:result){
            if(tiers.get(s)!=tier){ordered.addAll(later);later.clear();hosts.clear();tier=tiers.get(s);}
            String host;try{host=java.net.URI.create(s.url).getHost();}catch(Exception e){host=s.url;}
            (hosts.add(host)?ordered:later).add(s);
        }
        ordered.addAll(later);return ordered;
    }
    boolean online(){
        try{ConnectivityManager cm=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);Network n=cm.getActiveNetwork();NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);return cap!=null&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception ignored){return false;}
    }
    void fail(M3u.Stream stream, boolean definite){fail(stream,definite,"Falha de reprodução");}
    synchronized void fail(M3u.Stream stream,boolean definite,String reason){
        if(!definite&&!online())return;String id=streamKey(stream);int count=Math.min(7,prefs.getInt("fail:"+id,0)+1);long until=System.currentTimeMillis()+HealthPolicy.quarantine(count,definite);
        blocked.put(id,until);contactedNow.remove(id);manifests.remove(id);
        nextExpiry=Math.min(nextExpiry,until);
        prefs.edit().putInt("fail:"+id,count).putLong("bad:"+id,until).putString("reason:"+id,reason).remove("ok:"+id).remove("http:"+id).apply();
    }
    synchronized void worked(M3u.Stream stream){String id=streamKey(stream);blocked.remove(id);prefs.edit().remove("bad:"+id).remove("fail:"+id).remove("reason:"+id).putLong("ok:"+id,System.currentTimeMillis()).apply();}
    // Updating lists does not forget previously confirmed working sources.
    void clear(){nextProbe.clear();suspectPages.clear();favoriteCursor=otherCursor=0;}
    synchronized void retry(M3u.Channel c){SharedPreferences.Editor e=prefs.edit();for(M3u.Stream s:c.streams){String id=streamKey(s);e.remove("bad:"+id).remove("fail:"+id).remove("reason:"+id);nextProbe.remove(id);blocked.remove(id);suspectPages.remove(id);}e.apply();}
    synchronized boolean tick(){
        long now=System.currentTimeMillis();if(now<nextExpiry)return false;nextExpiry=Long.MAX_VALUE;
        for(Map.Entry<String,Long> entry:blocked.entrySet()){
            long t=entry.getValue();if(t>now)nextExpiry=Math.min(nextExpiry,t);
            else blocked.remove(entry.getKey(),t);
        }
        return true;
    }
    // HTTP GET reads at most 4096 bytes of an advertised playlist, never a child
    // segment. For direct streams use HEAD; verify 404/410 with GET before hiding.
    private int check(M3u.Stream s,boolean get) throws java.io.IOException {
        HttpURLConnection h=Catalog.connect(s.url);
        try{
            h.setInstanceFollowRedirects(false);h.setRequestMethod(get?"GET":"HEAD");
            h.setConnectTimeout(2400);h.setReadTimeout(2600);
            h.setRequestProperty("Accept-Encoding","identity");
            for(Map.Entry<String,String> e:s.headers.entrySet())h.setRequestProperty(e.getKey(),e.getValue());
            int code=h.getResponseCode();
            if(!get||code<200||code>=300)return code;
            try(java.io.InputStream in=h.getInputStream()){
                byte[] b=new byte[4096];int n=0;
                long end=android.os.SystemClock.elapsedRealtime()+2000;
                while(n<b.length&&android.os.SystemClock.elapsedRealtime()<end){
                    int count=in.read(b,n,b.length-n);if(count<=0)break;n+=count;
                    if(n>=1024)break;
                }
                int kind=HealthPolicy.prefix(code,new String(b,0,n,java.nio.charset.StandardCharsets.UTF_8));
                return kind==HealthPolicy.HLS?-1:kind==HealthPolicy.PAGE?-2:kind==HealthPolicy.UNKNOWN?0:code;
            }
        }finally{h.disconnect();}
    }
    private void probe(M3u.Stream s,String id,long started){
        int result=0;
        try{
            if(a.destroyed||a.background||!online())return;
            String path=java.net.URI.create(s.url).getPath().toLowerCase(Locale.ROOT);
            boolean get=path.endsWith(".m3u8")||path.endsWith(".m3u")||path.endsWith(".txt");
            result=check(s,get);
            if(!get&&HealthPolicy.classifyHead(result)==HealthPolicy.ABSENT)result=check(s,true);
        }catch(Exception ignored){}finally{
            final int code=result;
            a.ui.post(()->{
                requested.remove(id);if(a.destroyed||a.background)return;
                tested.add(id);
                if(bad(s)||lastGood(s)>=started||s==a.activeCandidate&&a.playing)return;
                if(code==-2&&!suspectPages.add(id)){fail(s,true,"A fonte devolveu uma página web");a.healthChanged();}
                else if(code==-2)nextProbe.put(id,System.currentTimeMillis()+HealthPolicy.MIN);
                else if(HealthPolicy.classifyHead(code)==HealthPolicy.ABSENT){
                    fail(s,true,HealthPolicy.message(code,""));a.healthChanged();
                }else if(code==-1||HealthPolicy.classifyHead(code)==HealthPolicy.REACHABLE){
                    suspectPages.remove(id);contactedNow.put(id,System.currentTimeMillis());
                    if(code==-1)manifests.add(id);
                }
            });
        }
    }
    private boolean enqueue(M3u.Stream s,long now){
        if(!s.url.startsWith("https://")&&!s.url.startsWith("http://")||bad(s)||s==a.activeCandidate&&a.playing)return false;
        String id=streamKey(s);
        if(nextProbe.getOrDefault(id,0L)>now||now-lastGood(s)<HealthPolicy.HOUR||now-contacted(s)<HealthPolicy.HEAD_FRESH)return false;
        if(probes.getQueue().remainingCapacity()<1||!requested.add(id))return false;
        nextProbe.put(id,now+15*HealthPolicy.MIN);
        try{probes.execute(()->probe(s,id,now));return true;}
        catch(RejectedExecutionException e){requested.remove(id);nextProbe.remove(id);return false;}
    }
    // One source per channel per pass, independent cursors: 4 favorites + 2 remaining
    // per cycle. No permanent starvation by a popular channel with 30 alternatives.
    int round(List<M3u.Channel> list,int cursor,int max,long now){
        if(list.isEmpty())return 0;int checked=0,visited=0,index=Math.floorMod(cursor,list.size());
        while(visited<Math.min(list.size(),80)&&checked<max&&probes.getQueue().remainingCapacity()>1){M3u.Channel c=list.get(index);for(M3u.Stream s:c.streams)if(enqueue(s,now)){checked++;break;}index=(index+1)%list.size();visited++;}
        return index;
    }
    void scan(List<M3u.Channel> live){
        if(!online()||a.background||probes.isShutdown()||probes.getQueue().remainingCapacity()<4)return;
        long now=System.currentTimeMillis();List<M3u.Channel> fav=new ArrayList<>(),other=new ArrayList<>();
        if(!a.visible.isEmpty()&&a.section.equals("channels")){
            int start=Math.max(0,a.rows.getFirstVisiblePosition()),end=Math.min(a.visible.size(),start+10);
            if(start<end)round(a.visible.subList(start,end),0,2,now);
        }
        for(M3u.Channel item:live)(a.isFavorite(item)?fav:other).add(item);
        favoriteCursor=round(fav,favoriteCursor,4,now);otherCursor=round(other,otherCursor,2,now);
        if(nextProbe.size()>40000)nextProbe.entrySet().removeIf(e->e.getValue()<now);
    }
    void close(){probes.shutdownNow();}
}
