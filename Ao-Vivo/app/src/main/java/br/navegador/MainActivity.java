package br.navegador;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JsResult;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.webkit.ProfileStore;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;

import android.os.Build;
import android.webkit.PermissionRequest;
import android.webkit.WebResourceError;
import android.webkit.GeolocationPermissions;
import java.util.Collections;
import java.net.URI;
import java.text.Normalizer;

public class MainActivity extends Activity {
    static final String HOME = "file:///android_asset/home.html";
    ProgressBar bar;
    String blocked;
    boolean clearAfterLoad;
    Controls controls;
    View cursor;
    FileDownloads downloads;
    float dp;
    View full;
    WebChromeClient.CustomViewCallback fullCb;
    WebView popup;
    boolean privateMode;
    String profile;
    FrameLayout root;
    boolean trusted;
    private MediaSession voz;
    WebView web;
    final AtomicInteger total = new AtomicInteger();
    final Diagnostics diag=new Diagnostics();
    CentralUpdater updates;
    int textZoom;
    boolean earlyScript;
    long lastGesture,lastNotice;
    private String safePage;
    private static String recoverPage;
    boolean alive(){return web!=null&&!isDestroyed()&&!isFinishing();}

    float x = 300.0f;
    float y = 200.0f;
    private final Handler voiceHandler = new Handler(Looper.getMainLooper());
    private final String media = "(()=>{const m=Array.from(document.querySelectorAll('video,audio'));return m.find(x=>!x.paused&&!x.ended)||m.find(x=>x.currentTime>0)||m[0]})()";
    private final Runnable probe = new MediaProbe();
    private final Runnable audit = new Runnable() {
        @Override
        public void run() {
            if (MainActivity.this.web == null || MainActivity.this.isDestroyed()) {
                return;
            }
            Espaco.check(MainActivity.this, false, MainActivity.this.web);
            MainActivity.this.web.postDelayed(this, 600000L);
        }
    };

