package com.acabo.tv;
import android.app.AlertDialog;
import android.view.*;
import android.widget.*;
import androidx.media3.ui.PlayerView;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import java.util.List;

// Um único decodificador de VOD, liberado ao voltar para a estante.
final class Vod {
 final Lounge l;final MainActivity a;
 FrameLayout frame; PlayerView view; ExoPlayer player; Lounge.Item item;
 TextView banner;Runnable countdown,timeout;boolean ended,frameReady;int source;List<M3u.Stream> candidates;M3u.Stream active;
 Vod(Lounge l){this.l=l;a=l.a;frame=new FrameLayout(a);frame.setBackgroundColor(0xff000000);a.root.addView(frame,-1,-1);
    view=new PlayerView(a);view.setShowSubtitleButton(true);frame.addView(view,-1,-1);
    LinearLayout top=a.linear(0);top.setBackgroundColor(0xaa061220);
    banner=a.text("",16,MainActivity.WHITE);banner.setSingleLine();top.addView(banner,new LinearLayout.LayoutParams(0,-1,1));
    top.addView(a.button("Episódios",this::episodes));top.addView(a.button("Qualidade",this::quality));frame.addView(top,new FrameLayout.LayoutParams(-1,a.dp(44)));
    view.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)v->top.setVisibility(v));
    frame.setOnClickListener(v->view.showController());
 }
 void quality(){new AlertDialog.Builder(a).setTitle("Limite de resolução").setItems(new String[]{"Automática","1080p","720p","480p"},(d,i)->{if(player!=null)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setMaxVideoSize(Integer.MAX_VALUE,new int[]{Integer.MAX_VALUE,1080,720,480}[i]).build());}).show();}
 void episodes(){List<Lounge.Item> ep=l.episodes(item);if(ep.isEmpty()){Toast.makeText(a,"Filme sem episódios",0).show();return;}String[] names=new String[ep.size()];for(int i=0;i<ep.size();i++)names[i]=ep.get(i).c.name;new AlertDialog.Builder(a).setTitle(item.series()).setItems(names,(d,n)->start(ep.get(n))).show();}
 void start(Lounge.Item next){release();item=next;source=0;ended=false;candidates=a.availability.candidates(item.c);prepare();}
 void prepare(){
    banner.setText(item.c.name);frameReady=false;while(source<candidates.size()&&a.availability.bad(candidates.get(source)))source++;if(source>=candidates.size()){banner.setText("Nenhuma fonte ativa • volte para tentar depois");view.showController();return;}M3u.Stream selected=candidates.get(source);active=selected;
    DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setConnectTimeoutMs(6500).setReadTimeoutMs(10000).setAllowCrossProtocolRedirects(false).setUserAgent("A-Cabo/2.4").setDefaultRequestProperties(selected.headers);
    player=new ExoPlayer.Builder(a,new androidx.media3.exoplayer.DefaultRenderersFactory(a).setEnableDecoderFallback(true)).setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(3500,20000,750,1500).setTargetBufferBytes(16*1024*1024).build()).setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(a,http))).setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).build();
    ExoPlayer p=player;view.setPlayer(p);view.requestFocus();
    p.addListener(new Player.Listener(){
      public void onRenderedFirstFrame(){if(player!=p)return;frameReady=true;a.availability.worked(selected);if(timeout!=null){a.ui.removeCallbacks(timeout);timeout=null;}}
      public void onPlaybackStateChanged(int state){if(player!=p)return;if(state==Player.STATE_READY&&frameReady&&timeout!=null){a.ui.removeCallbacks(timeout);timeout=null;}if(state==Player.STATE_BUFFERING&&frameReady&&timeout==null)armTimeout(p);if(state!=Player.STATE_ENDED||ended)return;ended=true;
        a.settings.edit().remove("pos:"+item.key).apply();List<Lounge.Item> ep=l.episodes(item);int n=0;for(int k=0;k<ep.size();k++)if(ep.get(k).key.equals(item.key)){n=k+1;break;}final int next=n;
        if(next>0&&next<ep.size()){view.setControllerShowTimeoutMs(0);view.showController();countdown=new Runnable(){int t=8;public void run(){if(player!=p||!ended)return;if(t==0){view.setControllerShowTimeoutMs(4000);start(ep.get(next));return;}banner.setText("Próximo em "+(t--)+" s  ·  Voltar para cancelar");a.ui.postDelayed(this,1000);}};a.ui.post(countdown);}
      }
      public void onPlayerError(PlaybackException e){int http=0;for(Throwable cause=e;cause!=null;cause=cause.getCause())if(cause instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException){http=((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)cause).responseCode;break;}String reason=HealthPolicy.message(http,e.getErrorCodeName());boolean definite=HealthPolicy.definitivePlayback(http);a.ui.post(()->fallback(p,reason,definite));}
    });
    p.setMediaItem(MediaItem.fromUri(selected.url),a.settings.getLong("pos:"+item.key,0));p.prepare();p.play();armTimeout(p);a.ui.postDelayed(checkpoint,10000);
 }
 void armTimeout(ExoPlayer p){if(timeout!=null)a.ui.removeCallbacks(timeout);timeout=()->fallback(p,"Tempo esgotado",false);a.ui.postDelayed(timeout,12000);}
 void fallback(ExoPlayer p,String reason,boolean definite){if(player!=p)return;a.problem(Catalog.PICKS[item.index],item.c.name,reason);if(active!=null)a.availability.fail(active,definite,reason);source++;release();prepare();}
 final Runnable checkpoint=new Runnable(){public void run(){if(player!=null){save();a.ui.postDelayed(this,10000);}}};
 void save(){if(player==null||ended)return;long pos=player.getCurrentPosition(),dur=player.getDuration();if(pos>1000&&dur>0)a.settings.edit().putLong("pos:"+item.key,pos).putLong("dur:"+item.key,dur).putLong("at:"+item.key,System.currentTimeMillis()).apply();}
 void release(){if(timeout!=null){a.ui.removeCallbacks(timeout);timeout=null;}if(countdown!=null)a.ui.removeCallbacks(countdown);a.ui.removeCallbacks(checkpoint);if(player!=null){save();ExoPlayer old=player;player=null;view.setPlayer(null);old.release();}}
 void close(){release();a.root.removeView(frame);l.vod=null;if(!a.destroyed){if(l.details!=null)l.detail(item);else l.go(l.page);}}
}
