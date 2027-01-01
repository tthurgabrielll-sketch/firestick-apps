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

// Catálogo sob demanda: a navegação independe da disponibilidade de cada fonte.
final class Lounge {
 final MainActivity a;
 final FrameLayout layer;
 final LinearLayout shell,nav,feed;
 final ScrollView scroll;
 final ExecutorService jobs=Executors.newFixedThreadPool(2),images=Executors.newFixedThreadPool(3);
 final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<String,Bitmap>(8192){
    protected int sizeOf(String key,Bitmap b){return b.getByteCount()/1024+1;}
 };
 final Map<Integer,List<Item>> data=new LinkedHashMap<>();
 final Set<Integer> pending=new HashSet<>();
 final String[] tabs={"Início","Filmes","Séries","Canais ao Vivo","Minha Lista","Buscar","Perfil"};
 final int[] order={13,14,1,8,9,11,12,3,5,6,7,0,2,4,10,15};
 int page=0,filter=0;String query="";
 Item featured,details;
 ImageView art;TextView title,sub,info;Button save;
 LinearLayout results;
 View returnFocus;
 Vod vod;
 static class Item{
   final int index; final M3u.Channel c;final String key;
   Item(int i,M3u.Channel value){index=i;c=value;key=i+"."+java.util.UUID.nameUUIDFromBytes((c.name+"|"+c.id).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   int kind(){return Catalog.kind(Catalog.PICKS[index]);}
   String series(){return c.name.replaceFirst("(?i)\\s*[-–:]?\\s*(?:S\\d{1,3}\\s*E\\d+|T\\d+\\s*E\\d+|\\d+x\\d+|epis[oó]dio\\s*\\d+).*","").trim();}
 }
 Lounge(MainActivity m){
    a=m;layer=new FrameLayout(a);layer.setBackgroundColor(BG);shell=a.linear(1);layer.addView(shell,-1,-1);
    nav=a.linear(0);nav.setGravity(Gravity.CENTER_VERTICAL);nav.setPadding(d(16),0,d(16),0);
    shell.addView(nav,-1,d(55));
    TextView mark=a.text("◢ A CABO",19,ACCENT);mark.setTypeface(null,1);nav.addView(mark,new LinearLayout.LayoutParams(0,-1,1.6f));
    for(int i=0;i<tabs.length;i++){int k=i;Button b=a.button(tabs[i],()->go(k));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);b.setSingleLine();b.setTextSize(14);nav.addView(b,new LinearLayout.LayoutParams(0,d(39),i==3?1.7f:i==4?1.45f:1f));}
    scroll=new ScrollView(a);feed=a.linear(1);feed.setPadding(d(22),0,d(22),d(24));scroll.addView(feed);shell.addView(scroll,-1,-1);
    a.root.addView(layer,-1,-1);if(!a.getIntent().getBooleanExtra("live",false))go(0);
 }
 int d(int v){return a.dp(v);}
 void stop(){images.shutdownNow();jobs.shutdownNow();if(vod!=null)vod.close();}
 void live(){layer.setVisibility(View.GONE);a.home.setVisibility(View.VISIBLE);a.rows.requestFocus();}
 void show(){if(a.playing)a.closePlayer();layer.setVisibility(View.VISIBLE);layer.bringToFront();go(0);}
 boolean visible(){return layer.getVisibility()==View.VISIBLE;}
 void go(int n){
    if(n==3){live();return;}
    if(n==6){new AlertDialog.Builder(a).setTitle("Perfil local • A Cabo").setItems(new String[]{"Central de atualizações","Fontes e listas","Limpar progresso"},(x,i)->{
      if(i==0)a.central();else if(i==1){live();a.section="lists";a.family="Todas";a.search.setText("");a.renderFamilies();a.renderPaths();}
      else new AlertDialog.Builder(a).setMessage("Apagar o progresso salvo neste aparelho?").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(v,w)->{for(String k:a.settings.getAll().keySet())if(k.startsWith("pos:")||k.startsWith("dur:"))a.settings.edit().remove(k).apply();go(page);}).show();
    }).show();return;}
    page=n;details=null;featured=null;feed.removeAllViews();scroll.scrollTo(0,0);
    for(int i=1;i<nav.getChildCount();i++)((Button)nav.getChildAt(i)).setTextColor(i==n+1?ACCENT:WHITE);
    nav.getChildAt(n+1).requestFocus();
    if(n==5){
      EditText e=new EditText(a);e.setSingleLine();e.setHint("Buscar título ou categoria");e.setText(query);e.setTextColor(WHITE);feed.addView(e,-1,d(48));
      LinearLayout f=a.linear(0);feed.addView(f);for(int j=0;j<4;j++){int z=j;f.addView(a.button(new String[]{"Tudo","Ao vivo","Filmes","Séries"}[j],()->{filter=z;refresh();}));}
      e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int x,int y,int z){} public void afterTextChanged(Editable e){} public void onTextChanged(CharSequence s,int x,int y,int z){query=s.toString().trim().toLowerCase(Locale.ROOT);refresh();}});
    }else if(n!=4)hero();
    results=a.linear(1);feed.addView(results);
    for(int i:order)if((n==0&&(i==13||i==14||i==1||i==8))||n==5||n==4||n==Catalog.kind(Catalog.PICKS[i])&&n!=0||hasSaved(i))fetch(i);refresh();
 }
 boolean hasSaved(int i){for(String k:a.settings.getAll().keySet())if(k.startsWith("fav:"+i+".")||k.startsWith("pos:"+i+"."))return true;return false;}
 void fetch(int i){
    if(data.containsKey(i)||!pending.add(i))return;
    jobs.execute(()->{List<Item> items=new ArrayList<>();
      try{String p=Catalog.PICKS[i];List<M3u.Channel> channels=a.catalog.load(p,false).channels;a.hub.apply(p,channels);
        for(M3u.Channel c:channels)items.add(new Item(i,c));
      }catch(Exception ignored){}
      a.ui.post(()->{if(a.destroyed)return;pending.remove(i);if(!items.isEmpty())data.put(i,items);
        if(details==null&&visible()&&vod==null){if(results.hasFocus()){results.postDelayed(this::refreshWhenIdle,800);return;}refresh();}
      });
    });
 }
 void refreshWhenIdle(){if(a.destroyed||details!=null||!visible()||vod!=null)return;if(results.hasFocus()){results.postDelayed(this::refreshWhenIdle,1500);return;}refresh();}
 void image(ImageView view,String url){
    view.setImageDrawable(null);view.setTag(url);if(!url.startsWith("https://")||images.isShutdown())return;
    Bitmap hit=cache.get(url);if(hit!=null){view.setImageBitmap(hit);return;}
    images.execute(()->{if(!url.equals(view.getTag()))return;
      try{HttpURLConnection h=Catalog.connect(url);h.setConnectTimeout(4500);h.setReadTimeout(4500);byte[] b;
        try{b=Catalog.read(h.getInputStream(),3000000);}finally{h.disconnect();}
        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(b,0,b.length,opt);
        opt.inJustDecodeBounds=false;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>780)opt.inSampleSize*=2;
        Bitmap bit=BitmapFactory.decodeByteArray(b,0,b.length,opt);if(bit!=null){cache.put(url,bit);a.ui.post(()->{if(url.equals(view.getTag()))view.setImageBitmap(bit);});}
      }catch(Exception ignored){}
    });
 }
 void hero(){
    FrameLayout frame=new FrameLayout(a);frame.setBackground(a.shape(0xff153949,0,14));frame.setClipToOutline(true);
    feed.addView(frame,-1,d(202));art=new ImageView(a);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    frame.addView(art,new FrameLayout.LayoutParams(a.getResources().getDisplayMetrics().widthPixels*3/5,-1,Gravity.RIGHT));
    LinearLayout h=a.linear(1);h.setPadding(d(20),d(13),d(8),0);h.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff112337,0xf5112337,0x16112337}));frame.addView(h,-1,-1);
    sub=a.text("A CABO",14,ACCENT);title=a.text("Carregando destaques…",26,WHITE);title.setTypeface(null,1);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
    info=a.text("",15,WHITE);info.setMaxLines(2);h.addView(sub,-1,d(24));h.addView(title,-1,d(48));h.addView(info,-1,d(49));
    LinearLayout acts=a.linear(0);h.addView(acts,-1,d(46));
    acts.addView(a.button("▶  Assistir",()->play(featured)));
    if(details==null)acts.addView(a.button("Mais informações",()->detail(featured)));
    save=a.button("+ Minha Lista",()->{if(featured!=null){toggle(featured);update(featured);}});acts.addView(save);
 }
 boolean saved(Item i){return a.settings.getBoolean("fav:"+i.key,false);}
 void toggle(Item i){a.settings.edit().putBoolean("fav:"+i.key,!saved(i)).apply();Toast.makeText(a,saved(i)?"Salvo em Minha Lista":"Removido",0).show();}
 void update(Item i){featured=i;title.setText(i.c.name);sub.setText((i.kind()==0?"●  AO VIVO":i.kind()==1?"FILME":"SÉRIE")+"    /    "+Catalog.TITLES[i.index]);info.setText(i.c.group+"   "+i.c.year+"   "+i.c.rating+(i.c.synopsis.isEmpty()?"":"\n"+i.c.synopsis));save.setText(saved(i)?"✓ Minha Lista":"+ Minha Lista");image(art,i.c.logo);}
 void refresh(){
    results.removeAllViews();List<Item> all=new ArrayList<>(),resume=new ArrayList<>(),live=new ArrayList<>(),savedList=new ArrayList<>();
    for(int i:order)for(Item it:data.getOrDefault(i,Collections.emptyList())){
      if(page==1||page==2){if(it.kind()!=page)continue;}
      if(page==5&&((filter!=0&&filter-1!=it.kind())||!(it.c.name+" "+it.c.group).toLowerCase(Locale.ROOT).contains(query)))continue;
      if(saved(it)||it.kind()==0&&a.favorites.contains(a.channelKey(it.c)))savedList.add(it);
      if(a.settings.getLong("pos:"+it.key,0)>0)resume.add(it);
      if(it.kind()==0)live.add(it);else all.add(it);
    }
    if(page==4||page==5){if(page==4)all=savedList;else all.addAll(live);if(all.isEmpty())label("Nenhum título nesta seleção");else grid(all);return;}
    if(!all.isEmpty()||!live.isEmpty()){if(featured==null)update(!all.isEmpty()?all.get(0):live.get(0));}else title.setText(pending.isEmpty()?"Escolha uma fonte em Perfil":"Carregando destaques…");
    resume.sort((x,y)->Long.compare(a.settings.getLong("at:"+y.key,0),a.settings.getLong("at:"+x.key,0)));
    row("Continuar assistindo",resume);row("Canais ao vivo agora",live);
    if(!all.isEmpty()){
      List<Item> dated=new ArrayList<>();for(Item x:all)if(x.c.year.matches("[0-9]{4}"))dated.add(x);
      dated.sort((x,y)->y.c.year.compareTo(x.c.year));row("Lançamentos",dated);
      String genre=resume.isEmpty()?all.get(0).c.group:resume.get(0).c.group;
      Map<String,List<Item>> genres=new LinkedHashMap<>();
      for(Item i:all)genres.computeIfAbsent(i.c.group,k->new ArrayList<>()).add(i);
      row("Recomendados para você",genres.remove(genre));
      for(int i:order)if(data.containsKey(i)&&Catalog.kind(Catalog.PICKS[i])>0&&(page==0||Catalog.kind(Catalog.PICKS[i])==page))row(Catalog.TITLES[i],data.get(i));
      int count=0;for(String g:genres.keySet()){if(count++>=6)break;row(g,genres.get(g));}
    }
 }
 void label(String s){TextView t=a.text(s,18,WHITE);t.setTypeface(null,1);results.addView(t,-1,d(42));}
 void grid(List<Item> list){
    RecyclerView v=new RecyclerView(a);v.setLayoutManager(new GridLayoutManager(a,4));v.setAdapter(new Cards(list));results.addView(v,-1,Math.max(d(170),a.getResources().getDisplayMetrics().heightPixels-d(page==5?178:75)));
 }
 void row(String s,List<Item> list){
    if(list==null||list.isEmpty())return;label(s);RecyclerView v=new RecyclerView(a);v.setLayoutManager(new LinearLayoutManager(a,0,false));v.setAdapter(new Cards(list));v.setClipToPadding(false);results.addView(v,-1,d(117));
 }
 class Holder extends RecyclerView.ViewHolder{
    ImageView pic;TextView name,flag;ProgressBar bar;
    Holder(FrameLayout f){super(f);f.setFocusable(true);f.setClickable(true);f.setClipToOutline(true);f.setElevation(d(3));
       pic=new ImageView(a);pic.setScaleType(ImageView.ScaleType.CENTER_CROP);f.addView(pic,-1,-1);
       name=a.text("",14,WHITE);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.BOTTOM);name.setPadding(d(8),0,d(8),d(7));name.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00000000,0xf008101e}));f.addView(name,-1,-1);
       flag=a.text("",11,WHITE);f.addView(flag,new FrameLayout.LayoutParams(-2,d(20),Gravity.TOP));
       bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);f.addView(bar,new FrameLayout.LayoutParams(-1,d(6),Gravity.BOTTOM));
       f.setBackground(a.shape(CARD,0,10));f.setOnFocusChangeListener((v,on)->{float z=on?1.045f:1;v.animate().scaleX(z).scaleY(z).setDuration(130).start();f.setForeground(on?a.shape(0,ACCENT,10):null);name.setTextColor(on?ACCENT:WHITE);if(on&&details==null&&page<3&&f.getTag() instanceof Item)update((Item)f.getTag());});
    }
 }
 class Cards extends RecyclerView.Adapter<Holder>{
    List<Item> list;Cards(List<Item> l){list=l;}
    public int getItemCount(){return list.size();}
    public Holder onCreateViewHolder(ViewGroup parent,int type){FrameLayout f=new FrameLayout(a);RecyclerView.LayoutParams p=new RecyclerView.LayoutParams(type==1?-1:d(184),d(104));p.setMargins(d(5),d(5),d(5),d(5));f.setLayoutParams(p);return new Holder(f);}
    public int getItemViewType(int p){return (page==4||page==5)&&details==null?1:0;}
    public void onBindViewHolder(Holder h,int pos){Item i=list.get(pos);h.itemView.setTag(i);h.name.setText(i.c.name);image(h.pic,i.c.logo);
      h.flag.setText(i.kind()==0?" ● AO VIVO ":saved(i)?" ✓ ":"");h.flag.setBackgroundColor(i.kind()==0?0xffb42645:0xff165f65);
      long total=a.settings.getLong("dur:"+i.key,0),elapsed=a.settings.getLong("pos:"+i.key,0);
      h.bar.setVisibility(total>0&&elapsed>0?View.VISIBLE:View.GONE);h.bar.setProgress((int)(100*elapsed/Math.max(1,total)));
      h.itemView.setOnClickListener(v->{if(i.kind()==0||details!=null&&i.series().equals(details.series()))play(i);else detail(i);});
      h.itemView.setOnLongClickListener(v->{toggle(i);if(page==4&&details==null)refresh();else notifyItemChanged(pos);return true;});
    }
 }
 List<Item> episodes(Item i){List<Item> ep=new ArrayList<>();if(i.kind()==2)for(Item x:data.get(i.index))if(x.series().equalsIgnoreCase(i.series()))ep.add(x);return ep;}
 void detail(Item i){
    if(i==null)return;details=i;feed.removeAllViews();hero();update(i);results=a.linear(1);feed.addView(results);
    row("Episódios",episodes(i));List<Item> similar=new ArrayList<>();for(Item x:data.get(i.index))if(x.c.group.equals(i.c.group)&&!x.series().equals(i.series()))similar.add(x);row("Conteúdos semelhantes",similar);scroll.scrollTo(0,0);save.requestFocus();
 }
 void play(Item i){
    if(i==null)return;
    if(i.kind()==0){live();a.generation++;a.selectedPath=Catalog.PICKS[i.index];a.catalog.lastPath(a.selectedPath);a.section="channels";a.group="Todos";a.favoriteMode=false;a.search.setText("");a.all=new ArrayList<>();for(Item x:data.get(i.index))a.all.add(x.c);a.renderGroups();a.renderChannels();int n=a.visible.indexOf(i.c);a.rows.setSelection(n);a.openPlayer(n);a.expand(true);}
    else{vod=new Vod(this);vod.start(i);}
 }
}
