package com.acabo.tv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.*;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public final class MainActivity extends Activity {
    static final int BG=0xff080d14, PANEL=0xff131e2a, CARD=0xff1a2937, WHITE=0xfff2f7f8, MUTED=0xffaabec6, ACCENT=0xff69e4d0;
    static boolean crashLoggerInstalled;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService io=Executors.newSingleThreadExecutor();
    Catalog catalog; Availability availability; boolean unifiedLive; List<M3u.Channel> unifiedChannels=new ArrayList<>(); LinearLayout home, body; FrameLayout root; TextView heading,status; EditText search;
    ListView rail, rows; List<String> paths=new ArrayList<>(), groups=new ArrayList<>(), currentPaths=new ArrayList<>();
    List<M3u.Channel> all=new ArrayList<>(), visible=new ArrayList<>(), playingList=new ArrayList<>();
    Set<String> favorites,excludedDefaults; android.content.SharedPreferences settings;
    String selectedPath="countries/br.m3u", group="Todos", section="channels", family="Todas";
    volatile int generation=0; int current=-1, stream=0, retry=0; boolean playing=false, favoriteMode=false, confirmedOnly=false;volatile boolean destroyed=false;
    PlayerView playerView; ExoPlayer player; TextView overlay; FrameLayout video; Runnable timeout, retryTask, hideOverlay;
    int playbackToken=0;long tuneDeadline=0;final Set<String> autoTried=new HashSet<>();
    @Override public void onCreate(Bundle b){super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Record fatal class without URLs/credentials and delegate normally to Android's handler.
        final Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        if(previous!=null&&!crashLoggerInstalled){crashLoggerInstalled=true;Context app=getApplicationContext();Thread.setDefaultUncaughtExceptionHandler((thread,error)->{try{StackTraceElement[] stack=error.getStackTrace();String message=error.getClass().getSimpleName()+(stack.length==0?"":" — "+stack[0].getClassName()+"."+stack[0].getMethodName());android.util.Log.e("ACabo","Fatal "+message);app.getSharedPreferences("preferences",0).edit().putString("lastFatal",message).commit();}catch(Throwable ignored){}previous.uncaughtException(thread,error);});}
        immersive();catalog=new Catalog(this);settings=getSharedPreferences("preferences",0);
        favorites=new HashSet<>(settings.getStringSet("favorites",new HashSet<>()));excludedDefaults=new HashSet<>(settings.getStringSet("excludedDefaults",new HashSet<>()));availability=new Availability(this);
        hub=new Hub(this);selectedPath=catalog.lastPath();build();try{paths=catalog.localPaths();}catch(Exception ignored){} try{if(!fixtureMode())RefreshJob.schedule(this);else{android.app.job.JobScheduler scheduler=(android.app.job.JobScheduler)getSystemService(Context.JOB_SCHEDULER_SERVICE);if(scheduler!=null)scheduler.cancel(RefreshJob.ID);}}catch(RuntimeException ex){android.util.Log.w("ACabo","Agendamento indisponível",ex);}if(getIntent().getBooleanExtra("live",false))load(selectedPath,false);else{unifiedLive=true;selectedPath="unified/live";}lounge=new Lounge(this);
    }
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    boolean compact(){return getResources().getConfiguration().screenWidthDp<760;}
    boolean expansive(){return getResources().getConfiguration().screenWidthDp>=1100;}
    int dp(int d){return (int)(d*getResources().getDisplayMetrics().density+0.5f);}
    LinearLayout linear(int orient){LinearLayout l=new LinearLayout(this);l.setOrientation(orient);return l;}
    TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    GradientDrawable shape(int fill,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(2),stroke);return g;}
    StateListDrawable focusBackground(int color){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},shape(0xff244b48,ACCENT,10));d.addState(new int[]{android.R.attr.state_pressed},shape(0xff244b48,ACCENT,10));d.addState(new int[]{},shape(color,0,10));return d;}
    Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setTextSize(compact()?13:16);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setAllCaps(false);b.setFocusable(true);b.setBackground(focusBackground(PANEL));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(9),0,dp(9),0);b.setOnClickListener(v->r.run());return b;}
    void addTop(LinearLayout bar,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(42));p.setMargins(dp(compact()?5:8),0,0,0);bar.addView(b,p);}
    boolean full,forcedHls;long lastZap;volatile boolean background;
    FrameLayout anchor;
    TextView now,detail;
    View previous;
    String playingPath="",activeUrl="",resolution="";
    List<M3u.Stream> candidates=Collections.emptyList(); M3u.Stream activeCandidate;final Set<String> attemptedSources=new HashSet<>();
    final ExecutorService directory=Executors.newSingleThreadExecutor();
    void layoutVideo(){
        if(video==null)return;
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,-1);
        if(!full){
            if(anchor.getWidth()==0)return;
            int[] xy=new int[2], origin=new int[2];
            anchor.getLocationInWindow(xy);root.getLocationInWindow(origin);
            p.width=anchor.getWidth();p.height=anchor.getHeight();
            p.leftMargin=xy[0]-origin[0];p.topMargin=xy[1]-origin[1];
        }
        video.setLayoutParams(p);
    }
    void expand(boolean value){
        if(!playing)return;
        full=value;video.setClipToOutline(!value);android.util.Log.i("ACabo","Fullscreen "+full);video.setFocusable(full);
        if(full)previous=getCurrentFocus();
        home.setVisibility(full?View.INVISIBLE:View.VISIBLE);
        layoutVideo();
        if(full){video.requestFocus();showOverlay(player==null?"OK para reconectar":"Em reprodução",true);}
        else{overlay.setVisibility(View.GONE);if(section.equals("channels")&&visible==playingList){rows.setSelection(current);rows.requestFocus();}else if(previous==null||!previous.requestFocus())rows.requestFocus();}
    }
    Button picture;
    final String[] labels={"Preencher","Original","Zoom +","Esticar"};
    String imageKey(){return "image:"+channelKey(playingList.get(current));}
    void setPicture(boolean cycle){
        if(!playing||playerView==null)return;
        int mode=settings.getInt(imageKey(),0);
        if(cycle){mode=(mode+1)%4;settings.edit().putInt(imageKey(),mode).apply();}
        playerView.setResizeMode(mode==1?androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT:
            mode==3?androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL:androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        float factor=mode==2?1.34f:1f;
        playerView.setScaleX(factor);playerView.setScaleY(factor);
        picture.setText(labels[mode]);
        if(cycle)android.util.Log.i("ACabo","Picture "+mode);if(cycle)showOverlay("Imagem  ·  "+labels[mode],true);
    }
    void preview(){
        LinearLayout side=linear(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,-1,compact()?1.16f:1.62f);
        sp.leftMargin=dp(compact()?9:18);body.addView(side,sp);
        anchor=new FrameLayout(this){
            protected void onMeasure(int w,int h){
                int height=Math.min(MeasureSpec.getSize(w)*9/16,Math.max(dp(64),side.getHeight()-dp(104)));
                if(side.getHeight()==0)height=MeasureSpec.getSize(w)*9/16;
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
            }
        };
        side.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{if(b-t!=ob-ot)v.post(()->anchor.requestLayout());});
        side.addView(anchor,new LinearLayout.LayoutParams(-1,-2));
        anchor.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff1d4545,0xff17302f,0xff0a151d}));
        TextView empty=text("Selecione um canal",18,MUTED);empty.setGravity(Gravity.CENTER);anchor.addView(empty,new FrameLayout.LayoutParams(-1,-1));
        anchor.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{if(!full)layoutVideo();});
        detail=text("TV AO VIVO",12,ACCENT);detail.setSingleLine();detail.setTypeface(null,Typeface.BOLD);
        side.addView(detail,new LinearLayout.LayoutParams(-1,dp(28)));
        now=text("A Cabo",compact()?21:27,WHITE);now.setTypeface(null,Typeface.BOLD);now.setSingleLine();now.setEllipsize(TextUtils.TruncateAt.END);
        side.addView(now,new LinearLayout.LayoutParams(-1,dp(35)));
        Button big=button("Tela cheia",()->{if(playing)expand(true);else rows.requestFocus();});big.setBackground(focusBackground(0xff24534d));
        LinearLayout controls=linear(LinearLayout.HORIZONTAL);
        side.addView(controls,new LinearLayout.LayoutParams(-1,dp(40)));
        controls.addView(big,new LinearLayout.LayoutParams(0,-1,1));
        picture=button("Imagem",()->setPicture(true));
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,-1,1);pp.leftMargin=dp(8);controls.addView(picture,pp);
        if(!compact()){Button quality=button("Qualidade",this::qualityDialog);LinearLayout.LayoutParams qp=new LinearLayout.LayoutParams(0,-1,1);qp.leftMargin=dp(8);controls.addView(quality,qp);}
    }
    Hub hub;
    boolean syncing,notified;
    final ExecutorService updates=Executors.newSingleThreadExecutor();
    boolean resync;
    boolean autoPending,automaticTuning,frameReady;int autoAttempts;
    boolean scanScheduled;
    final Runnable scanTask=new Runnable(){public void run(){scanScheduled=false;if(!destroyed&&!background){if(unifiedLive&&home.getVisibility()==View.VISIBLE&&!full&&(!playing||frameReady))availability.scan(unifiedChannels);if(availability.tick())healthChanged();scanScheduled=true;ui.postDelayed(this,12000);}}};
    final Runnable healthRender=()->{if(!destroyed&&home.getVisibility()==View.VISIBLE&&!full&&section.equals("channels")){renderChannels();updateCount();}if(this.lounge!=null)this.lounge.healthRefresh();};
    void healthChanged(){ui.removeCallbacks(healthRender);ui.postDelayed(healthRender,350);}
    void updateCount(){status.setText(visible.isEmpty()?"Nenhum canal disponível":visible.size()+" canais"+(confirmedOnly?" confirmados":""));}

    final Runnable startupSync=()->{if(!destroyed&&!background)sync(false);};
    void scheduleScan(){if(!scanScheduled){scanScheduled=true;ui.postDelayed(scanTask,6000);}}
    void requestAutoTune(){if(playing||getIntent().getBooleanExtra("live",false))return;autoAttempts=0;autoTried.clear();autoPending=true;maybeAutoTune();}
    void cancelAutoTune(){autoPending=false;automaticTuning=false;}
    void maybeAutoTune(){if(!autoPending||playing||background||destroyed||!unifiedLive||!section.equals("channels")||home.getVisibility()!=View.VISIBLE||visible.isEmpty())return;
      int pos=-1;for(int i=0;i<visible.size();i++)if(!autoTried.contains(channelKey(visible.get(i)))){pos=i;break;}
      if(pos<0||autoAttempts>=8){autoPending=false;return;}
      autoPending=false;automaticTuning=true;autoAttempts++;autoTried.add(channelKey(visible.get(pos)));rows.requestFocusFromTouch();rows.setSelection(pos);android.util.Log.i("ACabo","AutoTune "+visible.get(pos).name);
      try{startPreview(pos);}catch(RuntimeException|LinkageError e){automaticTuning=false;closePlayer();detail.setText("Não foi possível sintonizar");}
    }
    void updateUnifiedLive(List<M3u.Channel> values){unifiedChannels=new ArrayList<>(values);if(unifiedLive){all=unifiedChannels;if(section.equals("channels")&&home.getVisibility()==View.VISIBLE){if(!group.equals("Todos")&&!all.stream().anyMatch(c->c.group.equals(group)))group="Todos";renderGroups();renderChannels();status.setText(visible.isEmpty()?"Carregando canais…":visible.size()+" canais disponíveis");maybeAutoTune();scheduleScan();}}}
    void showUnifiedLive(){generation++;unifiedLive=true;selectedPath="unified/live";section="channels";favoriteMode=false;group="Todos";search.setText("");all=unifiedChannels;renderGroups();renderChannels();status.setText(visible.isEmpty()?"Carregando canais…":visible.size()+" canais disponíveis");scheduleScan();}
    boolean fixtureMode(){return (getApplicationInfo().flags&android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0&&getIntent().getBooleanExtra("fixture_mode",false);}
    void sync(boolean manual){
        if(fixtureMode())return;
        if(syncing){if(manual)Toast.makeText(this,"Verificando…",0).show();return;}
        syncing=true;
        if(manual)status.setText("Buscando atualizações…");
        updates.execute(()->{
            boolean changed=hub.refresh(manual);
            ui.post(()->{if(!destroyed&&(manual||changed)){if(unifiedLive&&lounge!=null){if(manual){availability.clear();lounge.refreshSources(true);}else if(changed)lounge.applyCentralRevision();}else load(selectedPath,manual);if(manual)fetchPaths(true);}});
            boolean ready=hub.check(manual);
            ui.post(()->{syncing=false;if(destroyed)return;
                if(resync){resync=false;sync(true);return;}
                if(background)return;
                if(ready&&!full&&!notified){notified=true;central();}
                else if(manual)Toast.makeText(this,(hub.prefs.getBoolean("offline",false)?"Central offline • ":"Central v"+hub.prefs.getInt("rev",0)+" • ")+hub.prefs.getString("app",""),1).show();
            });
        });
    }
    void diagnostic(){new Diagnostics(this).open();}
    int qualityMode(){return Math.max(0,Math.min(PlaybackFactory.QUALITY.length-1,settings.getInt("quality",0)));}
    void qualityDialog(){new AlertDialog.Builder(this).setTitle("Qualidade de vídeo").setSingleChoiceItems(PlaybackFactory.QUALITY,qualityMode(),(d,i)->{settings.edit().putInt("quality",i).apply();if(player!=null)PlaybackFactory.quality(player,i);if(lounge!=null&&lounge.vod!=null&&lounge.vod.player!=null)PlaybackFactory.quality(lounge.vod.player,i);d.dismiss();}).setNegativeButton("Fechar",null).show();}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(lounge!=null)lounge.trimMemory(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW);if(settings!=null&&level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW&&level!=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)settings.edit().putString("memoryNotice","Android solicitou redução de memória ("+level+")").apply();}
    @Override public void onLowMemory(){super.onLowMemory();if(lounge!=null)lounge.trimMemory(true);}

    void tuneDiagnostic(M3u.Channel c){confirmedOnly=false;if(playing)closePlayer();if(lounge!=null)lounge.live(false);String k=channelKey(c);for(int i=0;i<visible.size();i++)if(channelKey(visible.get(i)).equals(k)){rows.setSelection(i);openPlayer(i);return;}Toast.makeText(this,"Canal indisponível nesta lista",Toast.LENGTH_SHORT).show();}
    void central(){
        android.content.SharedPreferences h=hub.prefs;
        long checked=h.getLong("checked",0);
        String time=checked==0?"Ainda sem sincronização":android.text.format.DateFormat.format("dd/MM HH:mm",checked).toString();
        AlertDialog.Builder box=new AlertDialog.Builder(this).setTitle("A Cabo   /   Central")
          .setMessage("Aplicativo 2.5.1   ·   "+h.getString("app","Verificando…")+"\nCanais   ·   revisão "+h.getInt("rev",0)+"   ·   "+time+(h.getBoolean("offline",false)?"   ·   offline":"")+"\n\nÚltima falha neste aparelho\n"+settings.getString("problem","Nenhuma falha registrada")+"\n\nPara pedir uma correção, envie uma foto desta tela no chat.")
          .setNegativeButton("GitHub",(d,w)->tv.updates.Sources.edit(this,()->{
              if(syncing)resync=true;else sync(true);
          })).setNeutralButton("Atualizar agora",(d,w)->sync(true));
        if(!syncing&&hub.apk().exists())box.setPositiveButton("Instalar",(d,w)->updates.execute(()->{
            boolean ok=hub.ready();ui.post(()->{if(!destroyed&&!background){if(ok)hub.install(this);else sync(true);}});
        }));
        LinearLayout apps=linear(LinearLayout.VERTICAL);
        Button aoVivo=button("Ao Vivo • Navegador",()->{});
        Button beta=button("Navegador Voz • Beta original",()->{});
        apps.addView(aoVivo,new LinearLayout.LayoutParams(-1,dp(48)));
        apps.addView(beta,new LinearLayout.LayoutParams(-1,dp(48)));
        box.setView(apps);
        AlertDialog dialog=box.create();
        aoVivo.setOnClickListener(v->{dialog.dismiss();new BrowserAoVivo(this).open();});
        beta.setOnClickListener(v->{dialog.dismiss();new BrowserBeta(this).open();});
        dialog.show();
    }
    void problem(String path,String label,String reason){
        settings.edit().putString("problem",android.text.format.DateFormat.format("dd/MM HH:mm",System.currentTimeMillis())+"  ·  "+path+"\n"+label.replaceAll("(?i)(https?|rtsp)://[^ ]+","[fonte]")+"  ·  "+reason).apply();
    }
    Lounge lounge;
    void build(){
        root=new FrameLayout(this);root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TR_BL,new int[]{0xff0e1c25,BG,0xff080d14}));setContentView(root);
        home=linear(LinearLayout.VERTICAL);home.setPadding(dp(compact()?12:24),dp(compact()?8:15),dp(compact()?12:24),dp(8));root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=linear(LinearLayout.HORIZONTAL);top.setGravity(Gravity.CENTER_VERTICAL);home.addView(top,new LinearLayout.LayoutParams(-1,dp(49)));
        heading=text("TV ao vivo",compact()?23:30,WHITE);heading.setTypeface(null,Typeface.BOLD);top.addView(heading,new LinearLayout.LayoutParams(0,-1,1));
        addTop(top,button("Guia",()->new Guide(this).open()));
        addTop(top,button(compact()?"Grupos":"Categorias",this::chooseGroup));
        addTop(top,button("Favoritos",()->{cancelAutoTune();section="channels";favoriteMode=!favoriteMode;group="Todos";search.setText("");renderGroups();renderChannels();updateCount();rows.requestFocus();}));
        LinearLayout sub=linear(LinearLayout.HORIZONTAL);sub.setGravity(Gravity.CENTER_VERTICAL);home.addView(sub,new LinearLayout.LayoutParams(-1,dp(44)));
        search=new EditText(this);search.setSingleLine();search.setTextSize(16);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Buscar canais");search.setBackground(focusBackground(PANEL));search.setPadding(dp(12),0,dp(12),0);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        sub.addView(search,new LinearLayout.LayoutParams(0,dp(36),1));search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){ui.removeCallbacks(searchRender);ui.postDelayed(searchRender,120);}public void afterTextChanged(Editable e){}});
        body=linear(LinearLayout.HORIZONTAL);home.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        rail=new ListView(this);rail.setDivider(null);rail.setDividerHeight(dp(3));rail.setSelector(shape(0,ACCENT,8));rail.setDrawSelectorOnTop(true);rail.setItemsCanFocus(false);rail.setBackground(shape(PANEL,0,12));
        body.addView(rail,new LinearLayout.LayoutParams(dp(138),-1));
        rows=new ListView(this);rows.setId(View.generateViewId());rows.setDivider(null);rows.setDividerHeight(dp(5));rows.setSelector(shape(0,ACCENT,8));rows.setDrawSelectorOnTop(true);rows.setItemsCanFocus(false);rows.setScrollbarFadingEnabled(true);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1);rp.setMargins(0,0,0,0);body.addView(rows,rp);preview();heading.setSingleLine();heading.setEllipsize(TextUtils.TruncateAt.END);
        rail.setOnItemClickListener((p,v,pos,id)->{if(pos<0||pos>=groups.size())return;if(section.equals("lists")){family=groups.get(pos);renderPaths();}else{group=groups.get(pos);renderChannels();}rows.requestFocus();});
        rows.setOnItemClickListener((p,v,pos,id)->{if(section.equals("lists")){if(pos<0||pos>=currentPaths.size())return;String path=currentPaths.get(pos);if(Vip.PATH.equals(path))new Vip(this).menu();else choosePath(path);}else if(pos<visible.size())openPlayer(pos);});
        rows.setOnItemLongClickListener((p,v,pos,id)->{if(!section.equals("channels")||pos>=visible.size())return false;toggleFavorite(visible.get(pos));renderChannels();rows.invalidateViews();return true;});
        status=text("Carregando catálogo…",12,MUTED);status.setSingleLine();home.addView(status,new LinearLayout.LayoutParams(-1,dp(23)));
        renderGroups();renderChannels();rows.requestFocus();
    }
    void fetchPaths(boolean force){directory.submit(()->{try{List<String> p=catalog.paths(force);ui.post(()->{if(destroyed)return;paths=p;if(section.equals("lists")){renderFamilies();renderPaths();}});}catch(Exception e){ui.post(()->{if(!destroyed)status.setText("Não foi possível atualizar o índice de listas.");});}});}
    void choosePath(String path){
        if(Catalog.kind(path)>0){lounge.show();lounge.go(Catalog.kind(path));return;}
        section="channels";favoriteMode=false;group="Todos";search.setText("");load(path,false);
    }
    void load(String path,boolean force){
        if(path.equals("unified/live")){showUnifiedLive();if(lounge!=null)lounge.refreshSources(force);return;}unifiedLive=false;
        if(Vip.PATH.equals(path)){new Vip(this).menu();return;}
        final int g=++generation;selectedPath=path;catalog.lastPath(path);group="Todos";status.setText("Carregando "+nameOf(path)+"…");if(!path.equals(settings.getString("loadedPath",""))){all=new ArrayList<>();renderGroups();renderChannels();}
        io.submit(()->{if(g!=generation)return;try{Catalog.Result r=catalog.load(path,force);hub.apply(path,r.channels);ui.post(()->{if(destroyed||g!=generation)return;all=r.channels;settings.edit().putString("loadedPath",path).apply();if(section.equals("channels")){renderGroups();renderChannels();if(!search.hasFocus()&&!full&&lounge!=null&&!lounge.visible()){rows.requestFocus();String last=settings.getString("last:"+path,"");for(int i=0;i<visible.size();i++)if(channelKey(visible.get(i)).equals(last)){rows.setSelection(i);break;}}}status.setText(all.isEmpty()?"Lista vazia • escolha outra em Listas":all.size()+" canais   ·   "+(r.stale?"Usando cópia salva":"OK abre a prévia   ·   OK novamente para tela cheia"));});}catch(Exception e){ui.post(()->{if(destroyed||g!=generation)return;problem(path,"Lista",e.getClass().getSimpleName());status.setText("Lista indisponível • Central → Atualizar agora");});}});
    }
    String nameOf(String path){if(path.equals("unified/live"))return "TV ao vivo";for(int i=0;i<Catalog.PICKS.length;i++)if(Catalog.PICKS[i].equals(path))return Catalog.TITLES[i];
        if(path.equals("VIP/0.m3u"))return "VIP · Plataforma";
        if(path.equals("VIP/1.m3u"))return "VIP · Guovin";
        if(path.equals("VIP/2.m3u"))return "VIP · Hong Kong, Macau e Taiwan";
        if(path.equals("Extras/inspiration.m3u"))return "Inspiration · TV";
        if(path.equals("Extras/filmes-hd.m3u"))return "Filmes HD · Mickagool";
        if(path.equals("Extras/filmes-series-br.m3u"))return "Brasil · Filmes e séries";
        if(path.equals("Extras/movies.m3u"))return "Filmes · IPTV-org";
        if(path.equals("Extras/vip.json"))return "VIP · TV, filmes e séries";
        if(path.equals("Extras/br.m3u"))return "Brasil · Fontes diretas";
        if(path.equals("Extras/pt.m3u"))return "Portugal · Fontes diretas";
        if(path.equals("Extras/mundo.m3u"))return "Free-TV · Mundo";
        if(path.equals("countries/br.m3u"))return "Brasil";
        if(path.equals("index.m3u"))return "Todos os canais";
        if(path.equals("languages/por.m3u"))return "Português";
        return path.replace(".m3u","").replace('/',' ').replace('_',' ');
    }
    void renderGroups(){if(!section.equals("channels"))return;rail.setVisibility(View.GONE);TreeSet<String> g=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(M3u.Channel c:all)if(!availability.hidden(c))g.add(c.group);List<String> next=new ArrayList<>();next.add("Todos");next.addAll(g);if(!groups.equals(next)||rail.getAdapter()==null){groups=next;rail.setAdapter(new RailAdapter(groups));}}
    void chooseGroup(){if(!section.equals("channels"))return;new AlertDialog.Builder(this).setTitle("Categorias").setItems(groups.toArray(new String[0]),(d,i)->{cancelAutoTune();group=groups.get(i);renderChannels();rows.requestFocus();}).show();}
    void renderFamilies(){rail.setVisibility(View.VISIBLE);TreeSet<String> g=new TreeSet<>();for(String p:paths){int i=p.indexOf('/');g.add(i<0?"Índices":p.substring(0,i));}groups=new ArrayList<>();groups.add("Todas");groups.addAll(g);rail.setAdapter(new RailAdapter(groups));}
    String lower(String s){return s.toLowerCase(Locale.ROOT);}
    void renderPaths(){
        heading.setText("Listas • "+paths.size());String q=lower(search.getText().toString().trim());ArrayList<String> filtered=new ArrayList<>();
        for(String p:paths){boolean match=family.equals("Todas")||family.equals("Índices")&&!p.contains("/")||p.startsWith(family+"/");if(match&&(q.isEmpty()||lower(p+" "+nameOf(p)).contains(q)))filtered.add(p);}
        currentPaths=filtered;rows.setAdapter(new BaseAdapter(){public int getCount(){return filtered.size();}public Object getItem(int p){return filtered.get(p);}public long getItemId(int p){return p;}public View getView(int p,View v,android.view.ViewGroup parent){return rowView(v,nameOf(filtered.get(p)),filtered.get(p),filtered.get(p).endsWith(".json")?"JSON":"M3U");}});
        status.setText(filtered.size()+" listas • Selecione para abrir");
    }
    final Runnable searchRender=()->{if(!destroyed){if(section.equals("lists"))renderPaths();else{renderChannels();updateCount();}}};
    final Map<M3u.Channel,String> liveSearch=Collections.synchronizedMap(new WeakHashMap<>());
    String searchKey(M3u.Channel c){String key=liveSearch.get(c);if(key==null){key=Unified.norm(c.name+" "+c.id+" "+c.group);liveSearch.put(c,key);}return key;}
    void renderChannels(){
        if(!section.equals("channels"))return;heading.setText(favoriteMode?"Favoritos":unifiedLive?"TV ao vivo":nameOf(selectedPath));
        String q=Unified.norm(search.getText().toString().trim());ArrayList<M3u.Channel> f=new ArrayList<>();
        int oldPos=rows.getSelectedItemPosition();String oldKey=oldPos>=0&&oldPos<visible.size()?channelKey(visible.get(oldPos)):"";
        for(M3u.Channel c:all)if(!availability.hidden(c)&&(group.equals("Todos")||group.equals(c.group))&&(!favoriteMode||isFavorite(c))&&(!confirmedOnly||availability.proven(c))&&(q.isEmpty()||searchKey(c).contains(q)))f.add(c);
        if(!unifiedLive)f.sort(Comparator.comparingInt(Unified::priority));
        if(rows.getAdapter()==liveAdapter&&visible.equals(f)){return;}visible=f;if(rows.getAdapter()!=liveAdapter)rows.setAdapter(liveAdapter);else liveAdapter.notifyDataSetChanged();
        if(!oldKey.isEmpty())for(int i=0;i<f.size();i++)if(channelKey(f.get(i)).equals(oldKey)){rows.setSelection(i);break;}
    }
    final BaseAdapter liveAdapter=new BaseAdapter(){public int getCount(){return visible.size();}public Object getItem(int p){return visible.get(p);}public boolean hasStableIds(){return true;}public long getItemId(int p){return channelKey(visible.get(p)).hashCode();}public View getView(int p,View v,android.view.ViewGroup parent){M3u.Channel c=visible.get(p);return channelRow(v,c,p);}};
    final class RailAdapter extends BaseAdapter {
        final List<String> list;RailAdapter(List<String> l){list=new ArrayList<>(l);}public int getCount(){return list.size();}public Object getItem(int p){return list.get(p);}public long getItemId(int p){return p;}
        public View getView(int p,View v,android.view.ViewGroup parent){TextView t=text(list.get(p),16,WHITE);t.setPadding(dp(12),0,dp(4),0);t.setLayoutParams(new AbsListView.LayoutParams(-1,dp(44)));if(list.get(p).equals(section.equals("lists")?family:group))t.setTextColor(ACCENT);return t;}
    }
    View rowView(View reuse,String name,String sub,String tag){
        LinearLayout row=reuse!=null&&reuse.getTag() instanceof TextView[]?(LinearLayout)reuse:null;
        if(row==null){
            row=linear(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6),0,dp(9),0);row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(61)));
            TextView num=text("",14,ACCENT);num.setGravity(Gravity.CENTER);row.addView(num,new LinearLayout.LayoutParams(dp(45),-1));
            LinearLayout titles=linear(LinearLayout.VERTICAL);titles.setGravity(Gravity.CENTER_VERTICAL);row.addView(titles,new LinearLayout.LayoutParams(0,-1,1));
            TextView title=text("",19,WHITE), caption=text("",13,MUTED);
            title.setTypeface(null,Typeface.BOLD);
            for(TextView t:new TextView[]{title,caption}){t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);titles.addView(t);}
            row.setTag(new TextView[]{num,title,caption});
            StateListDrawable d=new StateListDrawable();
            d.addState(new int[]{android.R.attr.state_selected},shape(0xff304c89,ACCENT,9));
            d.addState(new int[]{android.R.attr.state_activated},shape(0xff293b61,0,9));
            d.addState(new int[]{},shape(CARD,0,9));row.setBackground(d);
        }
        boolean live=playing&&current>=0&&current<playingList.size()&&section.equals("channels")&&name.equals(playingList.get(current).name);
        row.setActivated(live);TextView[] a=(TextView[])row.getTag();
        a[0].setText(live?"▶":tag);a[1].setText(name);a[2].setText(live?"Sintonizado":sub);return row;
    }
    final Map<M3u.Channel,String> channelKeys=Collections.synchronizedMap(new WeakHashMap<>());
    final Map<M3u.Channel,Boolean> autoFavorites=Collections.synchronizedMap(new WeakHashMap<>());
    String channelKey(M3u.Channel c){String k=channelKeys.get(c);if(k==null){k=Unified.liveKey(c);channelKeys.put(c,k);}return k;}
    boolean autoFavorite(M3u.Channel c){Boolean b=autoFavorites.get(c);if(b==null){b=Unified.priority(c)<1000;autoFavorites.put(c,b);}return b;}
    boolean isFavorite(M3u.Channel c){String k=channelKey(c);return favorites.contains(k)||favorites.contains(c.id.isEmpty()?lower(c.name):c.id)||autoFavorite(c)&&!excludedDefaults.contains(k);}
    void toggleFavorite(M3u.Channel c){String k=channelKey(c);boolean was=isFavorite(c);if(was){favorites.remove(k);favorites.remove(c.id.isEmpty()?lower(c.name):c.id);excludedDefaults.add(k);}else{excludedDefaults.remove(k);favorites.add(k);}settings.edit().putStringSet("favorites",new HashSet<>(favorites)).putStringSet("excludedDefaults",new HashSet<>(excludedDefaults)).apply();Toast.makeText(this,was?"Favorito removido":"Favorito adicionado",Toast.LENGTH_SHORT).show();if(rows!=null)rows.invalidateViews();}
    static final class ChannelRow {
      TextView num,letter,name,line,star;ImageView logo;FrameLayout logoBox;
    }
    View channelRow(View reuse,M3u.Channel c,int position){
      LinearLayout row;ChannelRow h;
      if(reuse==null||!(reuse.getTag() instanceof ChannelRow)){
        h=new ChannelRow();row=linear(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),0,dp(8),0);row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(compact()?48:expansive()?62:56)));
        h.num=text("",12,MUTED);h.num.setGravity(Gravity.CENTER);row.addView(h.num,new LinearLayout.LayoutParams(dp(compact()?23:34),-1));
        h.logoBox=new FrameLayout(this);h.logoBox.setBackground(shape(0xff233a40,0,8));h.logoBox.setClipToOutline(true);
        row.addView(h.logoBox,new LinearLayout.LayoutParams(dp(compact()?33:44),dp(compact()?30:38)));
        h.letter=text("",15,WHITE);h.letter.setGravity(Gravity.CENTER);h.letter.setTypeface(null,Typeface.BOLD);h.logoBox.addView(h.letter,-1,-1);
        h.logo=new ImageView(this);h.logo.setScaleType(ImageView.ScaleType.FIT_CENTER);h.logo.setPadding(dp(4),dp(4),dp(4),dp(4));h.logoBox.addView(h.logo,-1,-1);
        LinearLayout names=linear(LinearLayout.VERTICAL);names.setGravity(Gravity.CENTER_VERTICAL);names.setPadding(dp(compact()?6:11),0,dp(3),0);row.addView(names,new LinearLayout.LayoutParams(0,-1,1));
        h.name=text("",compact()?16:expansive()?20:18,WHITE);h.name.setTypeface(null,Typeface.BOLD);h.name.setSingleLine();h.name.setEllipsize(TextUtils.TruncateAt.END);names.addView(h.name);
        h.line=text("",12,MUTED);h.line.setSingleLine();h.line.setEllipsize(TextUtils.TruncateAt.END);names.addView(h.line);
        h.star=text("",16,ACCENT);h.star.setGravity(Gravity.CENTER);row.addView(h.star,new LinearLayout.LayoutParams(dp(compact()?17:22),-1));
        StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_selected},shape(0xff214b47,ACCENT,8));d.addState(new int[]{android.R.attr.state_activated},shape(0xff163a38,0xff419b8d,8));d.addState(new int[]{},shape(PANEL,0,8));row.setBackground(d);row.setTag(h);
      }else{row=(LinearLayout)reuse;h=(ChannelRow)row.getTag();}
      boolean live=playing&&current>=0&&current<playingList.size()&&channelKey(c).equals(channelKey(playingList.get(current)));
      row.setActivated(live);h.num.setText(live?"▶":(position+1<10?"0":"")+(position+1));h.name.setText(c.name);h.line.setText(live?(frameReady?"Sintonizado":"Sintonizando…"):c.group.equals("Outros")?"TV ao vivo":c.group);h.star.setText(isFavorite(c)?"★":"");
      String label=c.name.trim();h.letter.setText(label.isEmpty()?"TV":label.substring(0,Math.min(2,label.length())).toUpperCase(Locale.ROOT));
      // Logos only after startup playback; no network competition while tuning.
      if(lounge!=null&&(!playing||frameReady)&&!c.logo.isEmpty()){h.letter.setVisibility(View.VISIBLE);lounge.image(h.logo,c.logo,120);}
      else {h.logo.setTag(null);h.logo.setImageDrawable(null);h.logo.setBackgroundColor(Color.TRANSPARENT);h.letter.setVisibility(View.VISIBLE);}
      return row;
    }
    void openPlayer(int pos){
        cancelAutoTune();
        if(background||destroyed||pos<0||pos>=visible.size()||availability.hidden(visible.get(pos))||visible.get(pos).streams.isEmpty())return;
        try{startPreview(pos);}catch(RuntimeException|LinkageError e){
            android.util.Log.e("ACabo","Preview",e);
            closePlayer();detail.setText("Falha no player • escolha outro canal");
        }
    }
    void startPreview(int pos){if(playing&&current>=0&&current<playingList.size()&&channelKey(playingList.get(current)).equals(channelKey(visible.get(pos)))&&player!=null){expand(true);return;}
        playingPath=selectedPath;playingList=visible;current=pos;playing=true;frameReady=false;prepareCandidates();
        if(video!=null){stream=0;retry=0;tune();return;}
        if(anchor.getChildCount()>0)anchor.getChildAt(0).setVisibility(View.INVISIBLE);
        video=new FrameLayout(this);video.setClipChildren(true);video.setBackground(shape(Color.BLACK,0,10));video.setClipToOutline(true);root.addView(video,new FrameLayout.LayoutParams(1,1));
        playerView=new PlayerView(this);playerView.setUseController(false);playerView.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);video.addView(playerView,new FrameLayout.LayoutParams(-1,-1));
        overlay=text("",18,WHITE);overlay.setPadding(dp(22),dp(12),dp(22),dp(12));overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x55101b2b,0xf5081221,0xff081221}));overlay.setTextSize(16);overlay.setMaxLines(3);FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,dp(94),Gravity.BOTTOM);video.addView(overlay,p);video.setOnClickListener(v->expand(!full));video.setFocusable(false);video.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);layoutVideo();stream=0;retry=0;tune();
    }
    void showOverlay(String message,boolean auto){if(overlay==null)return;detail.setText(message.equals("Ao vivo")?"●   AO VIVO    /    "+playingList.get(current).group+(resolution.isEmpty()?"":"  ·  "+resolution):message);
        if(!full){overlay.setVisibility(View.GONE);return;}
        overlay.setVisibility(View.VISIBLE);String clock=android.text.format.DateFormat.format("HH:mm",new java.util.Date()).toString();
        overlay.setText(String.format(Locale.ROOT,"%03d    ",current+1)+playingList.get(current).name+"     "+clock+"\n"+message+"    ·    ← → Canal    ·    ↑ Favorito    ·    ↓ Imagem");
        if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);if(auto){hideOverlay=()->{if(overlay!=null)overlay.setVisibility(View.GONE);};ui.postDelayed(hideOverlay,4000);}
    }
    void releasePlayer(){playbackToken++;if(timeout!=null){ui.removeCallbacks(timeout);timeout=null;}if(retryTask!=null){ui.removeCallbacks(retryTask);retryTask=null;}ExoPlayer old=player;player=null;
        if(old!=null){
            try{if(playerView!=null)playerView.setPlayer(null);}catch(RuntimeException ex){android.util.Log.w("ACabo","Detach",ex);}
            try{old.release();}catch(RuntimeException ex){android.util.Log.w("ACabo","Release",ex);}
        }}
    void prepareCandidates(){if(current<0||current>=playingList.size()){candidates=Collections.emptyList();return;}M3u.Channel old=playingList.get(current),target=old;
       if(unifiedLive){String identity=channelKey(old);for(M3u.Channel c:unifiedChannels)if(channelKey(c).equals(identity)){target=c;break;}}
       candidates=availability.candidates(target);attemptedSources.clear();stream=0;retry=0;forcedHls=false;activeCandidate=null;frameReady=false;tuneDeadline=android.os.SystemClock.elapsedRealtime()+(automaticTuning?22000:35000);
    }
    void tune(){
        releasePlayer();if(!playing||current<0||current>=playingList.size())return;M3u.Channel ch=playingList.get(current);
        frameReady=false;resolution="";setPicture(false);now.setText(ch.name);rows.invalidateViews();
        if(background)return;
        while(stream<candidates.size()&&availability.bad(candidates.get(stream)))stream++;
        boolean spent=stream>0&&android.os.SystemClock.elapsedRealtime()>=tuneDeadline;
        if(stream>=candidates.size()&&!spent&&unifiedLive){
            String key=channelKey(ch);for(M3u.Channel latest:unifiedChannels)if(channelKey(latest).equals(key)){
              List<M3u.Stream> more=new ArrayList<>();for(M3u.Stream alt:availability.candidates(latest))if(!attemptedSources.contains(availability.streamKey(alt)))more.add(alt);
              if(!more.isEmpty()){List<M3u.Stream> combined=new ArrayList<>(candidates);combined.addAll(more);candidates=combined;}break;
            }
        }
        if(stream>=candidates.size()||spent){if(availability.online()||availability.hidden(ch)){boolean advance=automaticTuning&&autoAttempts<8;closePlayer();detail.setText(spent?"Outras fontes disponíveis • selecione novamente":"Canal sem fonte ativa");now.setText("A Cabo");healthChanged();if(advance){autoPending=true;maybeAutoTune();}}else{automaticTuning=false;showOverlay("Sem internet · OK para reconectar",false);}return;}
        M3u.Stream s=candidates.get(stream);activeCandidate=s;forcedHls=forcedHls||availability.knownHls(s);attemptedSources.add(availability.streamKey(s));activeUrl=s.url;android.util.Log.i("ACabo","Tune source "+(stream+1)+"/"+candidates.size()+" "+ch.name);showOverlay(stream==0?"Sintonizando…":"Buscando outra transmissão…",false);
        int token=playbackToken;
        try {
            player=PlaybackFactory.create(this,s,true,qualityMode());playerView.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onVideoSizeChanged(VideoSize size){if(token==playbackToken&&size.height>0){resolution=size.height>=2160?"4K":size.height+"p";if(frameReady)showOverlay("Ao vivo",true);}}
                @Override public void onRenderedFirstFrame(){if(token==playbackToken){frameReady=true;automaticTuning=false;if(timeout!=null){ui.removeCallbacks(timeout);timeout=null;}availability.worked(s);if(forcedHls)availability.rememberHls(s);showOverlay("Ao vivo",true);rows.invalidateViews();settings.edit().putString("last:"+playingPath,channelKey(ch)).apply();android.util.Log.i("ACabo","Video frame rendered");}}
                @Override public void onPlaybackStateChanged(int state){if(token!=playbackToken)return;if(state==Player.STATE_READY){if(frameReady){if(timeout!=null){ui.removeCallbacks(timeout);timeout=null;}showOverlay("Ao vivo",true);}else showOverlay("Aguardando imagem…",false);}else if(state==Player.STATE_ENDED){ui.post(()->fail(token,"Transmissão encerrada",false)); }else if(state==Player.STATE_BUFFERING){showOverlay("Carregando vídeo…",false);if(frameReady&&timeout==null)armTimeout(token);}}
                @Override public void onPlayerError(PlaybackException e){if(token!=playbackToken)return;if(!forcedHls&&PlaybackFactory.canTryHls(s.url,e)){forcedHls=true;android.util.Log.i("ACabo","HLS compatibility retry");ui.post(()->{if(token==playbackToken)tune();});return;}int http=0;for(Throwable cause=e;cause!=null;cause=cause.getCause()){if(cause instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException){http=((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)cause).responseCode;break;}}String reason=HealthPolicy.message(http,e.getErrorCodeName());boolean definite=HealthPolicy.definitivePlayback(http);problem(playingPath,ch.name+" #"+(stream+1),reason);ui.post(()->fail(token,reason,definite));}
            });
            player.setMediaItem(PlaybackFactory.item(s.url,forcedHls));player.setPlayWhenReady(true);player.prepare();armTimeout(token);
        }catch(Exception e){fail(token,"Falha ao iniciar reprodução",false);}
    }
    void armTimeout(int token){if(timeout!=null)ui.removeCallbacks(timeout);timeout=()->{if(token!=playbackToken)return;timeout=null;problem(playingPath,playingList.get(current).name,"Tempo de sintonia esgotado");fail(token,"Tempo de sintonia esgotado",false);};ui.postDelayed(timeout,frameReady?17000:12000);}
    void fail(int token,String reason,boolean definite){if(!playing||token!=playbackToken)return;if(activeCandidate!=null)availability.fail(activeCandidate,definite,reason);releasePlayer();showOverlay("Buscando outra transmissão…",false);stream++;retry=0;forcedHls=false;healthChanged();retryTask=()->{if(playing&&!background)tune();};ui.postDelayed(retryTask,260);}
    void next(int delta){long now=android.os.SystemClock.elapsedRealtime();if(now-lastZap<250)return;lastZap=now;cancelAutoTune();if(playingList.isEmpty())return;for(int n=0;n<playingList.size();n++){current=(current+delta+playingList.size())%playingList.size();if(!availability.hidden(playingList.get(current))){prepareCandidates();tune();return;}}closePlayer();}
    void closePlayer(){cancelAutoTune();releasePlayer();if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);if(video!=null)root.removeView(video);video=null;overlay=null;playerView=null;if(anchor.getChildCount()>0)anchor.getChildAt(0).setVisibility(View.VISIBLE);playing=false;full=false;home.setVisibility(View.VISIBLE);renderChannels();rows.requestFocus();immersive();}
    @Override public boolean dispatchKeyEvent(KeyEvent e){if(full&&e.getAction()==KeyEvent.ACTION_DOWN){switch(e.getKeyCode()){
        case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_CHANNEL_DOWN: next(-1);return true;
        case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_CHANNEL_UP: next(1);return true;
        case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: if(player!=null){player.seekToDefaultPosition();player.play();showOverlay("Ao vivo",true);}return true;
        case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_MENU: if(e.getRepeatCount()==0)setPicture(true);return true;
        case KeyEvent.KEYCODE_DPAD_UP: toggleFavorite(playingList.get(current));return true;
        case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if(player==null){prepareCandidates();tune();}else showOverlay("Ao vivo",true);return true;
        case KeyEvent.KEYCODE_BACK: return super.dispatchKeyEvent(e);
    }}return super.dispatchKeyEvent(e);}
    @Override public void onBackPressed(){if(lounge!=null&&lounge.vod!=null){lounge.vod.close();return;}if(lounge!=null&&lounge.visible()){if(lounge.details!=null){lounge.go(lounge.page);return;}lounge.live();return;}if(full){expand(false);return;}if(playing&&section.equals("channels")&&!favoriteMode){closePlayer();detail.setText("TV AO VIVO");now.setText("A Cabo");return;}if(section.equals("lists")||favoriteMode){section="channels";favoriteMode=false;group="Todos";search.setText("");renderGroups();renderChannels();return;}super.onBackPressed();}
    @Override public void onStop(){super.onStop();background=true;ui.removeCallbacks(startupSync);ui.removeCallbacks(scanTask);scanScheduled=false;if(lounge!=null&&lounge.vod!=null)lounge.vod.release();if(playing)releasePlayer();}
    @Override public void onStart(){super.onStart();background=false;ui.removeCallbacks(startupSync);if(!fixtureMode())ui.postDelayed(startupSync,15000);maybeAutoTune();scheduleScan();if(lounge!=null&&!getIntent().getBooleanExtra("live",false))lounge.refreshSources(false);if(lounge!=null&&lounge.vod!=null&&lounge.vod.player==null)lounge.vod.start(lounge.vod.item);if(playing&&player==null){prepareCandidates();tune();}}
    @Override public void onDestroy(){destroyed=true;ui.removeCallbacks(startupSync);ui.removeCallbacks(scanTask);if(lounge!=null)lounge.stop();if(availability!=null)availability.close();releasePlayer();if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);ui.removeCallbacks(healthRender);ui.removeCallbacks(searchRender);updates.shutdownNow();io.shutdownNow();directory.shutdownNow();super.onDestroy();}
}
