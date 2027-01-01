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
 final LinearLayout shell,nav,feed;
 final ScrollView scroll;
 final ExecutorService jobs=Executors.newFixedThreadPool(4);
 final ScheduledExecutorService indexer=Executors.newSingleThreadScheduledExecutor();
 ScheduledFuture<?> mergeJob;
 boolean initialized,initializing,forcedAfterInit;
 final ThreadPoolExecutor images=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new LinkedBlockingDeque<>(48),new ThreadPoolExecutor.AbortPolicy());
 final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<String,Bitmap>(12288){protected int sizeOf(String key,Bitmap b){return b.getByteCount()/1024+1;}};
 final Map<Integer,Unified.Source> sources=new HashMap<>(); // indexer only
 final Set<Integer> pending=new HashSet<>(),loaded=new HashSet<>();
 final Map<Integer,Long> freshUntil=new HashMap<>();
 final String[] tabs={"Início","Filmes","Séries","Ao vivo","Minha Lista","Buscar","Perfil","Animes","Doramas"};
 final int[] navOrder={3,0,1,2,7,8,4,5,6};
 final int[] order={5,1,6,13,14,8,9,11,12,2,3,4,7,10,15,16,0};
 final Map<Integer,Button> menu=new HashMap<>();
 List<Item> items=Collections.emptyList();
 final Map<String,List<Item>> seriesIndex=new LinkedHashMap<>();
 int page=0,filter=0,failed=0; String query="",genre="Todos",sort="A–Z";
 Item featured,details;
 ImageView art;TextView title,sub,info,summary;Button save;
 LinearLayout results;
 RecyclerView gridView; Cards gridCards;
 Vod vod;
 volatile boolean stopped;
 static class Item{
   final int index; final M3u.Channel c;final String key,groupKey,facet,searchKey; final int kind; final Set<String> legacy;
   Item(Unified.Entry e){this(e.index,e.kind,e.channel,e.key,e.groupKey,e.facet,e.legacy);}
   Item(int i,int k,M3u.Channel ch,String id,String group,String f,Set<String> aliases){index=i;kind=k;c=ch;key=id;groupKey=group;facet=f;legacy=aliases;searchKey=Unified.norm(c.name+" "+c.group+" "+facet);}
   int kind(){return kind;}
   String series(){return Unified.seriesTitle(c);}
   String label(){return kind==Unified.SERIES?series():c.name;}
 }
 Lounge(MainActivity m){
    a=m;fastIndex=new FastIndex(a.getCacheDir());liveIndex=new FastIndex(a.getCacheDir(),"live-v23.bin.gz");thumbnails=new File(a.getCacheDir(),"thumb-v22");layer=new FrameLayout(a);layer.setBackgroundColor(BG);shell=a.linear(0);layer.addView(shell,-1,-1);
    nav=a.linear(1);nav.setPadding(d(10),d(14),d(10),d(12));nav.setBackgroundColor(0xff101722);
    int screen=a.getResources().getConfiguration().screenWidthDp;int navWidth=screen>=1000?164:144;
    shell.addView(nav,new LinearLayout.LayoutParams(d(navWidth),-1));
    TextView mark=a.text("A CABO",24,WHITE);mark.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));mark.setPadding(d(10),0,0,0);mark.setLetterSpacing(0.07f);nav.addView(mark,-1,d(50));
    View rule=new View(a);rule.setBackgroundColor(ACCENT);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(d(34),d(3));rp.setMargins(d(11),0,0,d(11));nav.addView(rule,rp);
    for(int i:navOrder){Button b=a.button(tabs[i],()->go(i));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);b.setPadding(d(9),0,d(5),0);b.setSingleLine();b.setTextSize(15);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setCompoundDrawablePadding(d(10));b.setCompoundDrawablesWithIntrinsicBounds(new TvIcon(i,WHITE,d(19)),null,null,null);b.setId(View.generateViewId());menu.put(i,b);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,0,1);p.setMargins(0,d(2),0,d(2));nav.addView(b,p);}
    pane=new FrameLayout(a);shell.addView(pane,new LinearLayout.LayoutParams(0,-1,1));
    a.root.removeView(a.home);pane.addView(a.home,new FrameLayout.LayoutParams(-1,-1));
    scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);feed=a.linear(1);feed.setPadding(d(23),d(19),d(23),d(20));scroll.addView(feed);pane.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
    a.root.addView(layer,-1,-1);live(!a.getIntent().getBooleanExtra("live",false));
 }
 int d(int v){return a.dp(v);}
 void stop(){stopped=true;a.ui.removeCallbacks(refreshTask);images.shutdownNow();jobs.shutdownNow();indexer.shutdownNow();if(vod!=null)vod.close();}
 void highlight(int page){for(Map.Entry<Integer,Button> b:menu.entrySet()){boolean active=b.getKey()==page;Button btn=b.getValue();int fg=active?ACCENT:WHITE;btn.setTextColor(fg);btn.setTypeface(Typeface.create("sans-serif-medium",active?Typeface.BOLD:Typeface.NORMAL));btn.setBackground(a.focusBackground(active?0xff233b61:0xff101722));btn.setCompoundDrawablesWithIntrinsicBounds(new TvIcon(b.getKey(),fg,d(19)),null,null,null);}}
 void live(){live(true);}
 void live(boolean auto){scroll.setVisibility(View.GONE);a.home.setVisibility(View.VISIBLE);page=3;highlight(3);if(!a.getIntent().getBooleanExtra("live",false)){a.showUnifiedLive();if(auto)a.requestAutoTune();refreshSources(false);}a.rows.setNextFocusLeftId(menu.get(3).getId());menu.get(3).setNextFocusRightId(a.rows.getId());a.rows.requestFocus();}
 void show(){go(0);}
 boolean visible(){return scroll.getVisibility()==View.VISIBLE;}
 void go(int n){
    if(n==3){live();return;}
    if(n==6){new AlertDialog.Builder(a).setTitle("Perfil").setItems(new String[]{"Central de atualizações","Atualizar catálogo e canais","Fontes e listas","Limpar progresso"},(x,i)->{
      if(i==0)a.central();else if(i==1){a.availability.clear();refreshSources(true);Toast.makeText(a,"Atualizando as fontes…",0).show();}
      else if(i==2){if(a.playing)a.closePlayer();a.cancelAutoTune();scroll.setVisibility(View.GONE);a.home.setVisibility(View.VISIBLE);a.section="lists";a.family="Todas";a.search.setText("");a.renderFamilies();a.renderPaths();a.fetchPaths(false);}
      else new AlertDialog.Builder(a).setMessage("Apagar o progresso salvo neste aparelho?").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(v,w)->{for(String k:a.settings.getAll().keySet())if(k.startsWith("pos:")||k.startsWith("dur:")||k.startsWith("at:"))a.settings.edit().remove(k).apply();go(page);}).show();
    }).show();return;}
    if(a.playing)a.closePlayer();a.cancelAutoTune();a.home.setVisibility(View.GONE);scroll.setVisibility(View.VISIBLE);page=n;details=null;featured=null;genre="Todos";gridView=null;gridCards=null;feed.removeAllViews();scroll.scrollTo(0,0);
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
        e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int x,int y,int z){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int x,int y,int z){query=Unified.norm(s.toString());refresh();}});
      }
    }
    summary=a.text("",14,MUTED);feed.addView(summary,-1,d(31));
    results=a.linear(1);feed.addView(results);
    refresh();refreshSources(false);
 }
 void refreshSources(boolean force){
    if(stopped)return;
    if(!initialized){if(force)forcedAfterInit=true;if(!initializing){initializing=true;indexer.execute(this::preload);}return;}
    if(force){loaded.clear();freshUntil.clear();failed=0;}
    for(int i:order)if(i<Catalog.PICKS.length)fetch(i,force);
 }
 void preload(){
    new File(a.getCacheDir(),"live-v22.bin.gz").delete();new File(a.getCacheDir(),"unified-v22.bin.gz").delete();List<Item> first=liveIndex.read();if(!first.isEmpty())publish(first,false);
    List<Item> restored=fastIndex.read();
    if(!restored.isEmpty()){android.util.Log.i("ACabo","Fast index restored "+restored.size());publish(restored,false);}
    Set<Integer> fresh=new HashSet<>();boolean early=false;
    for(int i:order){if(stopped)break;try{
      String p=Catalog.PICKS[i];List<M3u.Channel> cached=a.catalog.cached(p);if(cached.isEmpty())continue;a.hub.apply(p,cached);sources.put(i,new Unified.Source(i,Catalog.kind(p),cached));if(a.catalog.fresh(p))fresh.add(i);
      if(first.isEmpty()&&restored.isEmpty()&&!early&&(i==1||i==6)){publish(buildIndex(),false);early=true;}
    }catch(Exception ignored){}}
    if(!sources.isEmpty()){List<Item> merged=buildIndex();publish(merged,true);}
    a.ui.post(()->{if(stopped||a.destroyed)return;initialized=true;initializing=false;for(int i:fresh){loaded.add(i);freshUntil.put(i,System.currentTimeMillis()+Catalog.TTL/2);}boolean force=forcedAfterInit;forcedAfterInit=false;refreshSources(force);changed();});
 }
 List<Item> buildIndex(){List<Unified.Source> sorted=new ArrayList<>();for(int n:order){Unified.Source x=sources.get(n);if(x!=null)sorted.add(x);}List<Item> merged=new ArrayList<>();for(Unified.Entry e:Unified.combine(sorted))merged.add(new Item(e));return merged;}
 void publish(List<Item> merged,boolean persist){
    if(stopped||merged.isEmpty())return;
    migrate(merged);Map<String,List<Item>> mergedSeries=new LinkedHashMap<>();List<M3u.Channel> live=new ArrayList<>();
    List<Item> liveItems=new ArrayList<>();for(Item it:merged){if(it.kind()==Unified.SERIES)mergedSeries.computeIfAbsent(it.groupKey,k->new ArrayList<>()).add(it);if(it.kind()==0){a.availability.key(it.c);a.channelKey(it.c);a.autoFavorite(it.c);live.add(it.c);liveItems.add(it);}}
    a.ui.post(()->{if(a.destroyed||stopped)return;items=merged;seriesIndex.clear();seriesIndex.putAll(mergedSeries);a.updateUnifiedLive(live);changed();});
    if(persist){liveIndex.write(liveItems);fastIndex.write(merged);}
 }
 void fetch(int i,boolean force){
    if(stopped||!force&&freshUntil.getOrDefault(i,0L)>System.currentTimeMillis()||!pending.add(i))return;
    jobs.execute(()->{
      List<M3u.Channel> channels=null;try{String p=Catalog.PICKS[i];channels=a.catalog.load(p,force).channels;a.hub.apply(p,channels);}catch(Exception ignored){}
      final List<M3u.Channel> got=channels;if(stopped)return;
      indexer.execute(()->{
        if(got!=null)sources.put(i,new Unified.Source(i,Catalog.kind(Catalog.PICKS[i]),got));
        a.ui.post(()->{if(a.destroyed||stopped)return;pending.remove(i);loaded.add(i);freshUntil.put(i,System.currentTimeMillis()+(got==null?10*60*1000L:Catalog.TTL));if(got==null)failed++;changed();});
        // Merge bursts, not once per source; first usable live result gets priority.
        if(got!=null&&(mergeJob==null||mergeJob.isDone()))mergeJob=indexer.schedule(()->publish(buildIndex(),true),i==5||i==1?20:330,TimeUnit.MILLISECONDS);
      });
    });
 }
 List<M3u.Channel> liveChannels(){List<M3u.Channel> ch=new ArrayList<>();for(Item i:items)if(i.kind()==0)ch.add(i.c);return ch;}
 void migrate(List<Item> list){
    Map<java.lang.String,?> old=a.settings.getAll();android.content.SharedPreferences.Editor ed=a.settings.edit();boolean dirty=false;
    for(Item i:list){
      for(String alias:i.legacy){
        if(Boolean.TRUE.equals(old.get("fav:"+alias))&&!old.containsKey("fav:"+i.key)){ed.putBoolean("fav:"+i.key,true);dirty=true;}
        if(!old.containsKey("pos:"+i.key)&&old.get("pos:"+alias) instanceof Long){ed.putLong("pos:"+i.key,(Long)old.get("pos:"+alias));Object dur=old.get("dur:"+alias),at=old.get("at:"+alias);if(dur instanceof Long)ed.putLong("dur:"+i.key,(Long)dur);if(at instanceof Long)ed.putLong("at:"+i.key,(Long)at);dirty=true;}
      }
    }
    if(dirty)ed.apply();
 }
 final Runnable refreshTask=this::refreshIfReady;
 void refreshIfReady(){if(!a.destroyed&&visible()&&vod==null&&details==null)refresh();}
 void changed(){a.ui.removeCallbacks(refreshTask);a.ui.postDelayed(refreshTask,500);}
 void image(ImageView view,String url){image(view,url,view==art?720:420);}
 void image(ImageView view,String url,int size){
    String key=url+"|"+size;
    if(key.equals(view.getTag())&&view.getDrawable()!=null)return;
    view.setImageDrawable(null);if(size==120)view.setBackgroundColor(Color.TRANSPARENT);view.setTag(key);
    if(url==null||(!url.startsWith("https://")&&!url.startsWith("http://"))||images.isShutdown())return;
    Bitmap hit=cache.get(key);if(hit!=null){if(size==120)view.setBackgroundColor(0xff34435c);view.setImageBitmap(hit);return;}
    synchronized(loading){List<java.lang.ref.WeakReference<ImageView>> waiting=loading.get(key);if(waiting!=null){waiting.add(new java.lang.ref.WeakReference<>(view));return;}waiting=new ArrayList<>();waiting.add(new java.lang.ref.WeakReference<>(view));loading.put(key,waiting);}
    try{images.execute(()->{
      Bitmap bit=null;try{
        if(stopped)return;
        File file=new File(thumbnails,Unified.uuid(key)+".webp");
        if(file.exists()){bit=BitmapFactory.decodeFile(file.getPath());if(bit!=null)file.setLastModified(System.currentTimeMillis());}
        if(bit==null){HttpURLConnection h=Catalog.connect(url);h.setConnectTimeout(3500);h.setReadTimeout(4000);byte[] b;
          try{b=Catalog.read(h.getInputStream(),2500000);}finally{h.disconnect();}
          BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(b,0,b.length,opt);
          opt.inJustDecodeBounds=false;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>size)opt.inSampleSize*=2;
          bit=BitmapFactory.decodeByteArray(b,0,b.length,opt);
          if(bit!=null){thumbnails.mkdirs();File temp=new File(thumbnails,file.getName()+".tmp");try(FileOutputStream out=new FileOutputStream(temp)){bit.compress(Bitmap.CompressFormat.WEBP,80,out);}if(!temp.renameTo(file))temp.delete();pruneImages();}
        }
        if(bit!=null)cache.put(key,bit);
      }catch(Exception ignored){}finally{
        final Bitmap result=bit;final List<java.lang.ref.WeakReference<ImageView>> views;
        synchronized(loading){views=loading.remove(key);}
        if(result!=null&&views!=null)a.ui.post(()->{if(!stopped)for(java.lang.ref.WeakReference<ImageView> ref:views){ImageView v=ref.get();if(v!=null&&key.equals(v.getTag())){if(size==120)v.setBackgroundColor(0xff34435c);v.setImageBitmap(result);}}});
      }
    });}catch(RejectedExecutionException e){synchronized(loading){loading.remove(key);}}
 }
 synchronized void pruneImages(){if(++writes%10!=0)return;File[] fs=thumbnails.listFiles();if(fs==null)return;long bytes=0;for(File f:fs)bytes+=f.length();if(bytes<=24*1024*1024L)return;Arrays.sort(fs,Comparator.comparingLong(File::lastModified));for(File f:fs){if(bytes<=20*1024*1024L)break;long n=f.length();if(f.delete())bytes-=n;}}
 void hero(){
    FrameLayout frame=new FrameLayout(a);frame.setBackground(a.shape(0xff202737,0,16));frame.setClipToOutline(true);
    feed.addView(frame,-1,d(226));art=new ImageView(a);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    frame.addView(art,new FrameLayout.LayoutParams((int)(a.getResources().getDisplayMetrics().widthPixels*.51),-1,Gravity.RIGHT));
    LinearLayout h=a.linear(1);h.setPadding(d(23),d(18),d(12),d(8));h.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff101622,0xf2101622,0x55101622,0x00101622}));frame.addView(h,-1,-1);
    sub=a.text("A CABO",13,ACCENT);sub.setTypeface(null,1);title=a.text("Carregando catálogo…",32,WHITE);title.setTypeface(null,1);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
    info=a.text("",15,MUTED);info.setMaxLines(2);info.setEllipsize(TextUtils.TruncateAt.END);h.addView(sub,-1,d(24));h.addView(title,-1,d(72));h.addView(info,-1,d(49));
    LinearLayout acts=a.linear(0);acts.setGravity(Gravity.CENTER_VERTICAL);h.addView(acts,-1,d(49));
    Button watch=a.button("▶  Assistir",()->play(featured));watch.setBackground(a.focusBackground(0xff304c89));watch.setTextSize(17);acts.addView(watch,-2,d(44));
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
 List<Item> byPage(int n){
    List<Item> r=new ArrayList<>();for(Item i:items){if(!available(i))continue;
      if(n==1&&i.kind()!=1||n==2&&(i.kind()!=2||!i.facet.isEmpty())||n==7&&!i.facet.equals("Animes")||n==8&&!i.facet.equals("Doramas"))continue;
      if(n==4&&!saved(i))continue;
      if(n==5){if(filter==1&&i.kind()!=0||filter==2&&i.kind()!=1||filter==3&&i.kind()!=2||filter==4&&!i.facet.equals("Animes")||filter==5&&!i.facet.equals("Doramas"))continue;if(!i.searchKey.contains(query))continue;}
      if((n==1||n==2||n==7||n==8)&&!genre.equals("Todos")&&!genre.equals(i.c.group))continue;r.add(i);
    }r=uniqueTitles(r);
    if(sort.equals("Recentes")&&n!=5)r.sort(Comparator.comparing((Item i)->i.c.year).reversed().thenComparing(i->i.searchKey));
    return r;
 }
 void genrePicker(){TreeSet<String> categories=new TreeSet<>();for(Item i:items)if(page==1&&i.kind()==1||page==2&&i.kind()==2&&i.facet.isEmpty()||page==7&&i.facet.equals("Animes")||page==8&&i.facet.equals("Doramas"))categories.add(i.c.group);ArrayList<String> choices=new ArrayList<>();choices.add("Todos");choices.addAll(categories);new AlertDialog.Builder(a).setTitle("Filtrar por gênero").setItems(choices.toArray(new String[0]),(x,n)->{genre=choices.get(n);refresh();}).show();}
 void refresh(){
    if(results==null||details!=null)return;
    String state=pending.isEmpty()?(failed==0?"":"  •  "+failed+" fonte(s) indisponíveis"):"  •  Atualizando "+pending.size()+" fonte(s)…";
    if(page!=0){List<Item> list=byPage(page);summary.setText(list.size()+" títulos"+(!genre.equals("Todos")?"  •  "+genre:"")+state);
      if(gridCards!=null){gridCards.replace(list);return;}
      results.removeAllViews();grid(list);return;}
    List<Item> movies=byPage(1),series=byPage(2),anime=byPage(7),dorama=byPage(8);
    summary.setText(movies.size()+" filmes  •  "+(series.size()+anime.size()+dorama.size())+" séries, animes e doramas"+state);
    if(results.hasFocus()&&results.getChildCount()>0&&!pending.isEmpty())return; // don't steal D-pad focus during progressive loads.
    String focus=focusedKey();int y=scroll.getScrollY();results.removeAllViews();
    List<Item> resume=new ArrayList<>(),live=new ArrayList<>(),dated=new ArrayList<>();
    for(Item i:items)if(available(i)){if(a.settings.getLong("pos:"+i.key,0)>0)resume.add(i);if(i.kind()==0)live.add(i);else if(!i.c.year.isEmpty())dated.add(i);}
    if(featured==null||!available(featured)){Item next=!movies.isEmpty()?movies.get(0):!series.isEmpty()?series.get(0):!live.isEmpty()?live.get(0):null;if(next!=null)update(next);else title.setText(pending.isEmpty()?"Nenhum título disponível":"Carregando catálogo…");}
    resume.sort((x,z)->Long.compare(a.settings.getLong("at:"+z.key,0),a.settings.getLong("at:"+x.key,0)));dated.sort((x,z)->z.c.year.compareTo(x.c.year));
    row("Continuar assistindo",resume,false,0);row("Sua TV ao vivo",live,true,3);
    row("Lançamentos",uniqueTitles(dated),false,1);row("Filmes",movies,false,1);row("Séries",series,false,2);row("Animes",anime,false,7);row("Doramas",dorama,false,8);row("Minha Lista",byPage(4),false,4);
    if(items.isEmpty()&&pending.isEmpty())label("Não foi possível carregar o catálogo. Em Perfil, atualize as fontes.");
    scroll.post(()->{if(page==0&&details==null){scroll.scrollTo(0,y);restoreFocus(results,focus);}});
 }
 String focusedKey(){View focus=a.getCurrentFocus();return focus!=null&&focus.getTag() instanceof Item?((Item)focus.getTag()).key:"";}
 boolean restoreFocus(View v,String key){if(key.isEmpty())return false;if(v.getTag() instanceof Item&&((Item)v.getTag()).key.equals(key))return v.requestFocus();if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(restoreFocus(g.getChildAt(i),key))return true;}return false;}
 void label(String s){TextView t=a.text(s,18,MUTED);t.setPadding(0,d(6),0,d(6));results.addView(t,-1,d(49));}
 int columns(){int width=(int)(a.getResources().getDisplayMetrics().widthPixels/a.getResources().getDisplayMetrics().density)-196;return Math.max(2,Math.min(7,width/126));}
 int gridHeight(){int height=(int)(a.getResources().getDisplayMetrics().heightPixels/a.getResources().getDisplayMetrics().density);return d(Math.max(135,height-(page==5?220:135)));}
 void grid(List<Item> list){
    gridView=new RecyclerView(a);gridView.setLayoutManager(new GridLayoutManager(a,columns()));gridView.setClipToPadding(false);gridView.setPadding(d(3),d(3),d(5),d(3));gridView.setItemAnimator(null);
    gridCards=new Cards(list,true,false,false);gridView.setAdapter(gridCards);results.addView(gridView,-1,gridHeight());
 }
 void row(String s,List<Item> list,boolean wide,int target){
    if(list==null||list.isEmpty())return;
    LinearLayout h=a.linear(0);h.setGravity(Gravity.CENTER_VERTICAL);results.addView(h,-1,d(48));TextView t=a.text(s,22,WHITE);t.setTypeface(null,1);h.addView(t,new LinearLayout.LayoutParams(0,-1,1));
    Button more=a.button("Ver tudo  ›",()->go(target));more.setTextSize(13);h.addView(more,-2,d(34));
    RecyclerView v=new RecyclerView(a);v.setLayoutManager(new LinearLayoutManager(a,0,false));v.setAdapter(new Cards(list,false,wide,target==0&&details==null));v.setItemAnimator(null);v.setClipToPadding(false);v.setPadding(d(3),0,d(4),0);results.addView(v,-1,d(wide?122:200));
 }
 class Holder extends RecyclerView.ViewHolder{
    ImageView pic;TextView name,flag;ProgressBar bar;
    Holder(FrameLayout f){super(f);f.setFocusable(true);f.setClickable(true);f.setClipToOutline(true);
       pic=new ImageView(a);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);f.addView(pic,-1,-1);
       name=a.text("",16,WHITE);name.setTypeface(null,1);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.BOTTOM);name.setPadding(d(8),0,d(8),d(10));name.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00111722,0x00111722,0xf0111722}));f.addView(name,-1,-1);
       flag=a.text("",11,WHITE);flag.setPadding(d(5),0,d(5),0);f.addView(flag,new FrameLayout.LayoutParams(-2,d(22),Gravity.TOP|Gravity.LEFT));
       bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));f.addView(bar,new FrameLayout.LayoutParams(-1,d(5),Gravity.BOTTOM));
       f.setBackground(a.shape(CARD,0,10));f.setOnFocusChangeListener((v,on)->{float z=on?1.045f:1;v.animate().scaleX(z).scaleY(z).setDuration(120).start();f.setElevation(on?d(7):0);f.setForeground(on?a.shape(0,ACCENT,10):null);name.setTextColor(on?WHITE:0xffe3eaf0);if(on&&details==null&&page==0&&f.getTag() instanceof Item)update((Item)f.getTag());});
    }
 }
 class Cards extends RecyclerView.Adapter<Holder>{
    List<Item> list;final boolean grid,wide,direct;
    Cards(List<Item> l,boolean g,boolean w,boolean direct){list=l;grid=g;wide=w;this.direct=direct;setHasStableIds(true);}
    void replace(List<Item> l){list=l;notifyDataSetChanged();}
    public long getItemId(int pos){return java.util.UUID.fromString(list.get(pos).key.substring(2)).getMostSignificantBits();}
    public int getItemCount(){return list.size();}
    public Holder onCreateViewHolder(ViewGroup parent,int type){FrameLayout f=new FrameLayout(a);RecyclerView.LayoutParams p=new RecyclerView.LayoutParams(grid?-1:d(wide?190:129),d(wide?110:187));p.setMargins(d(5),d(5),d(5),d(5));f.setLayoutParams(p);return new Holder(f);}
    public void onBindViewHolder(Holder h,int pos){Item i=list.get(pos);h.itemView.setTag(i);h.name.setText(details!=null&&i.groupKey.equals(details.groupKey)?i.c.name:i.label());h.pic.setScaleType(i.kind()==0?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP);image(h.pic,i.c.logo);
      h.flag.setText(i.kind()==0?" AO VIVO ":saved(i)?" ✓ ":"");h.flag.setVisibility(i.kind()==0||saved(i)?View.VISIBLE:View.GONE);h.flag.setBackground(a.shape(i.kind()==0?0xffb32942:0xff304c89,0,4));
      long total=a.settings.getLong("dur:"+i.key,0),elapsed=a.settings.getLong("pos:"+i.key,0);h.bar.setVisibility(total>0&&elapsed>0?View.VISIBLE:View.GONE);h.bar.setProgress((int)Math.min(100,100*elapsed/Math.max(1,total)));
      h.itemView.setOnClickListener(v->{if(direct||i.kind()==0||details!=null&&i.groupKey.equals(details.groupKey))play(i);else detail(i);});
      h.itemView.setOnLongClickListener(v->{toggle(i);changed();int p=h.getBindingAdapterPosition();if(p!=RecyclerView.NO_POSITION)notifyItemChanged(p);return true;});
    }
    @Override public void onViewRecycled(Holder h){h.pic.setTag(null);h.pic.setImageDrawable(null);super.onViewRecycled(h);}
 }
 List<Item> episodes(Item i){return i.kind()==2?new ArrayList<>(seriesIndex.getOrDefault(i.groupKey,Collections.singletonList(i))):Collections.emptyList();}
 void detail(Item i){
    if(i==null)return;details=i;gridView=null;gridCards=null;feed.removeAllViews();hero();update(i);summary=a.text("",14,MUTED);feed.addView(summary,-1,d(34));results=a.linear(1);feed.addView(results);
    List<Item> ep=episodes(i);if(i.kind()==2){summary.setText(ep.size()+" episódios disponíveis");row("Episódios",ep,true,page);}List<Item> similar=new ArrayList<>();for(Item x:items)if(x.kind()==i.kind()&&x.c.group.equals(i.c.group)&&!x.groupKey.equals(i.groupKey)&&available(x))similar.add(x);row("Você também pode gostar",uniqueTitles(similar),false,page);scroll.scrollTo(0,0);save.requestFocus();
 }
 void play(Item i){
    if(i==null||!available(i))return;
    if(i.kind()==0){live(false);a.section="channels";a.group="Todos";a.favoriteMode=false;a.search.setText("");a.renderGroups();a.renderChannels();int n=-1;for(int p=0;p<a.visible.size();p++)if(Unified.liveKey(a.visible.get(p)).equals(Unified.liveKey(i.c))){n=p;break;}if(n>=0){a.rows.setSelection(n);a.openPlayer(n);a.expand(true);}}
    else{if(a.playing)a.closePlayer();a.home.setVisibility(View.GONE);vod=new Vod(this);vod.start(i);}
 }
}
