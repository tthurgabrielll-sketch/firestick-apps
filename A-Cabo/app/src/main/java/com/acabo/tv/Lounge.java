package com.acabo.tv;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.recyclerview.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.net.*;
import static com.acabo.tv.MainActivity.*;

// Streaming lounge: independent source downloads, background deduplication, recycled native cards.
final class Lounge {
 final MainActivity a;
 final FrameLayout layer,pane;
 final FastIndex fastIndex,liveIndex;
 final File thumbnails;
 final Map<String,List<java.lang.ref.WeakReference<ImageView>>> loading=new HashMap<>();
 int writes;
 final Map<String,Long> imageFailure=new ConcurrentHashMap<>();
 final Set<Integer> staleSources=new HashSet<>(),unavailableSources=new HashSet<>();
 int navWidth;
 final LinearLayout shell,nav,feed;
 final ScrollView scroll;
 final ExecutorService jobs=Executors.newFixedThreadPool(2);
 final ScheduledExecutorService indexer=Executors.newSingleThreadScheduledExecutor();
 ScheduledFuture<?> mergeJob;
 boolean initialized,initializing,forcedAfterInit;
 long queuedAt;
 final ThreadPoolExecutor images=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new LinkedBlockingDeque<>(20),new ThreadPoolExecutor.AbortPolicy());
 final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<String,Bitmap>(Runtime.getRuntime().maxMemory()<170L*1024*1024?3584:6144){protected int sizeOf(String key,Bitmap b){return b.getByteCount()/1024+1;}};
 final Map<Integer,Unified.Source> sources=new HashMap<>(); // indexer only
 final Set<Integer> pending=new HashSet<>(),loaded=new HashSet<>();
 final Map<Integer,Long> freshUntil=new HashMap<>();
 final String[] tabs={"Início","Filmes","Séries","Ao vivo","Minha Lista","Buscar","Perfil","Animes","Doramas"};
 final int[] navOrder={3,0,1,2,7,8,4,5,6};
 final int[] order={17,1,16,22,3,2,21,5,6,18,19,10,4,7,15,20,0,13,14,8,9,11,12};
 final int[] vodOrder={13,14,8,9,11,12};
 volatile boolean vodRequested,vodStarted;
 volatile boolean vodIndexLoading;
 final Runnable releaseVodTask=this::releaseVodCatalog;
 final Map<Integer,Button> menu=new HashMap<>();
 volatile List<Item> items=Collections.emptyList();
 CatalogView indexView=new CatalogView(Collections.emptyList());
 final Map<String,Shelf> homeShelves=new LinkedHashMap<>();
 final Map<String,List<Item>> seriesIndex=new LinkedHashMap<>();
 int page=0,filter=0,failed=0; String query="",genre="Todos",sort="A–Z";
 Item featured,details;
 ImageView art;TextView title,sub,info,summary;Button save;
 LinearLayout results;
 RecyclerView gridView; Cards gridCards;
 Vod vod;
 volatile boolean stopped;
 static class Item{
   final int index; final M3u.Channel c;final String key,groupKey,facet,searchKey; final String displayName; final long stableId; final int kind; final Set<String> legacy;
   Item(Unified.Entry e){this(e.index,e.kind,e.channel,e.key,e.groupKey,e.facet,e.legacy);}
   Item(int i,int k,M3u.Channel ch,String id,String group,String f,Set<String> aliases){index=i;kind=k;c=ch;key=id;groupKey=group;facet=f;legacy=aliases;displayName=kind==Unified.SERIES?Unified.seriesTitle(c):c.name;stableId=java.util.UUID.fromString(id.substring(2)).getMostSignificantBits();searchKey=Unified.norm(c.name+" "+c.group+" "+facet);}
   int kind(){return kind;}
   String series(){return Unified.seriesTitle(c);}
   String label(){return displayName;}
 }
 Lounge(MainActivity m){
    a=m;fastIndex=new FastIndex(a.getCacheDir());liveIndex=new FastIndex(a.getCacheDir(),"live-v26.bin.gz");thumbnails=new File(a.getCacheDir(),"thumb-v22");layer=new FrameLayout(a);layer.setBackgroundColor(BG);shell=a.linear(0);layer.addView(shell,-1,-1);
    nav=a.linear(1);nav.setPadding(d(a.compact()?6:10),d(12),d(a.compact()?6:10),d(10));nav.setBackgroundColor(0xff0c151e);
    int screen=a.getResources().getConfiguration().screenWidthDp;navWidth=screen>=1000?182:screen>=760?153:120;
    shell.addView(nav,new LinearLayout.LayoutParams(d(navWidth),-1));
    TextView mark=a.text("A CABO",a.compact()?20:26,WHITE);mark.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));mark.setPadding(d(a.compact()?3:8),0,0,0);mark.setLetterSpacing(0.06f);mark.setTextSize(a.compact()?17:23);mark.setCompoundDrawablesWithIntrinsicBounds(new TvIcon(3,ACCENT,d(a.compact()?18:24)),null,null,null);mark.setCompoundDrawablePadding(d(5));mark.setSingleLine();nav.addView(mark,-1,d(a.compact()?42:52));
    View rule=new View(a);rule.setBackgroundColor(ACCENT);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(d(34),d(3));rp.setMargins(d(11),0,0,d(11));nav.addView(rule,rp);
    for(int i:navOrder){Button b=a.button(tabs[i],()->go(i));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);b.setPadding(d(a.compact()?6:10),0,d(5),0);b.setSingleLine();b.setTextSize(a.compact()?13:16);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setCompoundDrawablePadding(d(a.compact()?6:10));b.setCompoundDrawablesWithIntrinsicBounds(new TvIcon(i,WHITE,d(a.compact()?17:21)),null,null,null);b.setId(View.generateViewId());menu.put(i,b);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,0,1);p.setMargins(0,d(2),0,d(2));nav.addView(b,p);}
    pane=new FrameLayout(a);shell.addView(pane,new LinearLayout.LayoutParams(0,-1,1));
    a.root.removeView(a.home);pane.addView(a.home,new FrameLayout.LayoutParams(-1,-1));
    scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);feed=a.linear(1);feed.setPadding(d(a.compact()?12:24),d(a.compact()?11:20),d(a.compact()?12:24),d(14));scroll.addView(feed);pane.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
    a.root.addView(layer,-1,-1);live(!a.getIntent().getBooleanExtra("live",false));
 }
 int d(int v){return a.dp(v);}
 void stop(){stopped=true;a.ui.removeCallbacks(refreshTask);a.ui.removeCallbacks(queryRefresh);a.ui.removeCallbacks(releaseVodTask);images.shutdownNow();jobs.shutdownNow();indexer.shutdownNow();if(vod!=null)vod.close();}
 void highlight(int page){for(Map.Entry<Integer,Button> b:menu.entrySet()){boolean active=b.getKey()==page;Button btn=b.getValue();int fg=active?ACCENT:WHITE;btn.setTextColor(fg);btn.setTypeface(Typeface.create("sans-serif-medium",active?Typeface.BOLD:Typeface.NORMAL));btn.setBackground(a.focusBackground(active?0xff163b37:0xff0c151e));btn.setCompoundDrawablesWithIntrinsicBounds(new TvIcon(b.getKey(),fg,d(a.compact()?17:21)),null,null,null);}}
 void live(){live(true);}
 void live(boolean auto){scroll.setVisibility(View.GONE);feed.removeAllViews();homeShelves.clear();gridView=null;gridCards=null;results=null;art=null;title=null;sub=null;info=null;summary=null;save=null;featured=null;details=null;a.home.setVisibility(View.VISIBLE);page=3;highlight(3);a.ui.removeCallbacks(releaseVodTask);a.ui.postDelayed(releaseVodTask,30000);if(!a.getIntent().getBooleanExtra("live",false)){a.showUnifiedLive();if(auto)a.requestAutoTune();refreshSources(false);}a.rows.setNextFocusLeftId(menu.get(3).getId());menu.get(3).setNextFocusRightId(a.rows.getId());a.rows.requestFocus();}
 void show(){go(0);}
 boolean visible(){return scroll.getVisibility()==View.VISIBLE;}
 void go(int n){
    if(n==3){live();return;}
    if(n==6){new AlertDialog.Builder(a).setTitle("Perfil").setItems(new String[]{"Central de atualizações","Diagnóstico de canais","Atualizar catálogo e canais","Fontes e listas","Limpar progresso","Qualidade de vídeo"},(x,i)->{
      if(i==0)a.central();else if(i==1)a.diagnostic();else if(i==2){a.availability.clear();refreshSources(true);Toast.makeText(a,"Atualizando as fontes…",0).show();}
      else if(i==3){if(a.playing)a.closePlayer();a.cancelAutoTune();scroll.setVisibility(View.GONE);a.home.setVisibility(View.VISIBLE);a.section="lists";a.family="Todas";a.search.setText("");a.renderFamilies();a.renderPaths();a.fetchPaths(false);}
      else if(i==5)a.qualityDialog();else new AlertDialog.Builder(a).setMessage("Apagar o progresso salvo neste aparelho?").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(v,w)->{for(String k:a.settings.getAll().keySet())if(k.startsWith("pos:")||k.startsWith("dur:")||k.startsWith("at:"))a.settings.edit().remove(k).apply();go(page);}).show();
    }).show();return;}
    if(a.playing)a.closePlayer();a.cancelAutoTune();a.home.setVisibility(View.GONE);scroll.setVisibility(View.VISIBLE);page=n;a.ui.removeCallbacks(releaseVodTask);requestVodCatalog();details=null;featured=null;genre="Todos";gridView=null;gridCards=null;homeShelves.clear();feed.removeAllViews();scroll.scrollTo(0,0);
    highlight(page);
    menu.get(n).requestFocus();
    if(n==0)hero();
    else {
      LinearLayout top=a.linear(0);top.setGravity(Gravity.CENTER_VERTICAL);feed.addView(top,-1,d(54));
      TextView pageTitle=a.text(tabs[n],29,WHITE);pageTitle.setTypeface(null,1);top.addView(pageTitle,new LinearLayout.LayoutParams(0,-1,1));
      if(n==1||n==2||n==7||n==8){Button categories=a.button("Gêneros",()->genrePicker());top.addView(categories,-2,d(40));Button sortBy=a.button("A–Z / recentes",()->{sort=sort.equals("A–Z")?"Recentes":"A–Z";refresh();});top.addView(sortBy,-2,d(40));}
      if(n==5){
        EditText e=new EditText(a);e.setSingleLine();e.setHint("Buscar título, gênero ou canal");e.setText(query);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(19);e.setBackground(a.focusBackground(PANEL));e.setPadding(d(12),0,d(12),0);feed.addView(e,-1,d(48));
        LinearLayout f=a.linear(0);feed.addView(f,-1,d(44));String[] labels={"Tudo","Ao vivo","Filmes","Séries","Animes","Doramas"};for(int j=0;j<labels.length;j++){int z=j;Button b=a.button(labels[j],()->{filter=z;refresh();});b.setTextSize(13);f.addView(b,new LinearLayout.LayoutParams(0,-1,1));}
        e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int x,int y,int z){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int x,int y,int z){query=Unified.norm(s.toString());a.ui.removeCallbacks(queryRefresh);a.ui.postDelayed(queryRefresh,170);}});
      }
    }
    summary=a.text("",14,MUTED);feed.addView(summary,-1,d(31));
    results=a.linear(1);feed.addView(results);
    refresh();refreshSources(false);
 }
 void refreshSources(boolean force){
    if(stopped)return;
    if(!initialized){if(force)forcedAfterInit=true;if(!initializing){initializing=true;indexer.execute(this::preload);}return;}
    if(force){loaded.clear();freshUntil.clear();failed=0;staleSources.clear();unavailableSources.clear();}
    for(int i:order)if(i<Catalog.PICKS.length&&(vodStarted||Catalog.kind(Catalog.PICKS[i])==0))fetch(i,force);
 }
 void applyCentralRevision(){
    if(stopped)return;indexer.execute(()->{for(int n:order){if(stopped)break;String path=Catalog.PICKS[n];boolean liveOnly=!vodStarted;if(liveOnly&&Catalog.kind(path)!=0)continue;try{
       List<M3u.Channel> cached=a.catalog.cached(path,liveOnly);if(cached.isEmpty())continue;a.hub.apply(path,cached);sources.put(n,new Unified.Source(n,Catalog.kind(path),cached));
    }catch(Exception ignored){}}
    if(!stopped&&!sources.isEmpty())publish(buildIndex(),true);});
 }
 void preload(){
    for(String file:new String[]{"live-v25.bin.gz","unified-v25.bin.gz","live-v22.bin.gz","unified-v22.bin.gz","live-v23.bin.gz","unified-v23.bin.gz","live-v24.bin.gz","unified-v24.bin.gz"})new File(a.getCacheDir(),file).delete();
    List<Item> first=liveIndex.read();
    if(!first.isEmpty()){
        android.util.Log.i("ACabo","Fast index restored "+first.size());
        // Merged streams cannot be reassigned to the first contributing list.
        // Display the snapshot, then rebuild exclusively from the individual lists.
        publish(first,false);
    }
    // Load only linear television at launch. Films/episodes are indexed when their tab is entered.
    Set<Integer> fresh=new HashSet<>();boolean early=false;
    for(int i:order){if(stopped)break;if(Catalog.kind(Catalog.PICKS[i])!=0)continue;try{
      String p=Catalog.PICKS[i];List<M3u.Channel> cached=a.catalog.cached(p,true);if(cached.isEmpty())continue;a.hub.apply(p,cached);sources.put(i,new Unified.Source(i,Catalog.kind(p),cached));if(a.catalog.fresh(p))fresh.add(i);
      if(first.isEmpty()&&!early&&(i==17||i==1||i==16)){List<Item> provisional=buildIndex();if(provisional.stream().anyMatch(x->x.kind()==0&&x.c.name.equals("Globo SP"))){publish(provisional,false);early=true;}}
    }catch(Exception ignored){}}
    if(!sources.isEmpty()){List<Item> merged=buildIndex();publish(merged,true);}
    a.ui.post(()->{if(stopped||a.destroyed)return;initialized=true;initializing=false;for(int i:fresh){loaded.add(i);freshUntil.put(i,a.catalog.updated(Catalog.PICKS[i])+Catalog.TTL);}boolean force=forcedAfterInit;forcedAfterInit=false;refreshSources(force);if(vodRequested)requestVodCatalog();changed();});
 }
 void requestVodCatalog(){
   vodRequested=true;if(stopped||!initialized||vodStarted||vodIndexLoading)return;
   vodIndexLoading=true;vodStarted=true;
   indexer.execute(()->{
     List<Item> restored=fastIndex.read();
     if(!restored.isEmpty()){
       Map<Integer,List<M3u.Channel>> backup=new HashMap<>();List<Item> combined=new ArrayList<>();
       for(Item it:items)if(it.kind()==0)combined.add(it);
       for(Item it:restored)if(it.kind()!=0){combined.add(it);if(Catalog.kind(Catalog.PICKS[it.index])!=0)backup.computeIfAbsent(it.index,k->new ArrayList<>()).add(it.c);}
       for(Map.Entry<Integer,List<M3u.Channel>> e:backup.entrySet())sources.put(e.getKey(),new Unified.Source(e.getKey(),Catalog.kind(Catalog.PICKS[e.getKey()]),e.getValue()));
       if(!combined.isEmpty())publish(combined,false);
     }
     a.ui.post(()->{if(stopped||a.destroyed)return;vodStarted=true;vodIndexLoading=false;for(int n:vodOrder)fetch(n,false);changed();});
     // Mixed live/VOD M3Us were parsed in live-only mode at startup. Recover their media entries now.
     indexer.schedule(()->{for(int n:order){if(stopped||!vodStarted)break;String path=Catalog.PICKS[n];if(Catalog.kind(path)!=0)continue;try{
       List<M3u.Channel> full=a.catalog.cached(path,false);if(full.isEmpty())continue;a.hub.apply(path,full);sources.put(n,new Unified.Source(n,0,full));
     }catch(Exception ignored){}}
     if(!stopped&&vodStarted&&!sources.isEmpty())publish(buildIndex(),true);},5,TimeUnit.SECONDS);
   });
 }
 void releaseVodCatalog(){
   if(stopped||page!=3||!vodStarted||vodIndexLoading)return;
   for(int n:vodOrder)if(pending.contains(n)){a.ui.postDelayed(releaseVodTask,15000);return;}
   vodStarted=false;vodRequested=false;
   List<Item> onlyLive=new ArrayList<>();for(Item i:items)if(i.kind()==0)onlyLive.add(i);
   items=onlyLive;indexView=new CatalogView(onlyLive);seriesIndex.clear();
   for(int n:vodOrder){loaded.remove(n);freshUntil.remove(n);}
   indexer.execute(()->{if(!vodStarted){for(int n:vodOrder)sources.remove(n);for(Unified.Source src:sources.values())if(src.hint==0)src.channels.removeIf(c->Unified.kind(c,0)!=Unified.LIVE);}});
   android.util.Log.i("ACabo","VOD index released while watching live");
 }
 void trimMemory(boolean severe){
   cache.evictAll();imageFailure.clear();if(severe){images.getQueue().clear();synchronized(loading){loading.clear();}}
   // No bitmap work or offscreen VOD shelves should compete with a decoder under pressure.
   if(page==3&&severe){feed.removeAllViews();homeShelves.clear();gridView=null;gridCards=null;art=null;featured=null;releaseVodCatalog();}
 }
 List<Item> buildIndex(){List<Unified.Source> sorted=new ArrayList<>();for(int n:order){Unified.Source x=sources.get(n);if(x!=null)sorted.add(x);}List<Item> merged=new ArrayList<>();for(Unified.Entry e:Unified.combine(sorted,vodStarted))merged.add(new Item(e));return merged;}
 void publish(List<Item> merged,boolean persist){
    if(stopped||merged.isEmpty())return;
    migrate(merged);CatalogView prepared=new CatalogView(merged);Map<String,List<Item>> mergedSeries=new LinkedHashMap<>();List<M3u.Channel> live=new ArrayList<>();
    List<Item> liveItems=new ArrayList<>();for(Item it:merged){if(it.kind()==Unified.SERIES)mergedSeries.computeIfAbsent(it.groupKey,k->new ArrayList<>()).add(it);if(it.kind()==0){a.availability.key(it.c);a.channelKey(it.c);a.autoFavorite(it.c);a.searchKey(it.c);live.add(it.c);liveItems.add(it);}}
    a.ui.post(()->{if(a.destroyed||stopped||!vodStarted&&merged.size()!=live.size())return;items=merged;indexView=prepared;seriesIndex.clear();seriesIndex.putAll(mergedSeries);a.updateUnifiedLive(live);changed();});
    if(persist){liveIndex.write(liveItems);if(vodStarted&&!vodIndexLoading)fastIndex.write(merged);}
 }
 void fetch(int i,boolean force){
    if(stopped||!force&&freshUntil.getOrDefault(i,0L)>System.currentTimeMillis()||!pending.add(i))return;
    jobs.execute(()->{
      List<M3u.Channel> channels=null;boolean stale=false;try{String p=Catalog.PICKS[i];boolean liveOnly=!vodStarted&&Catalog.kind(p)==0;Catalog.Result result=a.fixtureMode()?new Catalog.Result(a.catalog.cached(p,liveOnly),false):a.catalog.load(p,force,liveOnly);channels=result.channels;stale=result.stale;a.hub.apply(p,channels);}catch(Exception ignored){}
      final List<M3u.Channel> got=channels;final boolean isStale=stale;if(stopped)return;
      indexer.execute(()->{
        if(got!=null)sources.put(i,new Unified.Source(i,Catalog.kind(Catalog.PICKS[i]),got));
        a.ui.post(()->{if(a.destroyed||stopped)return;pending.remove(i);loaded.add(i);freshUntil.put(i,System.currentTimeMillis()+(got==null||isStale?10*60*1000L:Catalog.TTL));if(got==null){unavailableSources.add(i);staleSources.remove(i);}else{unavailableSources.remove(i);if(isStale)staleSources.add(i);else staleSources.remove(i);}failed=unavailableSources.size();changed();});
        // Merge bursts, not once per source; first usable live result gets priority.
        if(got!=null){
            boolean cold=items.isEmpty();long now=android.os.SystemClock.elapsedRealtime();
            if(mergeJob==null||mergeJob.isDone())queuedAt=now;
            else if(cold||now-queuedAt>2800)return;
            else mergeJob.cancel(false);
            mergeJob=indexer.schedule(()->{if(!stopped)publish(buildIndex(),true);},cold?90:vodStarted?1000:700,TimeUnit.MILLISECONDS);
        }
      });
    });
 }
 List<M3u.Channel> liveChannels(){List<M3u.Channel> ch=new ArrayList<>();for(Item i:items)if(i.kind()==0)ch.add(i.c);return ch;}
 void migrate(List<Item> list){
    Map<java.lang.String,?> old=a.settings.getAll();
    boolean hasOld=false;for(String key:old.keySet())if((key.startsWith("fav:")||key.startsWith("pos:"))&&!key.startsWith("fav:u.")&&!key.startsWith("pos:u.")){hasOld=true;break;}
    if(!hasOld)return;
    android.content.SharedPreferences.Editor ed=a.settings.edit();boolean dirty=false;
    for(Item i:list){
      for(String alias:i.legacy){
        if(Boolean.TRUE.equals(old.get("fav:"+alias))&&!old.containsKey("fav:"+i.key)){ed.putBoolean("fav:"+i.key,true);dirty=true;}
        if(!old.containsKey("pos:"+i.key)&&old.get("pos:"+alias) instanceof Long){ed.putLong("pos:"+i.key,(Long)old.get("pos:"+alias));Object dur=old.get("dur:"+alias),at=old.get("at:"+alias);if(dur instanceof Long)ed.putLong("dur:"+i.key,(Long)dur);if(at instanceof Long)ed.putLong("at:"+i.key,(Long)at);dirty=true;}
      }
    }
    if(dirty)ed.apply();
 }
 String sourceStatus(){return Math.max(0,loaded.size()-unavailableSources.size()-staleSources.size())+" atualizadas · "+staleSources.size()+" em cache · "+unavailableSources.size()+" sem resposta · "+pending.size()+" em atualização";}
 final Runnable queryRefresh=()->{if(page==5&&visible()&&details==null)refresh();};
 void healthRefresh(){if(visible()&&(page==0||page==4||page==5))changed();}
 final Runnable refreshTask=this::refreshIfReady;
 void refreshIfReady(){if(!a.destroyed&&visible()&&vod==null&&details==null)refresh();}
 void changed(){a.ui.removeCallbacks(refreshTask);a.ui.postDelayed(refreshTask,500);}
 void image(ImageView view,String url){image(view,url,view==art?600:300);}
 void image(ImageView view,String url,int size){
    String key=url+"|"+size;
    if(key.equals(view.getTag())&&view.getDrawable()!=null)return;
    view.setImageDrawable(null);if(size==120)view.setBackgroundColor(Color.TRANSPARENT);view.setTag(key);
    if(url==null||url.length()>4096||(!url.startsWith("https://")&&!url.startsWith("http://"))||images.isShutdown())return;
    if(imageFailure.getOrDefault(key,0L)>System.currentTimeMillis())return;
    Bitmap hit=cache.get(key);if(hit!=null){if(size==120)view.setBackgroundColor(0xff203b41);view.setImageBitmap(hit);return;}
    synchronized(loading){List<java.lang.ref.WeakReference<ImageView>> waiting=loading.get(key);if(waiting!=null){for(java.lang.ref.WeakReference<ImageView> ref:waiting)if(ref.get()==view)return;waiting.removeIf(ref->ref.get()==null);if(waiting.size()<24)waiting.add(new java.lang.ref.WeakReference<>(view));return;}waiting=new ArrayList<>();waiting.add(new java.lang.ref.WeakReference<>(view));loading.put(key,waiting);}
    try{images.execute(()->{
      Bitmap bit=null;try{
        if(stopped||a.background)return;
        File file=new File(thumbnails,Unified.uuid(key)+".webp");
        if(file.exists()){bit=BitmapFactory.decodeFile(file.getPath());if(bit!=null)file.setLastModified(System.currentTimeMillis());}
        if(bit==null){HttpURLConnection h=Catalog.connect(url);h.setConnectTimeout(3500);h.setReadTimeout(4000);byte[] b;
          try{b=Catalog.read(h.getInputStream(),2500000);}finally{h.disconnect();}
          BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(b,0,b.length,opt);
          if(opt.outWidth<=0||opt.outHeight<=0||opt.outWidth>16000||opt.outHeight>16000)return;opt.inJustDecodeBounds=false;opt.inPreferredConfig=size==120?Bitmap.Config.ARGB_8888:Bitmap.Config.RGB_565;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>size)opt.inSampleSize*=2;
          bit=BitmapFactory.decodeByteArray(b,0,b.length,opt);
          if(bit!=null){thumbnails.mkdirs();File temp=new File(thumbnails,file.getName()+".tmp");try(FileOutputStream out=new FileOutputStream(temp)){bit.compress(Bitmap.CompressFormat.WEBP,80,out);}if(!temp.renameTo(file))temp.delete();pruneImages();}
        }
        if(bit!=null)cache.put(key,bit);
      }catch(Exception ignored){}finally{
        if(bit==null&&!stopped){if(imageFailure.size()>4000)imageFailure.entrySet().removeIf(e->e.getValue()<System.currentTimeMillis());imageFailure.put(key,System.currentTimeMillis()+10*60*1000L);}else imageFailure.remove(key);
        final Bitmap result=bit;final List<java.lang.ref.WeakReference<ImageView>> views;
        synchronized(loading){views=loading.remove(key);}
        if(result!=null&&views!=null)a.ui.post(()->{if(!stopped)for(java.lang.ref.WeakReference<ImageView> ref:views){ImageView v=ref.get();if(v!=null&&key.equals(v.getTag())){if(size==120)v.setBackgroundColor(0xff203b41);v.setImageBitmap(result);}}});
      }
    });}catch(RejectedExecutionException e){synchronized(loading){loading.remove(key);}}
 }
 synchronized void pruneImages(){if(++writes%10!=0)return;File[] fs=thumbnails.listFiles();if(fs==null)return;long bytes=0;for(File f:fs)bytes+=f.length();if(bytes<=24*1024*1024L)return;Arrays.sort(fs,Comparator.comparingLong(File::lastModified));for(File f:fs){if(bytes<=20*1024*1024L)break;long n=f.length();if(f.delete())bytes-=n;}}
 void hero(){
    FrameLayout frame=new FrameLayout(a);frame.setBackground(a.shape(0xff20313b,0,16));frame.setClipToOutline(true);
    feed.addView(frame,-1,d(a.compact()?200:254));art=new ImageView(a);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    frame.addView(art,new FrameLayout.LayoutParams((int)(a.getResources().getDisplayMetrics().widthPixels*.51),-1,Gravity.RIGHT));
    LinearLayout h=a.linear(1);h.setPadding(d(a.compact()?13:24),d(12),d(12),d(8));h.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff0b1720,0xf20b1720,0x550b1720,0x000b1720}));frame.addView(h,-1,-1);
    sub=a.text("A CABO",13,ACCENT);sub.setTypeface(null,1);title=a.text("Carregando catálogo…",a.compact()?25:35,WHITE);title.setTypeface(null,1);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
    info=a.text("",15,MUTED);info.setMaxLines(2);info.setEllipsize(TextUtils.TruncateAt.END);h.addView(sub,-1,d(24));h.addView(title,-1,d(a.compact()?53:80));h.addView(info,-1,d(a.compact()?39:54));
    LinearLayout acts=a.linear(0);acts.setGravity(Gravity.CENTER_VERTICAL);h.addView(acts,-1,d(49));
    Button watch=a.button("▶  Assistir",()->play(featured));watch.setBackground(a.focusBackground(0xff24534d));watch.setTextSize(17);acts.addView(watch,-2,d(44));
    if(details==null)acts.addView(a.button("Detalhes",()->detail(featured)),-2,d(44));
    save=a.button("+ Minha Lista",()->{if(featured!=null){toggle(featured);update(featured);}});acts.addView(save,-2,d(44));
 }
 boolean saved(Item i){return a.settings.getBoolean("fav:"+i.key,false)||i.kind()==0&&a.isFavorite(i.c);}
 void toggle(Item i){if(i.kind()==0){a.toggleFavorite(i.c);}else{boolean val=!a.settings.getBoolean("fav:"+i.key,false);android.content.SharedPreferences.Editor ed=a.settings.edit().putBoolean("fav:"+i.key,val);if(!val)for(String old:i.legacy)ed.remove("fav:"+old);ed.apply();Toast.makeText(a,val?"Salvo em Minha Lista":"Removido",0).show();}}
 String tag(Item i){return i.kind()==0?"● AO VIVO":i.kind()==1?"FILME":i.facet.isEmpty()?"SÉRIE":i.facet.toUpperCase(Locale.ROOT);}
 void update(Item i){featured=i;title.setText(i.label());sub.setText(tag(i));String meta=String.join("  •  ",nonempty(i.c.year,i.c.rating,i.c.group));info.setText(meta+(i.c.synopsis.isEmpty()?"":"\n"+i.c.synopsis));save.setText(saved(i)?"✓ Minha Lista":"+ Minha Lista");image(art,i.c.logo);}
 List<String> nonempty(String... values){List<String> r=new ArrayList<>();for(String s:values)if(s!=null&&!s.trim().isEmpty()&&!s.equals("Outros"))r.add(s);return r;}
 boolean available(Item i){return i.kind()!=0||!a.availability.hidden(i.c);}
 List<Item> uniqueTitles(List<Item> src){LinkedHashMap<String,Item> seen=new LinkedHashMap<>();for(Item i:src)seen.putIfAbsent(i.kind()==2?"s:"+i.groupKey:i.key,i);return new ArrayList<>(seen.values());}
 static final class CatalogView {
   final Map<Integer,List<Item>> pages=new HashMap<>(),recent=new HashMap<>();
   final Map<String,Item> keys=new HashMap<>();
   final List<Item> titles,live,latest;
   CatalogView(List<Item> source){
     for(int p:new int[]{1,2,7,8})pages.put(p,new ArrayList<>());
     List<Item> all=new ArrayList<>(),tv=new ArrayList<>(),dated=new ArrayList<>();Set<String> seen=new HashSet<>();
     for(Item i:source){keys.put(i.key,i);if(i.kind()==0){tv.add(i);all.add(i);continue;}
       if(i.kind()==2&&!seen.add(i.groupKey))continue;all.add(i);
       int page=i.kind()==1?1:i.facet.equals("Animes")?7:i.facet.equals("Doramas")?8:2;pages.get(page).add(i);
       if(i.kind()==1&&!i.c.year.isEmpty())dated.add(i);
     }
     Comparator<Item> newest=Comparator.comparing((Item i)->i.c.year).reversed().thenComparing(i->i.searchKey);
     for(int p:new int[]{1,2,7,8}){List<Item> r=new ArrayList<>(pages.get(p));r.sort(newest);recent.put(p,r);}
     dated.sort(newest);titles=all;live=tv;latest=dated;
   }
 }
 List<Item> myList(){
    List<Item> result=new ArrayList<>();Map<String,?> prefs=a.settings.getAll();
    for(Map.Entry<String,?> e:prefs.entrySet())if(e.getKey().startsWith("fav:")&&Boolean.TRUE.equals(e.getValue())){Item i=indexView.keys.get(e.getKey().substring(4));if(i!=null&&i.kind()!=0)result.add(i);}
    for(Item i:indexView.live)if(available(i)&&saved(i))result.add(i);
    return uniqueTitles(result);
 }
 List<Item> resumeList(){List<Item> result=new ArrayList<>();Map<String,?> prefs=a.settings.getAll();for(Map.Entry<String,?> e:prefs.entrySet())if(e.getKey().startsWith("pos:")&&e.getValue() instanceof Long&&(Long)e.getValue()>0){Item i=indexView.keys.get(e.getKey().substring(4));if(i!=null&&available(i))result.add(i);}
    result.sort((x,z)->Long.compare(a.settings.getLong("at:"+z.key,0),a.settings.getLong("at:"+x.key,0)));return result;}
 List<Item> byPage(int n){
    if(n==4)return myList();
    if(n==5){List<Item> r=new ArrayList<>();for(Item i:indexView.titles){
       if(!available(i)||filter==1&&i.kind()!=0||filter==2&&i.kind()!=1||filter==3&&i.kind()!=2||filter==4&&!i.facet.equals("Animes")||filter==5&&!i.facet.equals("Doramas"))continue;
       if(i.searchKey.contains(query))r.add(i);
    }return r;}
    List<Item> base=(sort.equals("Recentes")?indexView.recent:indexView.pages).getOrDefault(n,Collections.emptyList());
    if(genre.equals("Todos"))return base;
    List<Item> result=new ArrayList<>();for(Item i:base)if(genre.equals(i.c.group))result.add(i);return result;
 }
 void genrePicker(){TreeSet<String> categories=new TreeSet<>();for(Item i:indexView.pages.getOrDefault(page,Collections.emptyList()))categories.add(i.c.group);ArrayList<String> choices=new ArrayList<>();choices.add("Todos");choices.addAll(categories);new AlertDialog.Builder(a).setTitle("Filtrar por gênero").setItems(choices.toArray(new String[0]),(x,n)->{genre=choices.get(n);refresh();}).show();}
 void refresh(){
    if(results==null||details!=null)return;
    String state=pending.isEmpty()?(failed==0?"":"  •  "+failed+" fonte(s) indisponíveis"):"  •  Atualizando "+pending.size()+" fonte(s)…";
    if(page!=0){List<Item> list=byPage(page);summary.setText(list.size()+(list.size()==1?" título":" títulos")+(!genre.equals("Todos")?"  •  "+genre:"")+state);
      if(gridCards!=null){gridCards.replace(list);return;}
      results.removeAllViews();grid(list);return;}
    List<Item> movies=indexView.pages.get(1),series=indexView.pages.get(2),anime=indexView.pages.get(7),dorama=indexView.pages.get(8);
    summary.setText(movies.size()+" filmes  •  "+(series.size()+anime.size()+dorama.size())+" séries, animes e doramas"+state);
    List<Item> live=new ArrayList<>();for(Item i:indexView.live)if(available(i))live.add(i);
    if(featured==null||!available(featured)){Item next=!movies.isEmpty()?movies.get(0):!series.isEmpty()?series.get(0):!live.isEmpty()?live.get(0):null;if(next!=null)update(next);else title.setText(pending.isEmpty()?"Nenhum título disponível":"Carregando catálogo…");}
    homeShelf("Continuar assistindo",resumeList(),false,0);homeShelf("Sua TV ao vivo",live,true,3);
    homeShelf("Lançamentos",indexView.latest,false,1);homeShelf("Filmes",movies,false,1);homeShelf("Séries",series,false,2);homeShelf("Animes",anime,false,7);homeShelf("Doramas",dorama,false,8);homeShelf("Minha Lista",myList(),false,4);
 }
 final class Shelf {final LinearLayout box;final Cards cards;Shelf(LinearLayout b,Cards c){box=b;cards=c;}}
 void homeShelf(String label,List<Item> all,boolean wide,int target){
    List<Item> list=all.size()>32?all.subList(0,32):all;Shelf shelf=homeShelves.get(label);
    if(shelf==null){
      LinearLayout box=a.linear(1);results.addView(box,-1,-2);LinearLayout header=a.linear(0);header.setGravity(Gravity.CENTER_VERTICAL);box.addView(header,-1,d(45));
      TextView t=a.text(label,a.compact()?19:23,WHITE);t.setTypeface(null,1);header.addView(t,new LinearLayout.LayoutParams(0,-1,1));
      if(target!=0){Button more=a.button("Ver tudo  ›",()->go(target));more.setTextSize(13);header.addView(more,-2,d(34));}
      RecyclerView v=new RecyclerView(a);LinearLayoutManager lm=new LinearLayoutManager(a,0,false);lm.setInitialPrefetchItemCount(2);v.setLayoutManager(lm);v.setItemViewCacheSize(2);v.setItemAnimator(null);v.setClipToPadding(false);v.setPadding(d(3),0,d(4),0);
      Cards cards=new Cards(list,false,wide,target==0);v.setAdapter(cards);box.addView(v,-1,d(wide?114:cardHeight(false)));shelf=new Shelf(box,cards);homeShelves.put(label,shelf);
    }else shelf.cards.replace(list);
    shelf.box.setVisibility(list.isEmpty()?View.GONE:View.VISIBLE);
 }
 String focusedKey(){View focus=a.getCurrentFocus();return focus!=null&&focus.getTag() instanceof Item?((Item)focus.getTag()).key:"";}
 boolean restoreFocus(View v,String key){if(key.isEmpty())return false;if(v.getTag() instanceof Item&&((Item)v.getTag()).key.equals(key))return v.requestFocus();if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(restoreFocus(g.getChildAt(i),key))return true;}return false;}
 void label(String s){TextView t=a.text(s,18,MUTED);t.setPadding(0,d(6),0,d(6));results.addView(t,-1,d(49));}
 int contentWidth(){return Math.max(200,a.getResources().getConfiguration().screenWidthDp-navWidth-(a.compact()?24:48));}
 int columns(){return Math.max(2,Math.min(7,contentWidth()/(a.compact()?110:145)));}
 int cardHeight(boolean grid){int w=grid?contentWidth()/columns()-12:(a.compact()?111:148);return Math.max(133,Math.min(248,(int)(w*1.35)+34));}
 int gridHeight(){int height=(int)(a.getResources().getDisplayMetrics().heightPixels/a.getResources().getDisplayMetrics().density);return d(Math.max(125,height-(page==5?(a.compact()?190:220):(a.compact()?105:135))));}
 void grid(List<Item> list){
    gridView=new RecyclerView(a);GridLayoutManager manager=new GridLayoutManager(a,columns());manager.setInitialPrefetchItemCount(1);gridView.setLayoutManager(manager);gridView.setClipToPadding(false);gridView.setPadding(d(3),d(3),d(5),d(3));gridView.setItemAnimator(null);gridView.setItemViewCacheSize(4);
    gridCards=new Cards(list,true,false,false);gridView.setAdapter(gridCards);results.addView(gridView,-1,gridHeight());
 }
 void row(String s,List<Item> list,boolean wide,int target){
    if(list==null||list.isEmpty())return;
    LinearLayout h=a.linear(0);h.setGravity(Gravity.CENTER_VERTICAL);results.addView(h,-1,d(48));TextView t=a.text(s,22,WHITE);t.setTypeface(null,1);h.addView(t,new LinearLayout.LayoutParams(0,-1,1));
    Button more=a.button("Ver tudo  ›",()->go(target));more.setTextSize(13);h.addView(more,-2,d(34));
    RecyclerView v=new RecyclerView(a);v.setLayoutManager(new LinearLayoutManager(a,0,false));v.setAdapter(new Cards(list,false,wide,target==0&&details==null));v.setItemAnimator(null);v.setClipToPadding(false);v.setPadding(d(3),0,d(4),0);results.addView(v,-1,d(wide?114:cardHeight(false)));
 }
 class Holder extends RecyclerView.ViewHolder{
    ImageView pic;TextView name,flag,placeholder;ProgressBar bar;
    Holder(FrameLayout f,boolean wide){super(f);f.setFocusable(true);f.setClickable(true);f.setClipToOutline(true);
       placeholder=a.text("",wide?24:30,0xff7da8a9);placeholder.setGravity(Gravity.CENTER);placeholder.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));placeholder.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff253f45,0xff101c29}));FrameLayout.LayoutParams ph=new FrameLayout.LayoutParams(-1,-1);ph.bottomMargin=d(wide?30:44);f.addView(placeholder,ph);
       pic=new ImageView(a);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-1,-1);pp.bottomMargin=d(wide?30:44);f.addView(pic,pp);
       name=a.text("",a.compact()?14:16,WHITE);name.setTypeface(null,1);name.setMaxLines(wide?1:2);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.CENTER_VERTICAL);name.setPadding(d(8),0,d(8),0);name.setBackgroundColor(0xff16232e);f.addView(name,new FrameLayout.LayoutParams(-1,d(wide?30:44),Gravity.BOTTOM));
       flag=a.text("",11,WHITE);flag.setPadding(d(5),0,d(5),0);f.addView(flag,new FrameLayout.LayoutParams(-2,d(22),Gravity.TOP|Gravity.LEFT));
       bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));f.addView(bar,new FrameLayout.LayoutParams(-1,d(5),Gravity.BOTTOM));
       f.setBackground(a.shape(CARD,0,10));f.setOnFocusChangeListener((v,on)->{float z=on?1.015f:1;v.setScaleX(z);v.setScaleY(z);f.setElevation(on?d(4):0);f.setForeground(on?a.shape(0,ACCENT,10):null);name.setTextColor(on?WHITE:0xffe3eaf0);if(on&&details==null&&page==0&&f.getTag() instanceof Item)update((Item)f.getTag());});
    }
 }
 class Cards extends RecyclerView.Adapter<Holder>{
    List<Item> list;final boolean grid,wide,direct;
    Cards(List<Item> l,boolean g,boolean w,boolean direct){list=l;grid=g;wide=w;this.direct=direct;setHasStableIds(true);}
    void replace(List<Item> l){if(list==l||list.equals(l))return;list=l;notifyDataSetChanged();}
    public long getItemId(int pos){return list.get(pos).stableId;}
    public int getItemCount(){return list.size();}
    public Holder onCreateViewHolder(ViewGroup parent,int type){FrameLayout f=new FrameLayout(a);RecyclerView.LayoutParams p=new RecyclerView.LayoutParams(grid?-1:d(wide?176:a.compact()?111:148),d(wide?104:cardHeight(grid)-10));p.setMargins(d(5),d(5),d(5),d(5));f.setLayoutParams(p);return new Holder(f,wide);}
    public void onBindViewHolder(Holder h,int pos){Item i=list.get(pos);h.itemView.setTag(i);String label=i.label().trim();h.placeholder.setText(label.isEmpty()?"TV":label.substring(0,Math.min(2,label.length())).toUpperCase(Locale.ROOT));h.name.setText(details!=null&&i.groupKey.equals(details.groupKey)?i.c.name:i.label());h.pic.setScaleType(i.kind()==0?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP);image(h.pic,i.c.logo);
      h.flag.setText(i.kind()==0?" AO VIVO ":saved(i)?" ✓ ":"");h.flag.setVisibility(i.kind()==0||saved(i)?View.VISIBLE:View.GONE);h.flag.setBackground(a.shape(i.kind()==0?0xffb32942:0xff24534d,0,4));
      long total=a.settings.getLong("dur:"+i.key,0),elapsed=a.settings.getLong("pos:"+i.key,0);h.bar.setVisibility(total>0&&elapsed>0?View.VISIBLE:View.GONE);h.bar.setProgress((int)Math.min(100,100*elapsed/Math.max(1,total)));
      h.itemView.setOnClickListener(v->{if(direct||i.kind()==0||details!=null&&i.groupKey.equals(details.groupKey))play(i);else detail(i);});
      h.itemView.setOnLongClickListener(v->{toggle(i);changed();int p=h.getBindingAdapterPosition();if(p!=RecyclerView.NO_POSITION)notifyItemChanged(p);return true;});
    }
    @Override public void onViewRecycled(Holder h){h.pic.setTag(null);h.pic.setImageDrawable(null);super.onViewRecycled(h);}
 }
 List<Item> episodes(Item i){return i.kind()==2?new ArrayList<>(seriesIndex.getOrDefault(i.groupKey,Collections.singletonList(i))):Collections.emptyList();}
 void detail(Item i){
    if(i==null)return;details=i;gridView=null;gridCards=null;homeShelves.clear();feed.removeAllViews();hero();update(i);summary=a.text("",14,MUTED);feed.addView(summary,-1,d(34));results=a.linear(1);feed.addView(results);
    List<Item> ep=episodes(i);if(i.kind()==2){summary.setText(ep.size()+" episódios disponíveis");row("Episódios",ep,true,page);}List<Item> similar=new ArrayList<>();for(Item x:items)if(x.kind()==i.kind()&&x.c.group.equals(i.c.group)&&!x.groupKey.equals(i.groupKey)&&available(x)&&similar.size()<80)similar.add(x);row("Você também pode gostar",uniqueTitles(similar),false,page);scroll.scrollTo(0,0);save.requestFocus();
 }
 void play(Item i){
    if(i==null||!available(i))return;
    if(i.kind()==0){live(false);a.section="channels";a.group="Todos";a.favoriteMode=false;a.search.setText("");a.renderGroups();a.renderChannels();int n=-1;for(int p=0;p<a.visible.size();p++)if(Unified.liveKey(a.visible.get(p)).equals(Unified.liveKey(i.c))){n=p;break;}if(n>=0){a.rows.setSelection(n);a.openPlayer(n);a.expand(true);}}
    else{if(a.playing)a.closePlayer();a.home.setVisibility(View.GONE);trimMemory(false);layer.setVisibility(View.INVISIBLE);vod=new Vod(this);vod.start(i);}
 }
}
