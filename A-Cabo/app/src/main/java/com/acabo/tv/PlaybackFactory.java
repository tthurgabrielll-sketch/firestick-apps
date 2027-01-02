package com.acabo.tv;
import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

// One bounded hardware-first player; adaptive renditions use HD by default on Fire TV.
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class PlaybackFactory {
 static final String[] QUALITY={"Automática • até Full HD","4K • quando disponível","HD 720p • leve","SD 480p • economia"};
 static ExoPlayer create(Context context,M3u.Stream stream,boolean live,int mode){
   DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setConnectTimeoutMs(live?4200:6500).setReadTimeoutMs(live?7200:10000).setAllowCrossProtocolRedirects(false).setUserAgent("A-Cabo/2.6").setDefaultRequestProperties(stream.headers);
   ExoPlayer p=new ExoPlayer.Builder(context,new DefaultRenderersFactory(context).setEnableDecoderFallback(true))
     .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(live?3200:4000,live?12500:18000,live?650:700,live?1500:1400).setTargetBufferBytes((live?8:12)*1024*1024).setPrioritizeTimeOverSizeThresholds(false).build())
     .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(context,http)))
     .setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).build();
   quality(p,mode);p.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);return p;
 }
 static void quality(ExoPlayer p,int mode){
   int m=Math.max(0,Math.min(QUALITY.length-1,mode));int[] w={1920,3840,1280,854},h={1080,2160,720,480},rate={12000000,35000000,6000000,2500000};
   p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setMaxVideoSize(w[m],h[m]).setMaxVideoBitrate(rate[m]).build());
 }
 static MediaItem item(String url,boolean hls){
   MediaItem.Builder b=new MediaItem.Builder().setUri(url);String low=url.toLowerCase(java.util.Locale.ROOT);
   if(hls||low.contains(".m3u8")||low.contains("format=m3u8")||low.contains("type=hls"))b.setMimeType(MimeTypes.APPLICATION_M3U8);
   else if(low.contains(".mpd")||low.contains("format=mpd"))b.setMimeType(MimeTypes.APPLICATION_MPD);
   return b.build();
 }
 static boolean canTryHls(String url,androidx.media3.common.PlaybackException e){
   String low=url.toLowerCase(java.util.Locale.ROOT);
   return !low.contains(".m3u8")&&!low.contains(".mpd")&&!low.contains(".mp4")&&!low.contains(".mkv")&&!low.startsWith("rtsp:")&&(e.getErrorCodeName().equals("ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED")||e.getErrorCodeName().equals("ERROR_CODE_PARSING_CONTAINER_MALFORMED"));
 }
}
