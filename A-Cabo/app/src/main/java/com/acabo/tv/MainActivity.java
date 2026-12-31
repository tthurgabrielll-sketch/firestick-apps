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
    static final int BG=0xff09131f, PANEL=0xff112638, CARD=0xff172f44, WHITE=0xfff4f8fc, MUTED=0xffa4b6c6, ACCENT=0xff4ad4ec;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService io=Executors.newSingleThreadExecutor();
    Catalog catalog; LinearLayout home, body; FrameLayout root; TextView heading,status; EditText search;
    ListView rail, rows; List<String> paths=new ArrayList<>(), groups=new ArrayList<>(), currentPaths=new ArrayList<>();
    List<M3u.Channel> all=new ArrayList<>(), visible=new ArrayList<>(), playingList=new ArrayList<>();
    Set<String> favorites; android.content.SharedPreferences settings;
    String selectedPath="countries/br.m3u", group="Todos", section="channels", family="Todas";
    int generation=0, current=-1, stream=0, retry=0; boolean playing=false, favoriteMode=false, destroyed=false;
    PlayerView playerView; ExoPlayer player; TextView overlay; FrameLayout video; Runnable timeout, retryTask, hideOverlay;
    int playbackToken=0;
    @Override public void onCreate(Bundle b){super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();catalog=new Catalog(this);settings=getSharedPreferences("preferences",0);
        favorites=new HashSet<>(settings.getStringSet("favorites",new HashSet<>()));
        selectedPath=catalog.lastPath();build();try{paths=catalog.localPaths();}catch(Exception ignored){} RefreshJob.schedule(this);load(selectedPath,false);fetchPaths(false);
    }
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    int dp(int d){return (int)(d*getResources().getDisplayMetrics().density+0.5f);}
    LinearLayout linear(int orient){LinearLayout l=new LinearLayout(this);l.setOrientation(orient);return l;}
    TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    GradientDrawable shape(int fill,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(2),stroke);return g;}
    StateListDrawable focusBackground(int color){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},shape(0xff1b5570,ACCENT,8));d.addState(new int[]{android.R.attr.state_pressed},shape(0xff1b5570,ACCENT,8));d.addState(new int[]{},shape(color,0,8));return d;}
    Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setTextColor(WHITE);b.setTextSize(15);b.setAllCaps(false);b.setFocusable(true);b.setBackground(focusBackground(PANEL));b.setPadding(dp(14),0,dp(14),0);b.setOnClickListener(v->r.run());return b;}
    void addTop(LinearLayout bar,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(42));p.setMargins(dp(8),0,0,0);bar.addView(b,p);}
    void build(){
        root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
        home=linear(LinearLayout.VERTICAL);home.setPadding(dp(24),dp(16),dp(24),dp(12));root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=linear(LinearLayout.HORIZONTAL);top.setGravity(Gravity.CENTER_VERTICAL);home.addView(top,new LinearLayout.LayoutParams(-1,dp(56)));
        TextView brand=text("A CABO",26,ACCENT);brand.setTypeface(null,Typeface.BOLD);top.addView(brand,new LinearLayout.LayoutParams(0,-1,1));
        addTop(top,button("Ao vivo",()->{section="channels";favoriteMode=false;group="Todos";search.setText("");renderGroups();renderChannels();}));
        addTop(top,button("Listas",()->{section="lists";family="Todas";search.setText("");renderFamilies();renderPaths();fetchPaths(false);}));
        addTop(top,button("Favoritos",()->{section="channels";favoriteMode=true;group="Todos";search.setText("");renderGroups();renderChannels();}));
        addTop(top,button("Atualizar",()->{fetchPaths(true);load(selectedPath,true);}));
        LinearLayout sub=linear(LinearLayout.HORIZONTAL);sub.setGravity(Gravity.CENTER_VERTICAL);home.addView(sub,new LinearLayout.LayoutParams(-1,dp(57)));
        heading=text("Brasil • Ao vivo",21,WHITE);heading.setTypeface(null,Typeface.BOLD);sub.addView(heading,new LinearLayout.LayoutParams(0,-1,1));
        search=new EditText(this);search.setSingleLine();search.setTextSize(15);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Buscar canais ou listas");search.setBackground(focusBackground(PANEL));search.setPadding(dp(12),0,dp(12),0);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        sub.addView(search,new LinearLayout.LayoutParams(dp(250),dp(42)));search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){if(section.equals("lists"))renderPaths();else renderChannels();}public void afterTextChanged(Editable e){}});
        body=linear(LinearLayout.HORIZONTAL);home.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        rail=new ListView(this);rail.setDivider(null);rail.setDividerHeight(dp(3));rail.setSelector(shape(0,ACCENT,8));rail.setDrawSelectorOnTop(true);rail.setItemsCanFocus(false);rail.setBackground(shape(PANEL,0,12));
        body.addView(rail,new LinearLayout.LayoutParams(dp(174),-1));
        rows=new ListView(this);rows.setDivider(null);rows.setDividerHeight(dp(4));rows.setSelector(shape(0,ACCENT,8));rows.setDrawSelectorOnTop(true);rows.setItemsCanFocus(false);rows.setScrollbarFadingEnabled(false);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-1,1);rp.setMargins(dp(12),0,0,0);body.addView(rows,rp);
        rail.setOnItemClickListener((p,v,pos,id)->{if(section.equals("lists")){family=groups.get(pos);renderPaths();}else{group=groups.get(pos);renderChannels();}rows.requestFocus();});
        rows.setOnItemClickListener((p,v,pos,id)->{if(section.equals("lists")){String path=currentPaths.get(pos);section="channels";favoriteMode=false;group="Todos";search.setText("");load(path,false);}else if(pos<visible.size())openPlayer(pos);});
        rows.setOnItemLongClickListener((p,v,pos,id)->{if(!section.equals("channels")||pos>=visible.size())return false;toggleFavorite(visible.get(pos));renderChannels();return true;});
        status=text("Carregando catálogo…",13,MUTED);home.addView(status,new LinearLayout.LayoutParams(-1,dp(28)));
        renderGroups();renderChannels();rail.requestFocus();
    }
    void fetchPaths(boolean force){io.submit(()->{try{List<String> p=catalog.paths(force);ui.post(()->{if(destroyed)return;paths=p;if(section.equals("lists")){renderFamilies();renderPaths();}});}catch(Exception e){ui.post(()->{if(!destroyed)status.setText("Não foi possível atualizar o índice de listas.");});}});}
    void load(String path,boolean force){
        final int g=++generation;selectedPath=path;catalog.lastPath(path);group="Todos";status.setText("Carregando "+nameOf(path)+"…");if(!path.equals(settings.getString("loadedPath",""))){all=new ArrayList<>();renderGroups();renderChannels();}
        io.submit(()->{try{Catalog.Result r=catalog.load(path,force);ui.post(()->{if(destroyed||g!=generation)return;all=r.channels;settings.edit().putString("loadedPath",path).apply();if(section.equals("channels")){renderGroups();renderChannels();if(!search.hasFocus())rows.requestFocus();}status.setText(all.size()+" canais • "+(r.stale?"Cópia em cache; atualização indisponível":"Lista atualizada"));});}catch(Exception e){ui.post(()->{if(destroyed||g!=generation)return;status.setText("Não foi possível abrir a lista. Verifique a internet e use Atualizar.");});}});
    }
    String nameOf(String path){
        if(path.equals("countries/br.m3u"))return "Brasil";
        if(path.equals("index.m3u"))return "Todos os canais";
        if(path.equals("languages/por.m3u"))return "Português";
        return path.replace(".m3u","").replace('/',' ').replace('_',' ');
    }
    void renderGroups(){if(!section.equals("channels"))return;TreeSet<String> g=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);for(M3u.Channel c:all)g.add(c.group);groups=new ArrayList<>();groups.add("Todos");groups.addAll(g);rail.setAdapter(new RailAdapter(groups));}
    void renderFamilies(){TreeSet<String> g=new TreeSet<>();for(String p:paths){int i=p.indexOf('/');g.add(i<0?"Índices":p.substring(0,i));}groups=new ArrayList<>();groups.add("Todas");groups.addAll(g);rail.setAdapter(new RailAdapter(groups));}
    String lower(String s){return s.toLowerCase(Locale.ROOT);}
    void renderPaths(){
        heading.setText("Listas M3U • "+paths.size());String q=lower(search.getText().toString().trim());ArrayList<String> filtered=new ArrayList<>();
        for(String p:paths){boolean match=family.equals("Todas")||family.equals("Índices")&&!p.contains("/")||p.startsWith(family+"/");if(match&&(q.isEmpty()||lower(p+" "+nameOf(p)).contains(q)))filtered.add(p);}
        currentPaths=filtered;rows.setAdapter(new BaseAdapter(){public int getCount(){return filtered.size();}public Object getItem(int p){return filtered.get(p);}public long getItemId(int p){return p;}public View getView(int p,View v,android.view.ViewGroup parent){return rowView(nameOf(filtered.get(p)),filtered.get(p),"M3U");}});
        status.setText(filtered.size()+" listas • Selecione para abrir");
    }
    void renderChannels(){
        if(!section.equals("channels"))return;heading.setText(favoriteMode?"Favoritos • "+nameOf(selectedPath):nameOf(selectedPath)+" • Ao vivo");
        String q=lower(search.getText().toString().trim());ArrayList<M3u.Channel> f=new ArrayList<>();
        for(M3u.Channel c:all)if((group.equals("Todos")||group.equals(c.group))&&(!favoriteMode||favorites.contains(channelKey(c)))&&(q.isEmpty()||lower(c.name+" "+c.id+" "+c.group).contains(q)))f.add(c);
        visible=f;rows.setAdapter(new BaseAdapter(){public int getCount(){return f.size();}public Object getItem(int p){return f.get(p);}public long getItemId(int p){return p;}public View getView(int p,View v,android.view.ViewGroup parent){M3u.Channel c=f.get(p);return rowView(c.name,c.group+" • "+c.streams.size()+" fonte(s)",favorites.contains(channelKey(c))?"★":String.format(Locale.ROOT,"%03d",p+1));}});
    }
    final class RailAdapter extends BaseAdapter {
        final List<String> list;RailAdapter(List<String> l){list=new ArrayList<>(l);}public int getCount(){return list.size();}public Object getItem(int p){return list.get(p);}public long getItemId(int p){return p;}
        public View getView(int p,View v,android.view.ViewGroup parent){TextView t=text(list.get(p),15,WHITE);t.setPadding(dp(12),0,dp(4),0);t.setLayoutParams(new AbsListView.LayoutParams(-1,dp(44)));if(list.get(p).equals(section.equals("lists")?family:group))t.setTextColor(ACCENT);return t;}
    }
    View rowView(String name,String sub,String tag){
        LinearLayout row=linear(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(14),0,dp(14),0);row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(64)));row.setBackground(shape(CARD,0,8));
        TextView num=text(tag,15,ACCENT);num.setGravity(Gravity.CENTER);row.addView(num,new LinearLayout.LayoutParams(dp(68),-1));
        LinearLayout titles=linear(LinearLayout.VERTICAL);titles.setGravity(Gravity.CENTER_VERTICAL);row.addView(titles,new LinearLayout.LayoutParams(0,-1,1));
        TextView t=text(name,18,WHITE);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setTypeface(null,Typeface.BOLD);titles.addView(t);
        TextView s=text(sub,13,MUTED);s.setSingleLine(true);s.setEllipsize(android.text.TextUtils.TruncateAt.END);titles.addView(s);
        TextView play=text(section.equals("lists")?"›":"▶",19,ACCENT);row.addView(play,new LinearLayout.LayoutParams(dp(28),-1));return row;
    }
    String channelKey(M3u.Channel c){return c.id.isEmpty()?lower(c.name):c.id;}
    void toggleFavorite(M3u.Channel c){String k=channelKey(c);if(!favorites.add(k))favorites.remove(k);settings.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();Toast.makeText(this,favorites.contains(k)?"Favorito adicionado":"Favorito removido",Toast.LENGTH_SHORT).show();}
    void openPlayer(int pos){playingList=new ArrayList<>(visible);current=pos;playing=true;home.setVisibility(View.GONE);video=new FrameLayout(this);video.setBackgroundColor(Color.BLACK);root.addView(video,new FrameLayout.LayoutParams(-1,-1));
        playerView=new PlayerView(this);playerView.setUseController(false);playerView.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);video.addView(playerView,new FrameLayout.LayoutParams(-1,-1));
        overlay=text("",18,WHITE);overlay.setPadding(dp(22),dp(12),dp(22),dp(12));overlay.setBackgroundColor(0xcc0c1b2b);FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,dp(94),Gravity.BOTTOM);video.addView(overlay,p);video.setFocusableInTouchMode(true);video.requestFocus();stream=0;retry=0;tune();
    }
    void showOverlay(String message,boolean auto){if(overlay==null)return;overlay.setVisibility(View.VISIBLE);overlay.setText(playingList.get(current).name+"\n"+message+"   •   ←/→ canal   •   ↑ favorito   •   OK informações");
        if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);if(auto){hideOverlay=()->{if(overlay!=null)overlay.setVisibility(View.GONE);};ui.postDelayed(hideOverlay,4000);}
    }
    void releasePlayer(){playbackToken++;if(timeout!=null)ui.removeCallbacks(timeout);if(retryTask!=null)ui.removeCallbacks(retryTask);if(player!=null){playerView.setPlayer(null);player.release();player=null;}}
    void tune(){
        releasePlayer();if(!playing||current<0||current>=playingList.size())return;M3u.Channel ch=playingList.get(current);
        if(stream>=ch.streams.size()){showOverlay("Nenhuma fonte disponível. Pressione OK para tentar novamente.",false);return;}
        M3u.Stream s=ch.streams.get(stream);showOverlay("Conectando à fonte "+(stream+1)+"/"+ch.streams.size(),false);
        int token=playbackToken;
        try {
            DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setConnectTimeoutMs(10000).setReadTimeoutMs(15000).setAllowCrossProtocolRedirects(false).setUserAgent("A-Cabo/1.0").setDefaultRequestProperties(s.headers);
            DefaultDataSource.Factory ds=new DefaultDataSource.Factory(this,http);
            player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(ds)).build();playerView.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int state){if(token!=playbackToken)return;if(state==Player.STATE_READY){if(timeout!=null)ui.removeCallbacks(timeout);showOverlay("Ao vivo",true);}else if(state==Player.STATE_ENDED){fail(token); }else if(state==Player.STATE_BUFFERING){showOverlay("Carregando vídeo…",false);armTimeout(token);}}
                @Override public void onPlayerError(PlaybackException e){fail(token);}
            });
            player.setMediaItem(MediaItem.fromUri(s.url));player.setPlayWhenReady(true);player.prepare();armTimeout(token);
        }catch(Exception e){fail(token);}
    }
    void armTimeout(int token){if(timeout!=null)ui.removeCallbacks(timeout);timeout=()->fail(token);ui.postDelayed(timeout,23000);}
    void fail(int token){if(!playing||token!=playbackToken)return;releasePlayer();if(retry==0){retry=1;}else{retry=0;stream++;}retryTask=()->{if(playing)tune();};ui.postDelayed(retryTask,800);}
    void next(int delta){if(playingList.isEmpty())return;current=(current+delta+playingList.size())%playingList.size();stream=0;retry=0;tune();}
    void closePlayer(){releasePlayer();if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);if(video!=null)root.removeView(video);video=null;overlay=null;playerView=null;playing=false;home.setVisibility(View.VISIBLE);renderChannels();rows.requestFocus();immersive();}
    @Override public boolean dispatchKeyEvent(KeyEvent e){if(playing&&e.getAction()==KeyEvent.ACTION_DOWN){switch(e.getKeyCode()){
        case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_CHANNEL_DOWN: next(-1);return true;
        case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_CHANNEL_UP: next(1);return true;
        case KeyEvent.KEYCODE_DPAD_UP: toggleFavorite(playingList.get(current));return true;
        case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if(player==null){stream=0;retry=0;tune();}else showOverlay("Ao vivo",true);return true;
        case KeyEvent.KEYCODE_BACK: closePlayer();return true;
    }}return super.dispatchKeyEvent(e);}
    @Override public void onBackPressed(){if(playing){closePlayer();return;}if(section.equals("lists")||favoriteMode){section="channels";favoriteMode=false;group="Todos";search.setText("");renderGroups();renderChannels();return;}super.onBackPressed();}
    @Override public void onStop(){super.onStop();if(playing&&player!=null)player.pause();}
    @Override public void onStart(){super.onStart();if(playing&&player!=null)player.play();}
    @Override public void onDestroy(){destroyed=true;releasePlayer();if(hideOverlay!=null)ui.removeCallbacks(hideOverlay);io.shutdownNow();super.onDestroy();}
}