    void cleanupProfiles() {
        try {
            try {
                if (WebViewFeature.isFeatureSupported("MULTI_PROFILE")) {
                    ProfileStore ps = ProfileStore.getInstance();
                    for (String name : ps.getAllProfileNames()) {
                        if (name.startsWith("voz-private-")) {
                            try {
                                ps.deleteProfile(name);
                            } catch (RuntimeException e) {
                            }
                        }
                    }
                }
            } catch (RuntimeException e2) {
            }
        } catch (LinkageError e3) {
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(128);
        this.privateMode = this instanceof PrivateActivity;
        this.controls = new Controls(this);
        if (this.privateMode) {
            getWindow().addFlags(8192);
        }
        this.dp = getResources().getDisplayMetrics().density;
        textZoom=controls.prefs.getInt("zoom",100);
        updates=new CentralUpdater(this);
        Lists.load(this);
        this.root = new FrameLayout(this);
        if(!privateMode)cleanupProfiles();
        this.web = new WebView(this);
        if (this.privateMode) {
            try {
                if (!WebViewFeature.isFeatureSupported("MULTI_PROFILE")) {
                    throw new IllegalStateException();
                }
                this.profile = "voz-private-" + UUID.randomUUID();
                WebViewCompat.setProfile(this.web, this.profile);
            } catch (LinkageError | RuntimeException e2) {
                toast("Este WebView não oferece perfis privados. Sessão cancelada.");
                finish();
                return;
            }
        }
        this.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        this.bar.setProgressTintList(ColorStateList.valueOf(-11549705));
        this.cursor = new View(this);
        GradientDrawable q = new GradientDrawable();
        q.setShape(1);
        q.setColor(-570425345);
        q.setStroke((int) (this.dp * 3.0f), -15374912);
        this.cursor.setBackground(q);
        this.root.addView(this.web);
        this.root.addView(this.bar, new FrameLayout.LayoutParams(-1, (int) (this.dp * 5.0f)));
        this.root.addView(this.cursor, new FrameLayout.LayoutParams((int) (this.dp * 18.0f), (int) (this.dp * 18.0f)));
        setContentView(this.root);
        WebSettings s = this.web.getSettings();
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptEnabled(true);
        if (this.privateMode) {
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        }
        s.setTextZoom(100);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setGeolocationEnabled(false);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportMultipleWindows(true);
        // Conservar o agente do WebView. Não forçar o login de provedores que rejeitam apps incorporados.
        CookieManager cookies=privateMode?WebViewCompat.getProfile(web).getCookieManager():CookieManager.getInstance();
        cookies.setAcceptThirdPartyCookies(web,!privateMode&&controls.prefs.getBoolean("third",false));
        this.downloads=new FileDownloads(this);
        if(privateMode)web.setDownloadListener((u,ua,d,m,l)->toast("Downloads desativados no modo privado"));
        else web.setDownloadListener(downloads);
        web.setWebViewClient(new BrowserClient());
        this.web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                MainActivity.this.bar.setProgress(p);
                MainActivity.this.bar.setVisibility(p < 100 ? 0 : 8);
            }

            @Override public void onReceivedIcon(WebView v,Bitmap icon){
                if(alive()&&!home())controls.links.received(v.getUrl(),icon);
            }
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb){
                cb.invoke(origin,false,false);
            }
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message m){
                if(gesture&&v.getUrl()!=null&&popup==null)return articleWindow(v,m);
                record(null,"pop-up automático",true);return false;
            }
            @Override public boolean onJsAlert(WebView v,String url,String msg,JsResult r){
                if(recentGesture()||accountPage(Uri.parse(String.valueOf(url))))return false;
                r.cancel();return true;
            }
            @Override public boolean onJsConfirm(WebView v,String url,String msg,JsResult r){
                if(recentGesture()||accountPage(Uri.parse(String.valueOf(url))))return false;
                r.cancel();return true;
            }
            @Override
            public boolean onJsBeforeUnload(WebView v, String u, String m, JsResult r) {
                r.confirm();
                return true;
            }

            @Override
            public void onShowCustomView(View v, WebChromeClient.CustomViewCallback cb) {
                if(full!=null||v==null){cb.onCustomViewHidden();return;}
                MainActivity.this.full = v;
                MainActivity.this.fullCb = cb;
                MainActivity.this.root.addView(v,new FrameLayout.LayoutParams(-1,-1));
                MainActivity.this.cursor.bringToFront();
            }

            @Override public void onHideCustomView(){exitFull(false);}
        });
        if(!voiceSearch(getIntent()))web.loadUrl(HOME);
        if(!privateMode){
            root.postDelayed(()->{if(alive()){updates.check(false);Lists.refresh(this,false);}},5000L);
            String previous=recoverPage;
            recoverPage=null;
            if(previous!=null)new AlertDialog.Builder(this).setTitle("A página foi interrompida")
                .setMessage("Reabrir "+Uri.parse(previous).getHost()+"?")
                .setPositiveButton("Reabrir",(d,i)->go(previous)).setNegativeButton("Início",null).show();
        }
    }

    void prepareScript(){
        try{
            if(!Lists.js.isEmpty()&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,Lists.js,Collections.singleton("*"));
                earlyScript=true;
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    void exitFull(boolean notify){
        if(full==null)return;
        View old=full;full=null;
        WebChromeClient.CustomViewCallback cb=fullCb;fullCb=null;
        root.removeView(old);
        if(notify&&cb!=null)cb.onCustomViewHidden();
        if(web!=null)web.requestFocus();
    }
    boolean recentGesture(){return lastGesture>0&&SystemClock.elapsedRealtime()-lastGesture<2200;}
    void record(Uri u,String rule,boolean redirect){
        diag.record(this,u==null?"":u.getHost(),rule,redirect);
    }
    String reason(Uri u,boolean main){return Lists.active.decide(u.getHost(),u.getPath(),main);}
    private void hold(Uri u,String rule){
        record(u,rule,true);
        if(isWeb(u)&&reason(u,true).isEmpty()&&!Rules.sensitive(Uri.decode(u.toString())))blocked=u.toString();
        long now=SystemClock.elapsedRealtime();
        if(now-lastNotice>3500){toast(blocked==null?"Destino bloqueado":"Redirecionamento retido (☰ para conferir)");lastNotice=now;}
    }
    private void askExternal(Uri u){
        if(!alive())return;
        new AlertDialog.Builder(this).setTitle("Abrir link externo?").setMessage(u.getHost())
            .setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(dlg,index)->go(u.toString())).show();
    }
    final class BrowserClient extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r) {
            Uri u=r.getUrl();
            if(!"https".equalsIgnoreCase(u.getScheme())&&!"http".equalsIgnoreCase(u.getScheme()))return null;
            String rule=reason(u,r.isForMainFrame());
            if(rule.isEmpty())return null;
            record(u,rule,false);
            return emptyResponse();
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
            Uri u=r.getUrl();String url=u.toString();
            if("app".equals(u.getScheme())){
                if(!home()||!r.isForMainFrame())return true;
                if("app://buscar".equals(url))ask();
                else if("app://adicionar".equals(url))controls.links.edit(-1,false);
                else if(url.matches("app://site/[1-9][0-9]{0,2}"))controls.links.open(Integer.parseInt(u.getLastPathSegment()));
                return true;
            }
            if(!isWeb(u)){
                if(r.isForMainFrame())record(u,"esquema externo",true);
                return r.isForMainFrame()||!("about".equals(u.getScheme())||"blob".equals(u.getScheme())||"data".equals(u.getScheme()));
            }
            if(!controls.ready&&r.isForMainFrame()){controls.waiting=url;return true;}
            String rule=reason(u,r.isForMainFrame());
            if(!rule.isEmpty()){record(u,rule,r.isForMainFrame());return true;}
            if(!r.isForMainFrame())return false;
            String from=v.getUrl();
            String h=Rules.host(u.getHost()),path=u.getPath();
            boolean https="https".equalsIgnoreCase(u.getScheme());
            boolean gesture=r.hasGesture()&&!r.isRedirect();
            if(gesture)lastGesture=SystemClock.elapsedRealtime();
            if(home())return false;
            Uri origin=Uri.parse(String.valueOf(from));
            if(site(h).equals(site(origin.getHost()))&&(!"https".equals(origin.getScheme())||https))return false;
            if(Rules.unwanted(h,path)&&!(gesture&&recentGesture())){hold(u,"destino comercial");return true;}
            if(https&&(Rules.AUTH.contains(h)||Rules.CAPTCHA.matcher(h).find()||
                  (accountPage(Uri.parse(String.valueOf(from)))&&r.isRedirect())||
                  (Rules.flow(h,path)&&(r.isRedirect()||gesture||recentGesture()))||
                  (r.isRedirect()&&(Rules.media(path)||fileLink(u))&&(recentGesture()||trusted))))return false;
            if(gesture&&https&&(fileLink(u)||googlePage(from))){trusted=true;return false;}
            if(https&&trusted&&r.isRedirect()&&googlePage(from))return false;
            if(gesture&&https){askExternal(u);return true;}
            hold(u,"mudança de domínio sem confirmação");return true;
        }
        @Override public void onPageStarted(WebView v,String url,Bitmap icon) {
            blocked=null; safePage=null;
            boolean local=HOME.equals(url);
            cursor.setVisibility(local||controls.prefs.getBoolean("focus",false)?View.GONE:View.VISIBLE);
            v.getSettings().setTextZoom(local?100:textZoom);
            move(0,0,0);
            if(voz!=null)voz.setActive(false);
            voiceHandler.removeCallbacks(probe);
        }
        @Override public void onPageFinished(WebView v,String url){
            if(v!=web||url==null||!url.equals(v.getUrl()))return;
            trusted=false;
            if(clearAfterLoad){v.clearHistory();clearAfterLoad=false;}
            if(home()){
                js("if(typeof st==='function')st("+total.get()+","+diag.redirects.get()+")");
                controls.home();
            }else if(isWeb(Uri.parse(url))){
                if(!earlyScript&&!accountPage(Uri.parse(url)))js(Lists.js);
                controls.remember(url);
                if(!privateMode&&controls.saveable(url)&&Uri.parse(url).getQuery()==null)safePage=url;
                if(voz!=null){voiceHandler.removeCallbacks(probe);voiceHandler.postDelayed(probe,850);}
            }
        }
        @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
            if(r.isForMainFrame()&&e.getErrorCode()!=ERROR_UNSUPPORTED_SCHEME){
                diag.network.incrementAndGet();toast("Falha ao abrir a página. Confira a conexão ou use Voltar.");
            }else if(Rules.media(r.getUrl().getPath()))diag.media.incrementAndGet();
        }
        @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse resp){
            if(r.isForMainFrame())diag.network.incrementAndGet();
            else if(Rules.media(r.getUrl().getPath()))diag.media.incrementAndGet();
        }
        @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
            if(v!=web)return true;
            releaseVoice();exitFull(false);closePopup();
            v.removeCallbacks(audit);root.removeView(v);web=null;v.destroy();
            if(!privateMode)recoverPage=safePage;
            if(!isFinishing())recreate();
            return true;
        }
    }
    static WebResourceResponse emptyResponse(){
        return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
    }
    static boolean isWeb(Uri u) {
        if(u==null||!("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme())))return false;
        if(u.getHost()==null||u.getHost().isEmpty()||u.getUserInfo()!=null||u.toString().length()>8192)return false;
        try{
            URI checked=new URI(u.toString());
            return checked.getRawUserInfo()==null&&checked.getHost()!=null&&checked.getHost().equalsIgnoreCase(u.getHost())
                &&checked.getPort()<=65535;
        }catch(Exception e){return false;}
    }
    static boolean fileLink(Uri u) {
        String path = u.getPath();
        return isWeb(u) && path != null && path.toLowerCase(Locale.ROOT).matches(".*\\.(apk|zip|pdf|txt|7z|rar|m3u8?|mp[34]|mkv|webm|png|jpe?g|webp|docx?|xlsx?)$");
    }

    static boolean youtubePage(String url) {
        if (url == null) {
            return false;
        }
        Uri u = Uri.parse(url);
        return isWeb(u) && "https".equals(u.getScheme()) && Arrays.asList("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "accounts.youtube.com").contains(u.getEncodedAuthority());
    }

    static boolean accountPage(Uri u) {
        return isWeb(u) && "https".equals(u.getScheme()) && ("accounts.google.com".equals(u.getEncodedAuthority()) || "accounts.youtube.com".equals(u.getEncodedAuthority()));
    }

    static boolean googlePage(String url) {
        if (url == null) {
            return false;
        }
        Uri u = Uri.parse(url);
        if (!isWeb(u) || !"https".equalsIgnoreCase(u.getScheme())) {
            return false;
        }
        String h = u.getHost().toLowerCase(Locale.ROOT);
        return h.matches("(?:(?:www|news|m)\\.)?google\\.com(?:\\.br)?");
    }

    void closePopup(){
        if(popup!=null){WebView w=popup;popup=null;w.destroy();}
    }
    boolean articleWindow(WebView parent,Message result){
        if(popup!=null||!(result.obj instanceof WebView.WebViewTransport))return false;
        final String original=parent.getUrl();
        WebView child=new WebView(this);
        if(privateMode){
            try{WebViewCompat.setProfile(child,profile);}
            catch(RuntimeException|LinkageError e){child.destroy();return false;}
        }
        popup=child;
        child.getSettings().setAllowFileAccess(false);
        child.getSettings().setAllowContentAccess(false);
        child.getSettings().setJavaScriptEnabled(false);
        child.setWebViewClient(new WebViewClient(){
            void follow(Uri uri){
                if(popup!=child||"about:blank".equals(uri.toString()))return;
                root.post(()->{
                    if(popup!=child)return;
                    closePopup();
                    if(!alive()||parent!=web||!original.equals(web.getUrl()))return;
                    if(!isWeb(uri)||!reason(uri,true).isEmpty()){record(uri,"pop-up publicitário",true);return;}
                    String host=Rules.host(uri.getHost());
                    if(Rules.unwanted(host,uri.getPath())){hold(uri,"janela comercial");return;}
                    if("https".equals(uri.getScheme())&&(googlePage(original)||accountPage(uri)||
                          (youtubePage(original)&&youtubePage(uri.toString()))||fileLink(uri)||
                          site(host).equals(site(Uri.parse(original).getHost()))))go(uri.toString());
                    else askExternal(uri);
                });
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(r.isForMainFrame())follow(r.getUrl());return true;
            }
            @Override public void onPageStarted(WebView v,String url,Bitmap icon){if(url!=null)follow(Uri.parse(url));}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){return emptyResponse();}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){if(v==popup)closePopup();return true;}
        });
        ((WebView.WebViewTransport)result.obj).setWebView(child);result.sendToTarget();
        root.postDelayed(()->{if(popup==child)closePopup();},6000);return true;
    }
    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        if (this.downloads == null || !this.downloads.permission(request, results)) {
            super.onRequestPermissionsResult(request, permissions, results);
        }
    }

    @Override
    protected void onDestroy() {
        if(updates!=null)updates.close();
        exitFull(false);
        if (this.downloads != null) {
            this.downloads.close();
        }
        if (this.popup != null) {
            this.popup.destroy();
            this.popup = null;
        }
        releaseVoice();
        if (this.web != null) {
            this.web.removeCallbacks(this.audit);
            if (this.web.getParent() == this.root) {
                this.root.removeView(this.web);
            }
            this.web.destroy();
            this.web = null;
        }
        if (this.profile != null) {
            try {
                ProfileStore.getInstance().deleteProfile(this.profile);
            } catch (LinkageError e) {
            } catch (RuntimeException e2) {
            }
        }
        super.onDestroy();
    }

    static String site(String h) {
        return h == null ? "" : h.toLowerCase(Locale.ROOT).replaceFirst("^www[.]", "").replaceFirst("[.]$", "");
    }

    boolean home() {
        return web!=null&&HOME.equals(this.web.getUrl());
    }

    void go(String url) {
        if (this.web == null) {
            return;
        }
        if (!HOME.equals(url)) {
            if (!this.controls.ready) {
                this.controls.waiting = url;
                return;
            } else if (!this.controls.valid(url)) {
                toast("Endereço inválido ou bloqueado");
                return;
            }
        }
        this.trusted = true;
        this.web.loadUrl(url);
    }
    void toHome(){
        exitFull(true);closePopup();controls.waiting=null;blocked=null;
        clearAfterLoad=true;go(HOME);
    }
    public void command(String op) {
        if (alive()&&!home()) {
            js("(()=>{const v=(()=>{const m=Array.from(document.querySelectorAll('video,audio'));return m.find(x=>!x.paused&&!x.ended)||m.find(x=>x.currentTime>0)||m[0]})();if(v){" + op + "}})()");
        }
    }

    private void enableVoice() {
        if (this.voz != null) {
            return;
        }
        this.voz = new MediaSession(this, "AoVivo");
        this.voz.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                MainActivity.this.command("v.play()");
            }

            @Override
            public void onPause() {
                MainActivity.this.command("v.pause()");
            }

            @Override
            public void onStop() {
                MainActivity.this.command("v.pause();if(Number.isFinite(v.duration))v.currentTime=0");
            }

            @Override
            public void onSeekTo(long pos) {
                MainActivity.this.command("if(Number.isFinite(v.duration))v.currentTime=Math.min(v.duration," + Math.max(0L, pos) + "/1000)");
            }

            @Override
            public void onRewind() {
                MainActivity.this.command("if(Number.isFinite(v.duration))v.currentTime=Math.max(0,v.currentTime-10)");
            }

            @Override
            public void onFastForward() {
                MainActivity.this.command("if(Number.isFinite(v.duration))v.currentTime=Math.min(v.duration,v.currentTime+10)");
            }
        }, this.voiceHandler);
        if(!home()&&web.getUrl()!=null)this.probe.run();
    }

    private void releaseVoice() {
        this.voiceHandler.removeCallbacks(this.probe);
        if (this.voz != null) {
            this.voz.release();
            this.voz = null;
        }
    }

    class MediaProbe implements Runnable {
        @Override public void run(){
            final MediaSession owner=voz;
            if(owner==null||web==null||home())return;
            web.evaluateJavascript("(()=>{const v="+media+";const s=window.__aoVivo;let e=0;if(s){e=s.errors;s.errors=0}return [e,v&&!v.ended?[(v.paused?2:3),Math.round((v.currentTime||0)*1000),Number.isFinite(v.duration)?Math.round(v.duration*1000):-1,v.playbackRate]:null]})()",raw->{
                if(voz!=owner||!alive()||home())return;
                try{
                    JSONArray sample=new JSONArray(raw);
                    diag.media.addAndGet(Math.min(50,Math.max(0,sample.optInt(0))));
                    updateMedia(owner,sample.optString(1,"null"));
                }catch(Exception e){owner.setActive(false);}
            });
            voiceHandler.postDelayed(this,owner.isActive()?2000:5000);
        }
        void updateMedia(MediaSession owner,String raw) {
            if (MainActivity.this.voz != owner) {
                return;
            }
            if (raw != null) {
                try {
                    if (!raw.equals("null")) {
                        JSONArray a = new JSONArray(raw);
                        int st = a.getInt(0);
                        long duration = a.getLong(2);
                        if (st != 2 || owner.isActive()) {
                            owner.setPlaybackState(new PlaybackState.Builder().setActions((duration > 0 ? 328L : 0L) | 519).setState(st, a.getLong(1), st == 3 ? (float) a.getDouble(3) : 0.0f).build());
                            if (!owner.isActive()) {
                                owner.setActive(true);
                            }
                            return;
                        }
                        return;
                    }
                } catch (Exception e) {
                    owner.setActive(false);
                    return;
                }
            }
            owner.setActive(false);
        }
    }

    static String normalize(String value){
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT).trim(),Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").replaceAll("\\s+"," ");
    }
    private boolean voiceSearch(Intent i) {
        String q;
        if (i == null || !"android.intent.action.SEARCH".equals(i.getAction()) || (q = i.getStringExtra("query")) == null || q.trim().isEmpty() || q.length() > 400) {
            return false;
        }
        String search=q.trim();
        String text=normalize(search);
        if(text.matches("(pausar|pause|parar|reproduzir|continuar|avancar|retroceder|voltar dez segundos|voltar 10 segundos)( o video)?")){
            if(text.startsWith("paus")||text.startsWith("parar"))command("v.pause()");
            else if(text.startsWith("reproduzir")||text.startsWith("continuar"))command("v.play()");
            else seek(text.startsWith("avancar")?10:-10);
            return true;
        }
        if(text.startsWith("abrir ")){
            String target=text.substring(6).replaceFirst("^(?:o |a |atalho |favorito )","");
            if(target.equals("favoritos")){controls.favorites(false);return web.getUrl()!=null;}
            if(target.equals("inicio")){toHome();return true;}
            for(Shortcuts.Item item:controls.links.items)
                if(normalize(item.name).equals(target)){go(item.url);return true;}
            for(int f=0;f<3;f++)for(String s:controls.prefs.getString("folder"+f,"").split("\n")){
                String host=site(Uri.parse(s).getHost());
                if(!s.isEmpty()&&(target.equals(host)||target.equals(host.split("\\.")[0]))){go(s);return true;}
            }
            String addr=search.substring(6).trim();
            if(addr.contains(".")&&!addr.contains(" ")){go(addr.contains("://")?addr:"https://"+addr);return true;}
            search=target;
        }else search=search.replaceFirst("(?iu)^(?:pesquisar|buscar|procurar)\\s+","");
        go("https://www.google.com/search?q="+Uri.encode(search));
        return true;
    }
    void seek(int delta){command("if(v.seekable.length){let n=v.seekable.length-1;v.currentTime=Math.max(v.seekable.start(n),Math.min(v.seekable.end(n),v.currentTime+("+delta+")))}");}
    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        voiceSearch(i);
    }

    void js(String code) {
        if(alive())this.web.evaluateJavascript(code,null);
    }

    void toast(String t) {
        Toast.makeText(this, t, 0).show();
    }

    void abrir(String url) {
        go(url);
    }

    void ask() {
        final EditText e = new EditText(this);
        e.setSingleLine();
        e.setImeOptions(2);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Pesquisar ou digitar endereço").setView(e).setPositiveButton("Abrir",null).setNegativeButton("Cancelar",null).create();
        e.setOnEditorActionListener((v,i,event)->submit(e,d));
        d.show();
        d.getButton(-1).setOnClickListener(v->submit(e,d));
        e.requestFocus();
    }
    boolean submit(EditText e,AlertDialog d) {
        String t = e.getText().toString().trim();
        if (t.isEmpty()) {
            return true;
        }
        d.dismiss();
        if (t.startsWith("https://") || t.startsWith("http://")) {
            abrir(t);
        } else if (t.contains(".") && !t.contains(" ")) {
            abrir("https://" + t);
        } else {
            go("https://www.google.com/search?q=" + Uri.encode(t));
        }
        return true;
    }

    void move(int dx, int dy, int repeat) {
        if (this.root.getWidth() == 0) {
            return;
        }
        float step=(4+Math.min(38,repeat*2.4f))*dp*controls.prefs.getInt("speed",100)/100f;
        float maxX = this.root.getWidth() - (this.dp * 18.0f);
        float maxY = this.root.getHeight() - (this.dp * 18.0f);
        float nx = this.x + (dx * step);
        float ny = this.y + (dy * step);
        if(full==null) {
            int sx=nx<0||nx>maxX?(int)(dx*step*2.5f):0;
            int sy=ny<0||ny>maxY?(int)(dy*step*2.5f):0;
            if(sx!=0||sy!=0)web.scrollBy(sx,sy);
        }
        this.x = Math.max(0.0f, Math.min(nx, maxX));
        this.y = Math.max(0.0f, Math.min(ny, maxY));
        this.cursor.setX(this.x);
        this.cursor.setY(this.y);
        this.cursor.animate().cancel();
        this.cursor.setAlpha(1.0f);
        this.cursor.animate().alpha(0.0f).setStartDelay(5000L);
    }

    void click() {
        move(0, 0, 0);
        final View target = this.full != null ? this.full : this.web;
        final long t = SystemClock.uptimeMillis();
        touch(target, t, 0);
        lastGesture=SystemClock.elapsedRealtime();
        target.postDelayed(()->{if(alive()&&(target==web||target==full))touch(target,t,1);},55L);
    }
    void touch(View v, long down, int action) {
        MotionEvent m = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, this.x + (this.dp * 9.0f), this.y + (this.dp * 9.0f), 0);
        m.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        v.dispatchTouchEvent(m);
        m.recycle();
    }

    void shortMenu() {
        if (this.blocked == null) {
            this.controls.menu();
            return;
        }
        final String dest = this.blocked;
        this.blocked = null;
        new AlertDialog.Builder(this).setTitle("Redirecionamento retido").setMessage(Uri.parse(dest).getHost())
            .setNeutralButton("Menu",(d,n)->controls.menu()).setNegativeButton("Cancelar",null)
            .setPositiveButton("Abrir",(d,n)->go(dest)).show();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(!alive())return super.dispatchKeyEvent(e);
        if(Espaco.menu(this,e,web))return true;
        int k=e.getKeyCode();
        boolean ok=k==23||k==66||k==KeyEvent.KEYCODE_NUMPAD_ENTER;
        int dx=k==21?-1:k==22?1:0,dy=k==19?-1:k==20?1:0;
        if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||
                k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||k==KeyEvent.KEYCODE_MEDIA_REWIND){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                if(k==KeyEvent.KEYCODE_MEDIA_REWIND||k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)seek(k==KeyEvent.KEYCODE_MEDIA_REWIND?-10:10);
                else command(k==KeyEvent.KEYCODE_MEDIA_PAUSE?"v.pause()":k==KeyEvent.KEYCODE_MEDIA_PLAY?"v.play()":"v.paused?v.play():v.pause()");
            }
            return true;
        }
        if(!ok&&dx==0&&dy==0)return super.dispatchKeyEvent(e);
        if(ok)lastGesture=SystemClock.elapsedRealtime();
        if(!home()&&controls.prefs.getBoolean("focus",false))return super.dispatchKeyEvent(e);
        if(e.getAction()!=0||(ok&&e.getRepeatCount()>0))return true;
        if(home())js(ok?"if(typeof ok==='function')ok()":"if(typeof mv==='function')mv("+((dy*4)+dx)+")");
        else if(ok)click();else move(dx,dy,e.getRepeatCount());
        return true;
    }
    @Override
    protected void onStop() {
        super.onStop();
        if (this.web == null || this.privateMode) {
            return;
        }
        Espaco.check(this, false, this.web);
    }

    @Override
    protected void onPause() {
        if (this.web != null) {
            this.web.removeCallbacks(this.audit);
        }
        releaseVoice();
        super.onPause();
        if (this.web != null) {
            this.web.onPause();
            if(!privateMode)new Thread(()->CookieManager.getInstance().flush(),"Cookies").start();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (this.web == null || isFinishing()) {
            return;
        }
        this.web.onResume();
        enableVoice();
        if (!this.privateMode) {
            this.web.post(this.audit);
        }
    }

    @Override public void onBackPressed(){
        if(full!=null){exitFull(true);return;}
        if(popup!=null){closePopup();return;}
        if(web==null||home()){super.onBackPressed();return;}
        if(web.canGoBack())web.goBack();else toHome();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==701&&updates!=null)updates.permissionResult();
    }
}
