package com.firetv.internet;

import android.app.*;
import android.app.SearchManager;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Navegador exclusivo para TV: UI nativa e uma única WebView viva, mesmo com várias abas. */
public final class MainActivity extends Activity implements HomeView.Actions {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ArrayList<Tab> tabs=new ArrayList<>();
    private int active=0;
    private static final int MAX_TABS=6;
    private static final long CACHE_INTERVAL=30000;
    private FrameLayout root,webArea;
    private LinearLayout browser,toolbar;
    private HomeView home;
    private WebView web;
    private PointerLayer pointer;
    private Button shieldButton,menuButton;
    private TextView pageTitle;
    private View fullView;
    private FrameLayout fullscreenLayer;
    private androidx.webkit.ScriptHandler shieldScript;
    private String compatHost="", lastIssue="Nenhum erro registrado";
    private boolean pageLoading=false;
    private WebChromeClient.CustomViewCallback fullCallback;
    private BookmarkStore store;
    private SiteIcons icons;
    private FilterStore filters;
    private CacheManager cache;
    private CentralUpdater updater;
    private boolean atHome=true,pointerMode=true,foreground=false;
    private volatile boolean shield=true;
    private String agent="Mobile",shieldJs="",nativeUa="";
    private volatile String currentPage="";
    private String playerJs="";
    private volatile String adsHost="";
    private long lastTap=-1,nativeStart=-1;
    private int pageSerial;
    private boolean checkingBack;
    private String allowedOnce="";
    private long allowedUntil=0,legacyGestureUntil=0;
    private final AtomicInteger blocked=new AtomicInteger();
    private int popupCount=0;
    private static class Tab{String url="",title="Nova aba";Bundle snapshot;}
    private final Runnable clock=new Runnable(){public void run(){if(home!=null)home.tick();ui.postDelayed(this,60000-System.currentTimeMillis()%60000);}};
    private final Runnable maintenance=new Runnable(){public void run(){measure(false);ui.postDelayed(this,CACHE_INTERVAL);}};
    private final Runnable shieldCounter=new Runnable(){public void run(){
        if(home!=null)home.updateProtection();
        if(web!=null&&foreground&&!atHome&&fullView==null&&!pageLoading&&toolbar!=null&&toolbar.getVisibility()==View.VISIBLE){if(shield)web.evaluateJavascript("Number(window.__internetPopupCount || 0)",value->{try{popupCount=Integer.parseInt(value);}catch(Exception ignored){}});renderShield();}
        ui.postDelayed(this,1000);
    }};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();store=new BookmarkStore(this);icons=new SiteIcons(this);filters=new FilterStore(this);cache=new CacheManager(this);updater=new CentralUpdater(this);
        shield=store.prefs.getBoolean("shield",true);if(!store.prefs.getBoolean("shield_v101",false)){shield=true;store.prefs.edit().putBoolean("shield",true).putBoolean("shield_v101",true).apply();}agent=store.prefs.getString("agent","Mobile");shieldJs=readAsset("shield.js");playerJs=readAsset("player.js");
        root=new FrameLayout(this);root.setBackgroundColor(TvUi.BG);getWindow().setStatusBarColor(TvUi.BG);getWindow().setNavigationBarColor(TvUi.BG);setContentView(root);tabs.add(new Tab());
        if(state!=null){
            ArrayList<String> urls=state.getStringArrayList("urls");if(urls!=null&&!urls.isEmpty()){tabs.clear();for(String u:urls){Tab t=new Tab();t.url=Urls.web(u)?u:"";tabs.add(t);}active=Math.min(tabs.size()-1,Math.max(0,state.getInt("active",0)));}
        }
        showHome();filters.refresh(false,()->ui.post(()->renderShield()));
        ui.post(clock);ui.postDelayed(maintenance,CACHE_INTERVAL);ui.post(shieldCounter);
        // Intercepta também recursos de service worker quando suportado pela WebView.
        if(Build.VERSION.SDK_INT>=24)try{ServiceWorkerController sc=ServiceWorkerController.getInstance();sc.getServiceWorkerWebSettings().setAllowFileAccess(false);sc.getServiceWorkerWebSettings().setAllowContentAccess(false);
            sc.setServiceWorkerClient(new WorkerClient(this));
        }catch(RuntimeException|LinkageError ignored){}
        if(state!=null&&!state.getBoolean("home",true)&&!tabs.get(active).url.isEmpty())showBrowser();
        route(getIntent());
    }
    private static final class WorkerClient extends ServiceWorkerClient {
        private final java.lang.ref.WeakReference<MainActivity> owner;
        WorkerClient(MainActivity a){owner=new java.lang.ref.WeakReference<>(a);}
        @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){MainActivity a=owner.get();return a==null||a.isDestroyed()?null:a.intercept(r);}
    }
    private String readAsset(String file){try(InputStream in=getAssets().open(file);ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;)o.write(b,0,n);return o.toString("UTF-8");}catch(IOException e){return "";}}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)immersive();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);route(i);}
    private void route(Intent i){
        if(i==null||!"com.firetv.central.OPEN".equals(i.getAction()))return;
        String q=i.getStringExtra(SearchManager.QUERY);if(q==null||q.trim().isEmpty()){showHome();return;}if(q.length()>240)return;
        String low=q.toLowerCase(Locale.ROOT).replace("multinacionais","multicanais");
        for(BookmarkStore.Item f:store.favorites){if(f.name.toLowerCase(Locale.ROOT).split(" •")[0].equals(low)){navigate(f.url);return;}}
        navigate(Urls.address(q));
    }
    private void showHome(){
        exitFullscreen();lastTap=-1;
        if(!adsHost.isEmpty())hibernate(true);
        atHome=true;pointerMode=false;
        if(web!=null){pauseMedia();web.onPause();web.pauseTimers();}
        root.removeAllViews();home=new HomeView(this,store,icons,this);root.addView(home,new FrameLayout.LayoutParams(-1,-1));measure(false);
    }
    private void showBrowser(){
        atHome=false;home=null;pointerMode=true;
        root.removeAllViews();browser=TvUi.column(this);browser.setBackgroundColor(TvUi.BG);root.addView(browser,new FrameLayout.LayoutParams(-1,-1));
        toolbar=TvUi.row(this);toolbar.setPadding(TvUi.dp(this,8),TvUi.dp(this,4),TvUi.dp(this,8),TvUi.dp(this,4));
        toolbar.setBackgroundColor(TvUi.BG);menuButton=TvUi.button(this,"Início",this::showHome);toolbar.addView(menuButton,new LinearLayout.LayoutParams(TvUi.dp(this,78),TvUi.dp(this,43)));TvUi.gap(toolbar,7);
        Button address=TvUi.button(this,"Endereço",this::address);toolbar.addView(address,new LinearLayout.LayoutParams(TvUi.dp(this,102),TvUi.dp(this,43)));TvUi.gap(toolbar,6);
        pageTitle=TvUi.text(this,tabs.get(active).title,16,TvUi.TEXT);pageTitle.setSingleLine(true);pageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);toolbar.addView(pageTitle,new LinearLayout.LayoutParams(0,-2,1));
        shieldButton=TvUi.button(this,"Escudo • 0",this::shieldDialog);toolbar.addView(shieldButton,new LinearLayout.LayoutParams(TvUi.dp(this,145),TvUi.dp(this,43)));TvUi.gap(toolbar,6);
        Button menu=TvUi.button(this,"Menu",this::browserMenu);toolbar.addView(menu,new LinearLayout.LayoutParams(TvUi.dp(this,76),TvUi.dp(this,43)));browser.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));toolbar.setVisibility(View.GONE);
        webArea=new FrameLayout(this);browser.addView(webArea,new LinearLayout.LayoutParams(-1,0,1));
        if(web==null)createWeb();else{if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);web.onResume();web.resumeTimers();}
        web.onResume();web.resumeTimers();webArea.addView(web,new FrameLayout.LayoutParams(-1,-1));
        pointer=new PointerLayer(this);webArea.addView(pointer,new FrameLayout.LayoutParams(-1,-1));web.requestFocus();
        renderShield();
    }
    private void createWeb(){
        web=new WebView(this);web.setBackgroundColor(0xff101010);web.setFocusable(true);web.setFocusableInTouchMode(true);
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setBuiltInZoomControls(false);s.setDisplayZoomControls(false);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setGeolocationEnabled(false);nativeUa=s.getUserAgentString();applyAgent();
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setDownloadListener((url,ua,disposition,mime,length)->toast("Downloads de sites desativados. Atualizações somente pela Central."));
        web.setWebViewClient(new BrowserClient());web.setWebChromeClient(new ChromeClient());
        configureShield();
        Tab t=tabs.get(active);boolean restored=false;
        if(t.snapshot!=null){try{restored=web.restoreState(t.snapshot)!=null;}catch(RuntimeException ignored){}}
        t.snapshot=null;
        if(!restored&&Urls.web(t.url)){applySiteSettings(t.url);authorize(t.url);pageLoading=true;web.loadUrl(t.url);}
    }
    private String pageScripts(){
        if(!shield)return playerJs;
        String host=org.json.JSONObject.quote(compatHost),ads=org.json.JSONObject.quote(adsHost);
        return playerJs+"\n;window.__internetCompat=("+host+"!==''&&location.hostname==="+host+");"+
            "window.__internetSiteAds=("+ads+"!==''&&location.hostname==="+ads+");\n"+shieldJs;
    }
    private void configureShield(){
        if(shieldScript!=null){try{shieldScript.remove();}catch(RuntimeException|LinkageError ignored){}shieldScript=null;}
        if(web!=null)try{
            if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
                shieldScript=WebViewCompat.addDocumentStartJavaScript(web,pageScripts(),Collections.singleton("*"));
        }catch(RuntimeException|LinkageError ignored){}
    }
    private void applySiteSettings(String url){
        if(web==null)return;
        String host=Urls.host(url);boolean changed=false;
        if(!adsHost.isEmpty()&&!host.equals(adsHost)){adsHost="";changed=true;}
        if(!compatHost.isEmpty()&&!host.equals(compatHost)){compatHost="";changed=true;}
        if(changed)configureShield();
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,!compatHost.isEmpty()&&host.equals(compatHost));
    }
    private void injectFallback(WebView v,String url){
        if(v==web&&shieldScript==null&&Urls.web(url)&&Objects.equals(url,v.getUrl()))v.evaluateJavascript(pageScripts(),null);
    }
    private void applyAgent(){
        if(web==null)return;
        String ua=nativeUa;
        java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("Chrome/([0-9.]+)").matcher(nativeUa);
        if(matcher.find()){
            String chrome=matcher.group(1);
            // Mantém a versão real do motor, sem anunciar uma versão fixada e desatualizada.
            if("Desktop".equals(agent))ua="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"+chrome+" Safari/537.36";
            if("TV".equals(agent))ua="Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"+chrome+" Safari/537.36";
        }
        web.getSettings().setUserAgentString(ua);
    }
    private void authorize(String url){allowedOnce=url;allowedUntil=SystemClock.elapsedRealtime()+10000;currentPage=url;}
    private void navigate(String url){
        if(!Urls.web(url)){toast("Endereço HTTP/HTTPS inválido");return;}
        legacyGestureUntil=0;
        if(shield&&filters.blocks(url,url)){lastIssue="Domínio bloqueado pelo escudo: "+Urls.host(url);toast(lastIssue);blocked.incrementAndGet();return;}
        exitFullscreen();if(atHome){Tab t=tabs.get(active);if(web==null){t.url="";t.snapshot=null;}showBrowser();}
        applySiteSettings(url);authorize(url);lastIssue="Carregando…";pageLoading=true;web.loadUrl(url);
    }
    private AlertDialog externalDialog;
    private void confirmExternal(String to){if(isFinishing()||isDestroyed()||atHome||externalDialog!=null)return;externalDialog=new AlertDialog.Builder(this).setTitle("Abrir outro site?").setMessage("Destino: "+Urls.host(to)+"\nSe você estava tentando reproduzir um vídeo, cancele para manter a página atual.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,w)->navigate(to)).create();externalDialog.setOnDismissListener(d->externalDialog=null);externalDialog.show();}
    private boolean explicitlyAllowed(String to){boolean ok=SystemClock.elapsedRealtime()<=allowedUntil&&to.equals(allowedOnce);if(ok){allowedOnce="";allowedUntil=0;}return ok;}
    private WebResourceResponse intercept(WebResourceRequest r){return intercept(r.getUrl().toString(),r.isForMainFrame());}
    private boolean filterRequest(String url,boolean main){
        String page=currentPage,exception=adsHost;
        return shield&&(main||!Urls.allowsSiteAds(exception,page))&&filters.blocks(url,page);
    }
    private WebResourceResponse intercept(String u,boolean main){
        if(filterRequest(u,main)){blocked.incrementAndGet();return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
        return null;
    }
    private final class BrowserClient extends WebViewClient{
        @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return intercept(r);}
        @Override public WebResourceResponse shouldInterceptRequest(WebView v,String url){return intercept(url,true);}
        @Override public boolean shouldOverrideUrlLoading(WebView v,String to){return decideNavigation(to,true,legacyGesture(),false);}
        private boolean legacyGesture(){boolean ok=legacyGestureUntil>0&&SystemClock.elapsedRealtime()<=legacyGestureUntil;legacyGestureUntil=0;return ok;}
        @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
            return decideNavigation(r.getUrl().toString(),r.isForMainFrame(),r.hasGesture(),Build.VERSION.SDK_INT>=24&&r.isRedirect());
        }
        private boolean decideNavigation(String to,boolean main,boolean userGesture,boolean redirect){
            if(!Urls.web(to)){
                // URLs blob/data de recursos não são handoffs de app; jamais abra intent/market externos.
                if(!main&&(to.startsWith("blob:")||to.startsWith("data:")||to.equals("about:blank")))return false;
                blocked.incrementAndGet();if(main)toast("Abertura de aplicativo externo bloqueada");return true;
            }
            if(filterRequest(to,main)){blocked.incrementAndGet();if(main)lastIssue="Endereço bloqueado por filtro: "+Urls.host(to);return true;}
            if(!main)return false;
            boolean trusted=explicitlyAllowed(to);
            boolean gesture=userGesture&&!redirect;
            if(shield&&!trusted&&gesture&&Urls.requiresExternalConfirmation(currentPage,to)){blocked.incrementAndGet();lastIssue="Navegação externa aguardando confirmação: "+Urls.host(to);confirmExternal(to);return true;}
            if(!shield||Urls.navigationAllowed(currentPage,to,gesture,trusted,false)){applySiteSettings(to);return false;}
            blocked.incrementAndGet();
            lastIssue="Redirecionamento não solicitado bloqueado: "+Urls.host(to);
            return true;
        }
        @Override public void onPageStarted(WebView v,String url,Bitmap b){
            if(v!=web)return;
            pageSerial++;lastTap=-1;checkingBack=false;
            if(Urls.web(url)){pageLoading=true;legacyGestureUntil=0;applySiteSettings(url);currentPage=url;allowedOnce="";allowedUntil=0;tabs.get(active).url=url;blocked.set(0);popupCount=0;if(pageTitle!=null)pageTitle.setText(Urls.host(url));}
        }
        @Override public void onPageFinished(WebView v,String url){
            if(v!=web||!Objects.equals(url,v.getUrl()))return;
            if(Urls.web(url)){icons.fetchVisited(url);currentPage=url;Tab t=tabs.get(active);t.url=url;t.title=v.getTitle()==null?Urls.host(url):v.getTitle();if(pageTitle!=null)pageTitle.setText(t.title);store.visit(t.title,url);}
            pageLoading=false;if("Carregando…".equals(lastIssue))lastIssue="Página carregada";injectFallback(v,url);if(Urls.youtubeHost(Urls.host(url)))ui.postDelayed(()->checkYoutube(v,url),3000);
        }
        @Override public void onReceivedError(WebView v,int errorCode,String description,String failingUrl){if(Build.VERSION.SDK_INT<23&&v==web){pageLoading=false;lastIssue="Falha de carregamento ("+errorCode+"): "+description;}}
        @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
            if(v==web&&r.isForMainFrame()){pageLoading=false;lastIssue="Falha de carregamento ("+e.getErrorCode()+"): "+e.getDescription();if(foreground&&!atHome)toast("Página não carregou. Menu → Diagnóstico.");}
        }
        @Override public void onPageCommitVisible(WebView v,String url){injectFallback(v,url);}
        @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){if(v==web&&r.isForMainFrame()){pageLoading=false;lastIssue="Resposta HTTP "+response.getStatusCode();}}
        @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();lastIssue="Certificado HTTPS inválido";pageLoading=false;toast("Certificado HTTPS inválido: acesso cancelado.");}
        @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
            if(v==web){
                shieldScript=null;adsHost="";pageLoading=false;lastIssue="Renderização interrompida";
                if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);v.destroy();web=null;exitFullscreen();
                if(!atHome&&!isFinishing()){showHome();toast("A página foi encerrada para liberar memória. Abra novamente.");}
            }else v.destroy();
            return true;
        }
    }
    private final class ChromeClient extends WebChromeClient{
        @Override public void onReceivedIcon(WebView v,Bitmap icon){if(v==web&&icon!=null)icons.remember(v.getUrl(),icon);}
        @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message result){blocked.incrementAndGet();return false;}
        @Override public boolean onJsAlert(WebView v,String u,String m,JsResult r){if(!shield)return false;blocked.incrementAndGet();r.cancel();return true;}
        @Override public boolean onJsConfirm(WebView v,String u,String m,JsResult r){if(!shield)return false;blocked.incrementAndGet();r.cancel();return true;}
        @Override public boolean onJsPrompt(WebView v,String u,String m,String d,JsPromptResult r){if(!shield)return false;blocked.incrementAndGet();r.cancel();return true;}
        @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
        @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){c.invoke(o,false,false);}
        @Override public void onShowCustomView(View v,CustomViewCallback callback){
            if(fullView!=null||atHome||web==null||isFinishing()||v.getParent()!=null){callback.onCustomViewHidden();return;}
            nativeStart=SystemClock.uptimeMillis();fullView=v;fullCallback=callback;fullscreenLayer=new FrameLayout(MainActivity.this);fullscreenLayer.setBackgroundColor(android.graphics.Color.BLACK);
            fullscreenLayer.addView(v,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));root.addView(fullscreenLayer,new FrameLayout.LayoutParams(-1,-1));
            pointer=new PointerLayer(MainActivity.this);fullscreenLayer.addView(pointer,new FrameLayout.LayoutParams(-1,-1));pointerMode=true;v.requestFocus();immersive();
            v.postOnAnimation(()->{if(fullView==v){v.requestLayout();v.invalidate();}});
        }
        @Override public void onHideCustomView(){exitFullscreen();}
    }
    private void exitFullscreen(){
        if(fullView==null)return;
        FrameLayout overlay=fullscreenLayer;fullscreenLayer=null;fullView=null;WebChromeClient.CustomViewCallback cb=fullCallback;fullCallback=null;
        if(overlay!=null){root.removeView(overlay);overlay.removeAllViews();}
        lastTap=-1;if(cb!=null)cb.onCustomViewHidden();
        if(!atHome&&webArea!=null&&web!=null){pointer=new PointerLayer(this);while(webArea.getChildCount()>1)webArea.removeViewAt(webArea.getChildCount()-1);webArea.addView(pointer,new FrameLayout.LayoutParams(-1,-1));pointerMode=true;web.requestFocus();web.requestLayout();web.postInvalidateOnAnimation();}immersive();
    }
    private void goBackPage(){
        if(web==null||!web.canGoBack()){showHome();return;}WebBackForwardList list=web.copyBackForwardList();int ix=list.getCurrentIndex()-1;
        if(ix>=0){WebHistoryItem item=list.getItemAtIndex(ix);if(item!=null&&Urls.web(item.getUrl())){applySiteSettings(item.getUrl());authorize(item.getUrl());}}
        web.goBack();
    }
    private void pauseMedia(){if(web!=null)web.evaluateJavascript("(function(){var a=document.querySelectorAll('video,audio');for(var i=0;i<a.length;i++)a[i].pause();})()",null);}
    private void checkYoutube(WebView v,String url){if(v!=web||atHome||!url.equals(v.getUrl()))return;v.evaluateJavascript("(function(){var e=document.querySelector('.ytp-error-content-wrap,yt-playability-error-supported-renderers,ytm-playability-error-supported-renderers,#error-screen');var t=(e&&e.textContent||'').slice(0,1500).toLowerCase();return /confirm you.re not a bot|confirme que voc[eê] n[aã]o [eé] um rob[oô]|sign in to confirm/.test(t);})()",value->{if(v==web&&url.equals(v.getUrl())&&"true".equals(value)){lastIssue="YouTube solicitou verificação de conta. O servidor não autorizou a reprodução; use o acesso oficial se necessário.";}});}
    private void hibernate(boolean snapshot){
        exitFullscreen();pageSerial++;checkingBack=false;lastTap=-1;adsHost="";if(web==null)return;pauseMedia();Tab t=tabs.get(active);
        if(Urls.web(web.getUrl()==null?"":web.getUrl()))t.url=web.getUrl();
        if(snapshot){Bundle b=new Bundle();web.saveState(b);t.snapshot=b;}
        web.stopLoading();web.onPause();web.pauseTimers();if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);
        if(shieldScript!=null){try{shieldScript.remove();}catch(RuntimeException|LinkageError ignored){}shieldScript=null;}web.destroy();web=null;currentPage="";pageLoading=false;blocked.set(0);popupCount=0;
    }
    private void selectTab(int i){if(i<0||i>=tabs.size())return;if(i!=active){hibernate(true);active=i;}if(tabs.get(active).url.isEmpty())showHome();else showBrowser();}
    private void newTab(){if(tabs.size()>=MAX_TABS){toast("Limite de seis abas. Feche uma primeiro.");return;}hibernate(true);tabs.add(new Tab());active=tabs.size()-1;showHome();}
    private void closeTab(){hibernate(false);tabs.remove(active);if(tabs.isEmpty())tabs.add(new Tab());active=Math.max(0,Math.min(active,tabs.size()-1));if(tabs.get(active).url.isEmpty())showHome();else showBrowser();}
    private void renderShield(){
        if(shieldButton==null)return;
        String label=!shield?"Escudo desligado":!adsHost.isEmpty()?"Exceção ativa":"Escudo • "+(blocked.get()+popupCount);
        if(!label.contentEquals(shieldButton.getText()))shieldButton.setText(label);
    }
    private void siteAds(){
        final String host=Urls.host(currentPage);
        if(web==null||host.isEmpty()||atHome)return;
        if(!shield){toast("O escudo já está desligado");return;}
        final boolean allow=!host.equals(adsHost);
        String note=allow?"Libera anúncios e rastreadores nesta página até mudar de domínio, trocar de aba ou voltar ao início. Pop-ups e redirecionamentos continuam protegidos.":"Restaura o filtro de anúncios neste site.";
        if(allow&&DnsVpnService.active)note+=" A VPN DNS continua filtrando domínios.";
        new AlertDialog.Builder(this).setTitle(host).setMessage(note+" A página será recarregada.")
            .setNegativeButton("Cancelar",null).setPositiveButton(allow?"Permitir neste site":"Voltar a bloquear",(d,w)->{
                if(web==null||!host.equals(Urls.host(currentPage))||!shield)return;
                adsHost=allow?host:"";configureShield();renderShield();web.reload();
            }).show();
    }
    private void shieldDialog(){
        new AlertDialog.Builder(this).setTitle("Escudo "+(shield?"ativo":"desligado")).setMessage("Bloqueios nesta página: "+(blocked.get()+popupCount)+"\nRegras carregadas: "+filters.count()+"\nDesative temporariamente se um site legítimo não funcionar.").setPositiveButton(shield?"Desativar":"Ativar",(d,w)->{
            adsHost="";shield=!shield;store.prefs.edit().putBoolean("shield",shield).apply();if(!atHome){hibernate(false);showBrowser();}renderShield();
        }).setNegativeButton("Fechar",null).show();
    }
    @Override public void search(String query){if(!query.trim().isEmpty())navigate(Urls.address(query));}
    @Override public void google(){navigate("https://www.google.com/");}
    @Override public void vpn(){
        boolean running=DnsVpnService.active||DnsVpnService.starting;
        String message=running?"A camada VPN DNS do navegador está ativa. Domínios bloqueados: "+DnsVpnService.blocked.get()+". Desativar agora?":"A VPN local filtra somente DNS do Internet. As consultas permitidas são enviadas por HTTPS à Cloudflare (1.1.1.1). Não altera seu IP público, não intercepta HTTPS e pode substituir outra VPN ativa. Alguns anúncios na mesma origem, inclusive em vídeo, ainda podem aparecer.\n\nÚltimo estado: "+DnsVpnService.lastStatus;
        new AlertDialog.Builder(this).setTitle("Proteção VPN DNS").setMessage(message).setPositiveButton(running?"Desativar":"Ativar",(d,w)->{
            if(running){stopService(new Intent(this,DnsVpnService.class));return;}
            try{Intent consent=android.net.VpnService.prepare(this);if(consent!=null)startActivityForResult(consent,702);else startVpn();}catch(Exception e){toast("VPN não disponível neste Fire OS");}
        }).setNegativeButton("Cancelar",null).show();
    }
    private void startVpn(){try{if(Build.VERSION.SDK_INT>=26)startForegroundService(new Intent(this,DnsVpnService.class));else startService(new Intent(this,DnsVpnService.class));toast("Iniciando proteção DNS…");}catch(Exception e){toast("Não foi possível iniciar a VPN");}}
    @Override public void address(){editText("Endereço ou pesquisa",atHome?"":tabs.get(active).url,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI,s->{if(!s.trim().isEmpty())navigate(Urls.address(s));});}
    private interface Value{void set(String s);}
    private void editText(String title,String initial,int type,Value callback){
        EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(type);input.setText(initial);input.selectAll();
        AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(input).setPositiveButton("OK",(dialog,w)->callback.set(input.getText().toString())).setNegativeButton("Cancelar",null).create();
        d.setOnShowListener(v->{input.requestFocus();d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);});
        d.show();input.setImeOptions(EditorInfo.IME_ACTION_GO);input.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_GO||id==EditorInfo.IME_ACTION_DONE){callback.set(input.getText().toString());d.dismiss();return true;}return false;});
    }
    @Override public void open(int i){if(i>=0&&i<store.favorites.size())navigate(store.favorites.get(i).url);}
    @Override public void add(){editBookmark(-1,atHome?"":tabs.get(active).url,atHome?"":tabs.get(active).title);}
    private void editBookmark(int i,String url,String title){
        LinearLayout layout=TvUi.column(this);layout.setPadding(TvUi.dp(this,20),0,TvUi.dp(this,20),0);
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Nome do favorito");name.setText(title);
        EditText address=new EditText(this);address.setSingleLine(true);address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);address.setHint("https://");address.setText(url);
        layout.addView(name);layout.addView(address);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(i<0?"Adicionar favorito":"Editar favorito").setView(layout).setPositiveButton("Salvar",null).setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String u=address.getText().toString().trim();String n=name.getText().toString().trim();
            if(!Urls.web(u)){if(Urls.web("https://"+u))u="https://"+u;else{address.setError("Digite uma URL válida");return;}}
            store.put(i,new BookmarkStore.Item(n.isEmpty()?Urls.host(u):n,u));dialog.dismiss();if(atHome)showHome();toast("Favorito salvo");
        }));dialog.show();
    }
    @Override public void options(int i){
        if(i<0||i>=store.favorites.size())return;BookmarkStore.Item item=store.favorites.get(i);
        new AlertDialog.Builder(this).setTitle(item.name).setItems(new String[]{"Abrir","Editar","Mover para antes","Mover para depois","Abrir outros espelhos","Excluir"},(d,w)->{
            if(w==0)open(i);else if(w==1)editBookmark(i,item.url,item.name);else if(w==2||w==3){store.move(i,w==2?-1:1);showHome();}else if(w==4){
                ArrayList<BookmarkStore.Item> mirrors=new ArrayList<>();String group=item.name.split(" •")[0];
                for(BookmarkStore.Item f:store.favorites)if(f.name.startsWith(group))mirrors.add(f);
                String[] labels=new String[mirrors.size()];for(int j=0;j<labels.length;j++)labels[j]=Urls.host(mirrors.get(j).url);
                new AlertDialog.Builder(this).setTitle("Espelhos disponíveis nos favoritos").setItems(labels,(md,m)->navigate(mirrors.get(m).url)).setNegativeButton("Voltar",null).show();
            }else new AlertDialog.Builder(this).setTitle("Excluir "+item.name+"?").setPositiveButton("Excluir",(x,y)->{store.delete(i);showHome();}).setNegativeButton("Cancelar",null).show();
        }).setNegativeButton("Voltar",null).show();
    }
    @Override public void history(){
        if(store.history.isEmpty()){toast("Histórico vazio");return;}
        String[] labels=new String[store.history.size()];for(int i=0;i<labels.length;i++)labels[i]=store.history.get(i).name+" • "+Urls.host(store.history.get(i).url);
        new AlertDialog.Builder(this).setTitle("Histórico").setItems(labels,(d,w)->navigate(store.history.get(w).url)).setNegativeButton("Fechar",null).setNeutralButton("Limpar",(d,w)->{store.clearHistory();toast("Histórico limpo");}).show();
    }
    @Override public void tabs(){
        String[] list=new String[tabs.size()+2];for(int i=0;i<tabs.size();i++)list[i]=(i==active?"● ":"○ ")+tabs.get(i).title;list[tabs.size()]="+ Nova aba";list[tabs.size()+1]="Fechar aba atual";
        new AlertDialog.Builder(this).setTitle("Abas • "+tabs.size()+"/"+MAX_TABS).setItems(list,(d,w)->{if(w<tabs.size())selectTab(w);else if(w==tabs.size())newTab();else closeTab();}).setNegativeButton("Voltar",null).show();
    }
    private void diagnostic(){
        if(web==null)return;
        WebView target=web;target.evaluateJavascript("(function(){var v=document.querySelector('video');return JSON.stringify({videos:document.querySelectorAll('video').length,frames:document.querySelectorAll('iframe').length,paused:v?v.paused:null,ready:v?v.readyState:null,error:v&&v.error?v.error.code:null});})()",value->{if(target==web&&!isFinishing()&&!isDestroyed())showDiagnostic(value);});
    }
    private void showDiagnostic(String media){
        String host=Urls.host(currentPage);if(host.isEmpty()){toast("Abra uma página primeiro");return;}
        String status=lastIssue+"\n\nAndroid API: "+Build.VERSION.SDK_INT+"\nSite: "+host+"\nPlayer HTML5: "+media+"\nBloqueios: "+(blocked.get()+popupCount)+"\nVPN DNS: "+(DnsVpnService.active?"Ativa":"Inativa")+" ("+DnsVpnService.lastStatus+")"+"\nCompatibilidade do player: "+(host.equals(compatHost)?"Ativa":"Inativa");
        AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("Diagnóstico da página").setMessage(status).setNegativeButton("Fechar",null).setPositiveButton("Recarregar",(a,b)->{lastIssue="Carregando…";web.reload();});
        d.setNeutralButton("Compatibilidade do player",(a,b)->new AlertDialog.Builder(this).setTitle("Compatibilidade só neste site").setMessage("Permite cookies de terceiros e reduz a filtragem visual neste domínio. O bloqueio de rede e de janelas novas permanece ativo. Desative se não for necessário.").setNegativeButton("Cancelar",null).setPositiveButton(host.equals(compatHost)?"Desativar":"Ativar",(x,y)->{compatHost=host.equals(compatHost)?"":host;configureShield();applySiteSettings(currentPage);web.reload();}).show());d.show();
    }
    private void browserMenu(){
        String[] entries={"Endereço ou pesquisa","Tela cheia do vídeo","Ajustar imagem",adsHost.isEmpty()?"Permitir anúncios neste site":"Voltar a bloquear anúncios","Início","Abas","Favoritar página","Histórico","Recarregar","Voltar página","Mostrar / ocultar barra","Modo foco / cursor","Escudo e bloqueios","Configurações","Central • Atualizar","Diagnóstico da página","VPN DNS","Recarregar sem VPN"};
        new AlertDialog.Builder(this).setTitle("Internet").setItems(entries,(d,w)->{
            switch(w){case 0:address();break;case 4:showHome();break;case 5:tabs();break;case 6:add();break;case 7:history();break;case 8:web.reload();break;case 9:goBackPage();break;
                case 10:boolean visible=toolbar.getVisibility()!=View.VISIBLE;toolbar.setVisibility(visible?View.VISIBLE:View.GONE);pointerMode=!visible;pointer.setVisibility(visible?View.GONE:View.VISIBLE);if(visible)menuButton.requestFocus();else web.requestFocus();break;
                case 11:pointerMode=!pointerMode;pointer.setVisibility(pointerMode?View.VISIBLE:View.GONE);web.requestFocus();toast(pointerMode?"Cursor ativo":"Foco nativo ativo");break;
                case 12:shieldDialog();break;case 13:settings();break;case 14:update();break;case 15:diagnostic();break;case 16:vpn();break;case 17:if(!DnsVpnService.active){web.reload();break;}new AlertDialog.Builder(this).setTitle("Testar sem VPN").setMessage("Desativa apenas a VPN DNS. O escudo de anúncios continua ligado.").setNegativeButton("Cancelar",null).setPositiveButton("Testar",(x,y)->{stopService(new Intent(this,DnsVpnService.class));ui.postDelayed(()->{if(web!=null&&!atHome)web.reload();},800);}).show();break;
                case 1:videoMenu("menu");break;case 2:pictureMenu();break;case 3:siteAds();break;}
        }).setNegativeButton("Voltar",null).show();
    }
    @Override public void settings(){
        String[] items={"User-Agent: "+agent,"Escudo: "+(shield?"Ativo":"Desligado"),"Atualizar filtros • "+filters.count()+" regras","Cache: "+mb(cache.cacheBytes)+" / 70 MB","Limpar cache agora","Apagar dados de sites (pode desconectar)","Central • Verificar atualização","Proteção VPN DNS: "+(DnsVpnService.active?"Ativa":"Desativada")};
        new AlertDialog.Builder(this).setTitle("Configurações").setItems(items,(d,w)->{
            switch(w){case 0:String[] agents={"Mobile","Desktop","TV"};new AlertDialog.Builder(this).setTitle("User-Agent").setSingleChoiceItems(agents,Arrays.asList(agents).indexOf(agent),(ad,i)->{agent=agents[i];store.prefs.edit().putString("agent",agent).apply();if(web!=null){applyAgent();web.reload();}ad.dismiss();}).setNegativeButton("Voltar",null).show();break;
                case 1:shieldDialog();break;case 2:filters.refresh(true,()->ui.post(()->toast("Filtros ativos: "+filters.count())));toast("Verificando listas…");break;
                case 3:measure(false);new AlertDialog.Builder(this).setTitle("Armazenamento").setMessage("Cache: "+mb(cache.cacheBytes)+" MB\nPerfil WebView: "+mb(cache.profileBytes)+" MB\nDados de origem: "+mb(cache.quotaUsage)+" MB\nLogin e preferências persistentes ficam preservados.").setPositiveButton("OK",null).show();break;
                case 4:measure(true);break;
                case 5:new AlertDialog.Builder(this).setTitle("Apagar dados de sites?").setMessage("Isso pode desconectar contas. Favoritos serão mantidos.").setPositiveButton("Apagar",(a,b)->{WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(value->CookieManager.getInstance().flush());measure(true);toast("Dados de sites removidos");}).setNegativeButton("Cancelar",null).show();break;
                case 6:update();break;case 7:vpn();break;}
        }).setNegativeButton("Voltar",null).show();
    }
    private static String mb(long n){return String.format(Locale.US,"%.1f",n/(1024d*1024));}
    private void measure(boolean force){if(cache==null||isDestroyed()||(!force&&!atHome))return;cache.check(web,force,()->atHome&&!isDestroyed(),cleared->{if(cleared&&foreground)toast("Cache limpo • "+mb(cache.cacheBytes)+" MB restantes");});}
    @Override public void update(){updater.check();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==701)updater.permissionResult();if(request==702&&result==RESULT_OK)startVpn();}
    private void toast(String s){if(!isFinishing())Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void videoCommand(String action,ValueCallback<Boolean> callback){
        final WebView target=web;final int serial=pageSerial;
        if(target==null||atHome)return;
        float x=pointer==null?.5f:pointer.fractionX(),y=pointer==null?.5f:pointer.fractionY();
        String arg=action.length()==1?action:org.json.JSONObject.quote(action);
        target.evaluateJavascript("(function(){try{return typeof window.__internetVideo==='function'&&window.__internetVideo("+arg+","+x+","+y+")===true;}catch(e){return false;}})()",v->{
            if(target!=web||serial!=pageSerial||atHome)return;
            callback.onReceiveValue("true".equals(v));
        });
    }
    private void videoMenu(String action){
        if(web==null||atHome)return;
        toolbar.setVisibility(View.GONE);pointerMode=true;pointer.setVisibility(View.VISIBLE);web.requestFocus();
        videoCommand(action,ok->{if(!ok)toast("Inicie o vídeo e posicione o cursor sobre ele");});
    }
    private void pictureMenu(){
        String[] modes={"Imagem inteira • sem cortes","Preencher • corta as bordas","Esticar • pode deformar"};
        new AlertDialog.Builder(this).setTitle("Imagem em tela cheia").setItems(modes,(d,i)->videoMenu(String.valueOf(i))).show();
    }
    private void nativeVideoMenu(){
        final View current=fullView;final int serial=pageSerial;
        new AlertDialog.Builder(this).setTitle("Vídeo")
            .setItems(new String[]{"Tela cheia alternativa","Sair da tela cheia"},(d,i)->{
                if(current!=fullView)return;
                exitFullscreen();
                if(i==0)ui.postDelayed(()->{if(serial==pageSerial&&fullView==null)videoMenu("menu");},350);
            }).setNegativeButton("Cancelar",null).show();
    }
    private void clickPointer(){
        legacyGestureUntil=SystemClock.elapsedRealtime()+650;
        pointer.click(fullView!=null?fullView:web);
    }
    private void remoteTap(long now){
        if(lastTap<0||now-lastTap>450||now<lastTap){
            lastTap=now;clickPointer();return;
        }
        lastTap=-1;
        if(fullView!=null){
            // The first tap may have already opened the native player.
            if(now-nativeStart>500)exitFullscreen();
            return;
        }
        final PointerLayer cursor=pointer;
        final float x=cursor.fractionX(),y=cursor.fractionY();
        videoCommand("toggle",handled->{
            if(!handled&&foreground&&fullView==null&&pointerMode&&cursor==pointer&&cursor.fractionX()==x&&cursor.fractionY()==y)clickPointer();
        });
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        boolean ok=k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER;
        if(!ok)lastTap=-1;
        if(!atHome&&(k==KeyEvent.KEYCODE_MENU)){
            if(e.getAction()==KeyEvent.ACTION_UP){if(fullView!=null)nativeVideoMenu();else browserMenu();}
            return true;
        }
        if(!atHome&&web!=null){
            if(!pointerMode&&(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER)&&e.getAction()==KeyEvent.ACTION_UP)legacyGestureUntil=SystemClock.elapsedRealtime()+650;
            if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||k==KeyEvent.KEYCODE_MEDIA_PAUSE||k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||k==KeyEvent.KEYCODE_MEDIA_REWIND){
                if(e.getAction()==KeyEvent.ACTION_DOWN){
                    String action=k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD?"v.currentTime+=10":k==KeyEvent.KEYCODE_MEDIA_REWIND?"v.currentTime=Math.max(0,v.currentTime-10)":k==KeyEvent.KEYCODE_MEDIA_PLAY?"v.play()":k==KeyEvent.KEYCODE_MEDIA_PAUSE?"v.pause()":"v.paused?v.play():v.pause()";
                    web.evaluateJavascript("(function(){var a=document.querySelectorAll('video,audio'),v=a[0];for(var i=0;i<a.length;i++)if(!a[i].paused){v=a[i];break;}if(v){"+action+"}})()",null);
                }return true;
            }
            if(pointerMode&&pointer!=null){
                boolean dir=k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT;
                if(dir){if(e.getAction()==KeyEvent.ACTION_DOWN)pointer.move(k,e.getRepeatCount(),fullView!=null?fullView:web);return true;}
                if(ok){if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled())remoteTap(e.getEventTime());return true;}
            }else if(k==KeyEvent.KEYCODE_DPAD_DOWN&&e.getAction()==KeyEvent.ACTION_DOWN&&toolbar!=null&&toolbar.hasFocus()){
                pointerMode=true;pointer.setVisibility(View.VISIBLE);web.requestFocus();return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        if(fullView!=null){exitFullscreen();return;}
        if(atHome){finish();return;}
        if(web==null){showHome();return;}
        if(checkingBack){checkingBack=false;normalBack();return;}
        checkingBack=true;
        videoCommand("exit",closed->{
            if(!checkingBack)return;
            checkingBack=false;
            if(!closed&&fullView==null)normalBack();
        });
    }
    private void normalBack(){
        if(web!=null&&web.canGoBack()){goBackPage();return;}
        if(tabs.size()>1){closeTab();return;}showHome();
    }
    @Override protected void onStart(){super.onStart();foreground=true;lastTap=-1;if(web!=null&&!atHome){web.onResume();web.resumeTimers();}}
    @Override protected void onStop(){foreground=false;pauseMedia();if(web!=null){web.onPause();web.pauseTimers();}CookieManager.getInstance().flush();super.onStop();}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_RUNNING_LOW){for(int i=0;i<tabs.size();i++)if(i!=active)tabs.get(i).snapshot=null;measure(false);if(atHome)hibernate(false);}}
    @Override protected void onSaveInstanceState(Bundle b){ArrayList<String> urls=new ArrayList<>();for(Tab t:tabs)urls.add(t.url);b.putStringArrayList("urls",urls);b.putInt("active",active);b.putBoolean("home",atHome);super.onSaveInstanceState(b);}
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);if(externalDialog!=null)externalDialog.dismiss();hibernate(false);filters.close();cache.close();updater.close();icons.close();super.onDestroy();}
}
