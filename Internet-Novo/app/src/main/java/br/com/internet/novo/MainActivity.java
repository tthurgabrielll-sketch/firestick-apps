package br.com.internet.novo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.*;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG=0xff0a101c, PANEL=0xff192637, TEXT=0xfff6f8fc, MUTED=0xffb9c8d8, ACCENT=0xff83deef;
    private static final String GOOGLE_HOME="https://www.google.com/";
    private static final String[][] SHORTCUTS={
        {"YouTube","youtube.com","▶","#CF3141","https://www.youtube.com/"},
        {"FuteMAX","futemax.healthcare","F","#25985D","https://futemax.healthcare/"},
        {"Multicanais","multicanais.im","M","#8B61CE","https://multicanais.im/"},
        {"Multicanais HD","multicanaishd.download","HD","#307FBD","https://multicanaishd.download/"},
        {"Pobreflix","pobreflixtv.services","P","#A064CF","https://www.pobreflixtv.services/"},
        {"Filme Favoritos","filmefavoritos.com","F","#C94A7A","https://filmefavoritos.com/"},
        {"Pobreflix MBA","pobreflix.mba","P+","#CB5D50","https://www.pobreflix.mba/"}
    };
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AtomicInteger blockedRequests=new AtomicInteger(), blockedNav=new AtomicInteger(), blockedPopups=new AtomicInteger();
    private FrameLayout root, webFrame, videoFrame;
    private LinearLayout home, browser, toolbar;
    private TextView status, currentHost;
    private ProgressBar loading;
    private WebView web;
    private CursorLayer cursor,fullscreenCursor;
    private View fullscreenContent;
    private float fullscreenX=-1,fullscreenY=-1;
    private boolean playerDocumentStart;
    private View firstCard, homeButton, webProtection, browserSearch, browserRefresh, browserFullscreen;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private volatile String lastAllowed="",lastAllowedHost="",compatHost="";
    private String expected="", guardJs="", cosmeticJs="", fullscreenJs="";
    private RemoteFilterStore remoteFilters;
    private PlaybackTestAssets testAssets;
    private final PlaybackDiagnostics playbackDiagnostics=new PlaybackDiagnostics();
    private long lastOkAt=-1L;
    private float lastOkX,lastOkY;
    private String lastOkPage="";
    private boolean cosmeticDocumentStart;
    private boolean browsing, firstLoad, documentStart, confirmPending;
    private float pointerX=-1,pointerY=-1;
    private int scrollX,scrollY;
    private boolean scrollPosted;
    private String lastNotice="";
    private long lastNoticeAt;
    private void smoothRemoteScroll(int x,int y){
        if(web==null)return;
        scrollX=Math.max(-web.getWidth(),Math.min(web.getWidth(),scrollX+x));
        scrollY=Math.max(-web.getHeight(),Math.min(web.getHeight(),scrollY+y));
        if(scrollPosted)return;
        scrollPosted=true;
        final WebView active=web;
        active.postOnAnimation(()->{int dx=scrollX,dy=scrollY;scrollX=scrollY=0;scrollPosted=false;
            if(browsing&&web==active&&videoFrame==null)active.scrollBy(dx,dy);
        });
    }
    private final ExecutorService storageWorker=Executors.newSingleThreadExecutor();
    private boolean destroyed, storageScanning, storagePressure, mediaCheckPending, cleanupPending;
    private long storageTotal=-1L, storageCache=-1L, lastCleanup=-1L;
    private boolean storageEstimated=true;
    private final Runnable cacheTask=new Runnable(){public void run(){
        if(destroyed)return;
        requestStorageScan();
        if(remoteFilters!=null&&!browsing)remoteFilters.refresh(false);
        handler.postDelayed(this,browsing?90000L:30000L);
    }};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();
        root=new FrameLayout(this); root.setBackgroundColor(BG); setContentView(root);
        remoteFilters=new RemoteFilterStore(getApplicationContext());
        testAssets=new PlaybackTestAssets(getApplicationContext());
        guardJs=readAsset("protection.js");cosmeticJs=readAsset("cosmetic.js");fullscreenJs=readAsset("player-fullscreen.js");
        buildHome(); buildBrowser(); showHome(false);
    }
    private String readAsset(String name){
        try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");
        }catch(IOException ignored){return "";}
    }
    private void injectProtectionFallback(WebView target,boolean finished){
        if(target!=web||!browsing)return;
        // Separate scripts so a syntax or feature failure in one cannot disable the other.
        if(!cosmeticJs.isEmpty()&&(!cosmeticDocumentStart||finished))target.evaluateJavascript(cosmeticJs,null);
        if(!documentStart&&!guardJs.isEmpty())target.evaluateJavascript(guardJs,null);
        if(!playerDocumentStart&&!fullscreenJs.isEmpty())target.evaluateJavascript(fullscreenJs+"();",null);
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
        View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus) immersive();}
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL)); t.setIncludeFontPadding(false);return t;
    }
    private GradientDrawable shape(int bg,float radius,int stroke,int strokeColor) {
        GradientDrawable d=new GradientDrawable();d.setColor(bg);d.setCornerRadius(dp(radius));if(stroke>0)d.setStroke(dp(stroke),strokeColor);return d;
    }
    private int blend(int a,int b,float fraction){
        return Color.rgb(Math.round(Color.red(a)*(1-fraction)+Color.red(b)*fraction),
            Math.round(Color.green(a)*(1-fraction)+Color.green(b)*fraction),
            Math.round(Color.blue(a)*(1-fraction)+Color.blue(b)*fraction));
    }
    private GradientDrawable panelGradient(int brand,boolean focused){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{
            blend(PANEL,brand,focused?.55f:.33f),blend(BG,brand,focused?.28f:.13f)});
        d.setCornerRadius(dp(18));d.setStroke(dp(focused?3:1),focused?ACCENT:blend(PANEL,brand,.38f));return d;
    }
    private StateListDrawable focusBackground(int color,float radius) {
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},shape(0xff2c5265,radius,3,ACCENT));
        d.addState(new int[]{android.R.attr.state_pressed},shape(0xff355a6c,radius,3,ACCENT));
        d.addState(new int[]{},shape(color,radius,1,0xff34465d));return d;
    }
    private TextClock clock(int size){
        TextClock c=new TextClock(this);c.setFormat12Hour("HH:mm");c.setFormat24Hour("HH:mm");
        c.setTextSize(size);c.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));c.setTextColor(TEXT);
        c.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);c.setIncludeFontPadding(false);return c;
    }
    private final class ToolIcon extends View {
        final String kind; final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        ToolIcon(String kind,String label,View.OnClickListener action){
            super(MainActivity.this);this.kind=kind;setId(View.generateViewId());setContentDescription(label);
            setClickable(true);setFocusable(true);setBackground(focusBackground(PANEL,13));setOnClickListener(action);
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);canvas.save();float size=Math.min(getWidth(),getHeight())*.51f;
            canvas.translate((getWidth()-size)/2f,(getHeight()-size)/2f);canvas.scale(size/24f,size/24f);
            ink.setColor(TEXT);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(2.1f);
            ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
            Path path=new Path();
            switch(kind){
                case "search":canvas.drawCircle(10,10,6.7f,ink);canvas.drawLine(15,15,21,21,ink);break;
                case "home":
                    path.moveTo(2.5f,11);path.lineTo(12,3);path.lineTo(21.5f,11);
                    path.moveTo(5,10);path.lineTo(5,21);path.lineTo(10,21);path.lineTo(10,15);path.lineTo(14,15);
                    path.lineTo(14,21);path.lineTo(19,21);path.lineTo(19,10);canvas.drawPath(path,ink);break;
                case "refresh":
                    canvas.drawArc(new RectF(3,3,21,21),-35,295,false,ink);
                    path.moveTo(21,3);path.lineTo(21,9);path.lineTo(15,9);canvas.drawPath(path,ink);break;
                case "shield":
                    path.moveTo(12,2);path.lineTo(21,6);path.lineTo(20,14);path.quadTo(18,20,12,22);
                    path.quadTo(6,20,4,14);path.lineTo(3,6);path.close();canvas.drawPath(path,ink);
                    ink.setColor(ACCENT);path.reset();path.moveTo(8,12);path.lineTo(11,15);path.lineTo(16,9);canvas.drawPath(path,ink);break;
                case "fullscreen":
                    path.moveTo(3,9);path.lineTo(3,3);path.lineTo(9,3);path.moveTo(15,3);path.lineTo(21,3);path.lineTo(21,9);
                    path.moveTo(21,15);path.lineTo(21,21);path.lineTo(15,21);path.moveTo(9,21);path.lineTo(3,21);path.lineTo(3,15);
                    canvas.drawPath(path,ink);break;
            }
            canvas.restore();
        }
    }
    private View makeTile(String[] item){
        int brand=Color.parseColor(item[3]);LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(10),dp(7),dp(10),dp(7));StateListDrawable state=new StateListDrawable();
        state.addState(new int[]{android.R.attr.state_focused},panelGradient(brand,true));
        state.addState(new int[]{android.R.attr.state_pressed},panelGradient(brand,true));
        state.addState(new int[]{},panelGradient(brand,false));tile.setBackground(state);
        tile.setId(View.generateViewId());tile.setFocusable(true);tile.setClickable(true);
        tile.setContentDescription(item[0]+", "+item[1]);tile.setElevation(dp(2));
        tile.setOnFocusChangeListener((view,focused)->view.setElevation(dp(focused?7:2)));
        TextView glyph=text(item[2],item[2].length()>1?22:29,Color.WHITE,true);glyph.setGravity(Gravity.CENTER);
        glyph.setBackground(shape(brand,14,0,0));
        LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(dp(49),dp(49));badge.bottomMargin=dp(7);tile.addView(glyph,badge);
        TextView title=text(item[0],17,TEXT,true);title.setGravity(Gravity.CENTER);title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView domain=text(item[1],11,MUTED,false);domain.setGravity(Gravity.CENTER);domain.setMaxLines(1);
        domain.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams d=new LinearLayout.LayoutParams(-1,-2);d.topMargin=dp(4);tile.addView(domain,d);
        tile.setOnClickListener(v->openDirect(item[4]));return tile;
    }
    private void buildHome(){
        home=vertical();home.setPadding(dp(30),dp(18),dp(30),dp(23));
        home.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff192b43,BG,0xff09111e}));
        root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=horizontal();home.addView(header,new LinearLayout.LayoutParams(-1,dp(67)));
        TextView name=text("Internet",34,TEXT,true);name.setGravity(Gravity.CENTER_VERTICAL);header.addView(name,new LinearLayout.LayoutParams(0,-1,1));
        ToolIcon google=new ToolIcon("search","Pesquisar no Google",v->openDirect(GOOGLE_HOME));
        header.addView(google,new LinearLayout.LayoutParams(dp(59),dp(54)));
        ToolIcon shield=new ToolIcon("shield","Proteção e armazenamento",v->showProtection());
        LinearLayout.LayoutParams sh=new LinearLayout.LayoutParams(dp(54),dp(54));sh.leftMargin=dp(10);header.addView(shield,sh);
        TextClock time=clock(47);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(158),-1);cp.leftMargin=dp(17);header.addView(time,cp);
        View[][] cards={new View[4],new View[3]};int index=0;
        for(int r=0;r<cards.length;r++){
            LinearLayout row=horizontal();LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,0,1);
            rp.topMargin=dp(r==0?19:13);home.addView(row,rp);
            for(int c=0;c<cards[r].length;c++){
                View tile=makeTile(SHORTCUTS[index++]);cards[r][c]=tile;
                LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-1,1);if(c>0)tp.leftMargin=dp(12);row.addView(tile,tp);
            }
        }
        firstCard=cards[0][0];
        for(int r=0;r<cards.length;r++)for(int c=0;c<cards[r].length;c++){
            View v=cards[r][c];v.setNextFocusLeftId(cards[r][Math.max(0,c-1)].getId());
            v.setNextFocusRightId(cards[r][Math.min(cards[r].length-1,c+1)].getId());
            if(r==0){v.setNextFocusUpId(c==3?shield.getId():google.getId());
                v.setNextFocusDownId(cards[1][Math.round(c*2f/3f)].getId());}
            else {v.setNextFocusUpId(cards[0][Math.round(c*3f/2f)].getId());v.setNextFocusDownId(v.getId());}
        }
        google.setNextFocusRightId(shield.getId());google.setNextFocusLeftId(google.getId());
        google.setNextFocusDownId(cards[0][2].getId());shield.setNextFocusLeftId(google.getId());
        shield.setNextFocusRightId(shield.getId());shield.setNextFocusDownId(cards[0][3].getId());
    }
    private void buildBrowser(){
        browser=vertical();browser.setBackgroundColor(BG);root.addView(browser,new FrameLayout.LayoutParams(-1,-1));
        toolbar=horizontal();toolbar.setPadding(dp(14),dp(5),dp(14),dp(5));toolbar.setBackgroundColor(0xff101b2a);
        browser.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(53)));
        homeButton=new ToolIcon("home","Início",v->showHome(true));addTool(homeButton,0);
        browserSearch=new ToolIcon("search","Pesquisar no Google",v->openDirect(GOOGLE_HOME));addTool(browserSearch,8);
        browserRefresh=new ToolIcon("refresh","Recarregar",v->{if(web!=null){web.reload();focusPage();}});addTool(browserRefresh,8);
        currentHost=text("",15,MUTED,false);currentHost.setSingleLine(true);currentHost.setGravity(Gravity.CENTER_VERTICAL);
        currentHost.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hostP=new LinearLayout.LayoutParams(0,-1,1);hostP.leftMargin=dp(14);toolbar.addView(currentHost,hostP);
        webProtection=new ToolIcon("shield","Proteção e armazenamento",v->showProtection());addTool(webProtection,8);
        browserFullscreen=new ToolIcon("fullscreen","Tela cheia",v->{toolbar.setVisibility(View.GONE);focusPage();});addTool(browserFullscreen,8);
        TextClock time=clock(27);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(91),-1);cp.leftMargin=dp(13);toolbar.addView(time,cp);
        View[] controls={homeButton,browserSearch,browserRefresh,webProtection,browserFullscreen};
        for(int i=0;i<controls.length;i++){
            controls[i].setNextFocusLeftId(controls[Math.max(0,i-1)].getId());
            controls[i].setNextFocusRightId(controls[Math.min(controls.length-1,i+1)].getId());
        }
        loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loading.setMax(100);loading.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        browser.addView(loading,new LinearLayout.LayoutParams(-1,dp(2)));loading.setVisibility(View.INVISIBLE);
        webFrame=new FrameLayout(this);browser.addView(webFrame,new LinearLayout.LayoutParams(-1,0,1));createWeb();
        status=text("",13,TEXT,false);status.setGravity(Gravity.CENTER);status.setPadding(dp(12),dp(8),dp(12),dp(8));
        status.setBackground(shape(0xe6213942,10,0,0));
        FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        sp.bottomMargin=dp(16);webFrame.addView(status,sp);status.setVisibility(View.GONE);browser.setVisibility(View.GONE);
    }
    private void addTool(View view,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(46),-1);p.leftMargin=dp(margin);toolbar.addView(view,p);}
    private void updateHost(String url){if(currentHost!=null)currentHost.setText(Protection.host(url));}
    private void createWeb(){
        web=new WebView(this);web.setId(View.generateViewId());web.setBackgroundColor(BG);
        web.setFocusable(true);web.setFocusableInTouchMode(true);webFrame.addView(web,new FrameLayout.LayoutParams(-1,-1));
        cursor=new CursorLayer(this,false);cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        webFrame.addView(cursor,new FrameLayout.LayoutParams(-1,-1));cursor.setVisibility(View.GONE);
        web.setOnFocusChangeListener((v,hasFocus)->{if(cursor!=null){cursor.setVisibility(hasFocus&&browsing?View.VISIBLE:View.GONE);cursor.invalidate();}});
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);s.setBuiltInZoomControls(false);s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setTextZoom(100);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        documentStart=false;cosmeticDocumentStart=false;playerDocumentStart=false;
        try{
            if(!fullscreenJs.isEmpty()&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,fullscreenJs+"();",Collections.singleton("*"));playerDocumentStart=true;
            }
        }catch(RuntimeException ignored){}
        try{
            if(!cosmeticJs.isEmpty()&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,cosmeticJs,Collections.singleton("*"));cosmeticDocumentStart=true;
            }
        }catch(RuntimeException ignored){}
        try {
            if(!guardJs.isEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,guardJs,Collections.singleton("*"));documentStart=true;
            }
        }catch(RuntimeException ignored){}
        if(Build.VERSION.SDK_INT>=24) installServiceWorkerGuard();
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest r){
                return intercept(r.getUrl().toString(),!r.isForMainFrame(),r.getMethod(),r.getRequestHeaders());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,String url){return intercept(url,true,"",Collections.emptyMap());}
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(!req.isForMainFrame()) {
                    if(MediaRequestPolicy.safeEmbeddedInternal(url))return false;
                    if(!Protection.isHttps(url) || Protection.blockResource(url) || communitySubresourceMatch(Protection.host(url))!=CommunityIndex.Match.NONE){blockedNav.incrementAndGet();return true;}return false;
                }
                return decideNavigation(url,req.hasGesture());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return decideNavigation(url,false);}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap favicon){
                if(!browsing || "about:blank".equals(url))return;
                if(!Protection.isHttps(url)||Protection.blockResource(url)||
                   (!expected.equals(url)&&communityBlocked(url))||
                   (!expected.equals(url)&&!Protection.sameSite(lastAllowed,url)&&!Protection.sameSite(expected,url))){
                    v.stopLoading();blockedNav.incrementAndGet();notice("Redirecionamento bloqueado");return;
                }
                lastAllowed=url;lastAllowedHost=Protection.host(url);if(!lastAllowedHost.equals(compatHost))compatHost="";expected="";lastOkAt=-1L;playbackDiagnostics.reset();updateHost(url);loading.setVisibility(View.VISIBLE);
                injectProtectionFallback(v,false);
            }
            @Override public void onPageFinished(WebView v,String url){
                if(!browsing || "about:blank".equals(url))return;
                injectProtectionFallback(v,true);
                if(!cosmeticDocumentStart&&!cosmeticJs.isEmpty()){
                    final String finishedUrl=url;
                    handler.postDelayed(()->{if(browsing&&v==web&&finishedUrl.equals(lastAllowed))v.evaluateJavascript(cosmeticJs,null);},1100L);
                }
                if(firstLoad&&Protection.isHttps(url)){v.clearHistory();firstLoad=false;}
                loading.setVisibility(View.INVISIBLE);
                updateHost(url);maybeCleanStorage();
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();playbackDiagnostics.error(Protection.host(e.getUrl()),e.getPrimaryError(),"SSL");if(browsing) notice("Conexão insegura bloqueada");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                playbackDiagnostics.error(Protection.host(r.getUrl().toString()),e.getErrorCode(),"rede");
                if(r.isForMainFrame()){loading.setVisibility(View.INVISIBLE);notice("Página indisponível. Tente recarregar ou pesquisar no Google.");}
            }
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
                playbackDiagnostics.error(Protection.host(r.getUrl().toString()),response.getStatusCode(),"HTTP");
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(web==v){webFrame.removeView(v);webFrame.removeView(cursor);v.destroy();createWeb();
                    if(status!=null)status.bringToFront();showHome(false);Toast.makeText(MainActivity.this,"Navegador reiniciado",Toast.LENGTH_SHORT).show();}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean userGesture,android.os.Message result){
                blockedPopups.incrementAndGet();notice("Janela indesejada bloqueada");return false;
            }
            @Override public void onProgressChanged(WebView v,int progress){
                if(!browsing)return;loading.setProgress(progress);loading.setVisibility(progress<100?View.VISIBLE:View.INVISIBLE);
            }
            @Override public void onPermissionRequest(PermissionRequest req){req.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback callback){callback.invoke(origin,false,false);}
            @Override public boolean onJsAlert(WebView v,String url,String message,JsResult result){result.cancel();return true;}
            @Override public boolean onJsConfirm(WebView v,String url,String message,JsResult result){result.cancel();return true;}
            @Override public void onShowCustomView(View view,CustomViewCallback cb){
                if(videoFrame!=null){cb.onCustomViewHidden();return;}
                fullscreenCallback=cb;fullscreenContent=view;lastOkAt=-1L;fullscreenX=-1;fullscreenY=-1;
                videoFrame=new FrameLayout(MainActivity.this);videoFrame.setBackgroundColor(Color.BLACK);
                root.addView(videoFrame,new FrameLayout.LayoutParams(-1,-1));videoFrame.addView(view,new FrameLayout.LayoutParams(-1,-1));
                fullscreenCursor=new CursorLayer(MainActivity.this,true);fullscreenCursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                videoFrame.addView(fullscreenCursor,new FrameLayout.LayoutParams(-1,-1));
                // INVISIBLE retains the underlying WebView's measured viewport and
                // surface geometry. GONE can collapse it while Chromium transitions.
                browser.setVisibility(View.INVISIBLE);view.setFocusableInTouchMode(true);view.requestFocus();fullscreenCursor.bringToFront();immersive();
            }
            @Override public void onHideCustomView(){exitVideo();}
        });
        web.setDownloadListener((url,userAgent,disposition,mime,len)->notice("Downloads automáticos bloqueados"));
        for(View v:new View[]{homeButton,browserSearch,browserRefresh,webProtection,browserFullscreen})v.setNextFocusDownId(web.getId());
    }
    @android.annotation.TargetApi(24) private void installServiceWorkerGuard(){
        try{
            ServiceWorkerController c=ServiceWorkerController.getInstance();
            c.getServiceWorkerWebSettings().setAllowContentAccess(false);
            c.getServiceWorkerWebSettings().setAllowFileAccess(false);
            c.setServiceWorkerClient(new ServiceWorkerClient(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request){return intercept(request.getUrl().toString(),!request.isForMainFrame(),request.getMethod(),request.getRequestHeaders());}});
        }catch(RuntimeException ignored){}
    }
    private CommunityIndex.Match communityMatch(String host){
        if(remoteFilters==null||Protection.sameSiteHosts(lastAllowedHost,host))return CommunityIndex.Match.NONE;
        return remoteFilters.matchHost(host);
    }
    private CommunityIndex.Match communitySubresourceMatch(String host){
        CommunityIndex.Match match=communityMatch(host);
        // Explicit per-site diagnostic only. Never relax popup/ad-specific hosts,
        // local advertising rules or top-level redirects.
        return match==CommunityIndex.Match.GENERAL&&!compatHost.isEmpty()&&compatHost.equals(lastAllowedHost)
            ?CommunityIndex.Match.NONE:match;
    }
    private boolean communityBlocked(String url){
        return communityMatch(Protection.host(url))!=CommunityIndex.Match.NONE;
    }
    private WebResourceResponse intercept(String url,boolean subresource,String method,Map<String,String> headers){
        WebResourceResponse asset=testAssets==null?null:testAssets.intercept(url,headers);
        if(asset!=null)return asset;
        String host=Protection.host(url);
        String reason=null;
        if(Protection.blockResource(url))reason="local";
        else if(subresource){
            CommunityIndex.Match match=communitySubresourceMatch(host);
            if(match==CommunityIndex.Match.STRICT)reason="strict";
            else if(match==CommunityIndex.Match.GENERAL){
                if(MediaRequestPolicy.identifiedMedia(url,method,headers)){playbackDiagnostics.mediaAllowed();return null;}
                reason="general";
            }
        }
        if(reason==null)return null;
        playbackDiagnostics.block(host,reason);blockedRequests.incrementAndGet();
        return new WebResourceResponse("text/plain","UTF-8",204,"No Content",
            Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    private boolean decideNavigation(String url,boolean gesture){
        if(!browsing)return true;
        Protection.Navigation d=Protection.navigate(lastAllowed,url,gesture,expected.equals(url));
        if(!expected.equals(url)&&communityBlocked(url))d=Protection.Navigation.BLOCK;
        if(d==Protection.Navigation.ALLOW){expected=url;return false;}
        if(d==Protection.Navigation.CONFIRM&&!confirmPending){
            confirmPending=true;
            new AlertDialog.Builder(this).setTitle("Abrir outro site?")
                .setMessage("Destino: "+Protection.host(url)+"\nConfirme apenas se você escolheu este endereço.")
                .setNegativeButton("Bloquear",(a,b)->{blockedNav.incrementAndGet();focusPage();})
                .setPositiveButton("Abrir",(a,b)->openDirect(url))
                .setOnDismissListener(a->{confirmPending=false;}).show();
        }else {blockedNav.incrementAndGet();notice("Redirecionamento bloqueado");}
        return true;
    }
    private void openDirect(String url){
        if(!Protection.isHttps(url)||Protection.blockResource(url)){notice("Endereço não permitido");return;}
        hideKeyboard();boolean entering=!browsing;browsing=true;
        firstLoad=entering;lastOkAt=-1L;compatHost="";playbackDiagnostics.reset();lastAllowed=url;lastAllowedHost=Protection.host(url);expected=url;home.setVisibility(View.GONE);browser.setVisibility(View.VISIBLE);toolbar.setVisibility(View.VISIBLE);
        web.onResume();web.stopLoading();if(entering){pointerX=-1;pointerY=-1;}
        updateHost(url);web.loadUrl(url);focusPage();
    }
    void openPlaybackTest(){pointerX=-1;pointerY=-1;openDirect(PlaybackTestAssets.PAGE);}
    private void hideKeyboard(){
        View f=getCurrentFocus();if(f!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(),0);
    }
    private void focusPage(){if(web!=null&&browsing){web.requestFocus();cursor.setVisibility(View.VISIBLE);cursor.invalidate();}}
    private void showHome(boolean stop){
        exitVideo();hideKeyboard();lastOkAt=-1L;browsing=false;compatHost="";expected="";lastAllowed="";lastAllowedHost="";confirmPending=false;
        if(web!=null&&stop){web.stopLoading();web.loadUrl("about:blank");web.clearHistory();web.onPause();}
        if(browser!=null)browser.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);firstCard.requestFocus();maybeCleanStorage();requestStorageScan();if(remoteFilters!=null)remoteFilters.refresh(false);
    }
    private void exitVideo(){
        if(videoFrame==null)return;videoFrame.removeAllViews();root.removeView(videoFrame);videoFrame=null;fullscreenContent=null;fullscreenCursor=null;lastOkAt=-1L;
        WebChromeClient.CustomViewCallback cb=fullscreenCallback;fullscreenCallback=null;if(cb!=null)cb.onCustomViewHidden();
        if(browsing){browser.setVisibility(View.VISIBLE);toolbar.setVisibility(View.VISIBLE);focusPage();}immersive();maybeCleanStorage();
    }
    private void notice(String s){
        long now=SystemClock.uptimeMillis();if(s.equals(lastNotice)&&now-lastNoticeAt<1800)return;
        lastNotice=s;lastNoticeAt=now;
        if(!browsing||status==null){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();return;}
        status.setText(s);status.setVisibility(View.VISIBLE);status.bringToFront();
        handler.removeCallbacks(hideStatus);handler.postDelayed(hideStatus,2200);
    }
    private final Runnable hideStatus=()->{if(status!=null)status.setVisibility(View.GONE);};
    private void showProtection(){
        String detail="Requisições bloqueadas: "+blockedRequests.get()+"\nRedirecionamentos bloqueados: "+blockedNav.get()+
            "\nPop-ups bloqueados: "+blockedPopups.get()+"\n\nFiltro de rede ativo • HTTPS • Cookies de terceiros bloqueados.\n"+
            (documentStart&&cosmeticDocumentStart?"Proteção de scripts antes do carregamento, inclusive em frames.":"Proteção de scripts em modo compatível; o filtro de rede continua ativo.")+
            "\n\nPublicidade de apostas e promoções bloqueadas. Não escaneie QR codes desconhecidos; verificações legítimas são preservadas. Anúncios integrados ao vídeo podem escapar do filtro.\n\n"+(remoteFilters==null?"":remoteFilters.status()+"\n\n")+storageDetail();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Proteção ativa").setMessage(detail)
            .setPositiveButton("Fechar",(d,w)->{}).setNegativeButton("Atualizar filtros",(d,w)->{if(remoteFilters!=null)notice(remoteFilters.refresh(true)?"Atualizando listas em segundo plano":"Atualização em andamento ou recente");}).setNeutralButton("Diagnóstico",(d,w)->showPlaybackDiagnostics()).create();
        dialog.show();
    }
    private void showPlaybackDiagnostics(){
        String report=playbackDiagnostics.report()+
            (!compatHost.isEmpty()?"\nCompatibilidade temporária ativa. Filtros locais e pop-ups permanecem ativos.":"");
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Diagnóstico do player").setMessage(report+"\n\nNão é possível ver o estado interno de um player externo fechado.")
            .setPositiveButton("Testar vídeo local",(d,w)->openPlaybackTest()).setNeutralButton("Compatibilidade",(d,w)->showCompatibility()).setNegativeButton("Voltar",(d,w)->showProtection()).create();
        dlg.show();
        if(browsing&&web!=null){
            web.evaluateJavascript("(function(){var a=document.querySelectorAll('video'),s=[];for(var i=0;i<Math.min(a.length,3);i++){var v=a[i],ahead=0,q=v.getVideoPlaybackQuality?v.getVideoPlaybackQuality():null;for(var j=0;j<v.buffered.length;j++){if(v.buffered.start(j)<=v.currentTime&&v.currentTime<=v.buffered.end(j))ahead=Math.max(0,v.buffered.end(j)-v.currentTime);}s.push('Vídeo '+(i+1)+': '+(v.paused?'pausado':'ativo')+', tempo '+v.currentTime.toFixed(1)+'s, buffer '+ahead.toFixed(1)+'s, estado '+v.readyState+'/'+v.networkState+', erro '+(v.error?v.error.code:0)+(q?', quadros perdidos '+q.droppedVideoFrames+'/'+q.totalVideoFrames:''));}return s.length?s.join(' | '):'Nenhum vídeo acessível neste quadro';})()",value->{
                if(dlg.isShowing())dlg.setMessage(report+"\n\n"+(value==null?"Estado não disponível":value));
            });
        }
    }
    private void showCompatibility(){
        if(!browsing||web==null){notice("Abra uma página primeiro");return;}
        final String host=lastAllowedHost;
        final boolean active=host.equals(compatHost);
        new AlertDialog.Builder(this).setTitle("Compatibilidade da página")
            .setMessage(active?"Restaurar filtro comunitário geral?":
                "Se um player legítimo não carregar, teste sem a lista comunitária geral nesta página. O bloqueio de anúncios conhecidos, pop-ups, protocolos inseguros e redirecionamentos continua ativo. Outros rastreadores podem carregar durante o teste.")
            .setNegativeButton("Cancelar",null).setNeutralButton("Limpar cache",(d,w)->performCacheCleanup(true))
            .setPositiveButton(active?"Restaurar":"Testar",(d,w)->{
                if(browsing&&web!=null&&host.equals(lastAllowedHost)){
                    compatHost=active?"":host;expected=lastAllowed;web.reload();focusPage();
                }
            }).show();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();boolean down=e.getAction()==KeyEvent.ACTION_DOWN;
        if(key==KeyEvent.KEYCODE_MENU || key==KeyEvent.KEYCODE_SETTINGS){
            if(down&&e.getRepeatCount()==0){
                if(videoFrame!=null)exitVideo();
                else if(browsing){if(toolbar.getVisibility()==View.VISIBLE&&toolbar.hasFocus()){toolbar.setVisibility(View.GONE);focusPage();}
                    else {toolbar.setVisibility(View.VISIBLE);homeButton.requestFocus();cursor.setVisibility(View.GONE);}}
                else showProtection();
            }return true;
        }
        if(videoFrame!=null){
            if(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
                if(down)moveFullscreenPointer(key,e.getRepeatCount());return true;
            }
            if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER){
                if(down&&e.getRepeatCount()==0)clickFullscreenPointer();return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if(browsing&&web!=null&&web.hasFocus()){
            if(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
                if(down)movePointer(key,e.getRepeatCount());return true;
            }
            if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER){
                if(down&&e.getRepeatCount()==0)confirmPointer();return true;
            }
            if(key==KeyEvent.KEYCODE_PAGE_UP||key==KeyEvent.KEYCODE_PAGE_DOWN){
                if(down)web.scrollBy(0,key==KeyEvent.KEYCODE_PAGE_UP?-web.getHeight()/2:web.getHeight()/2);return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    private void initPointer(){
        float w=web.getWidth(),h=web.getHeight();
        if(pointerX<0||pointerY<0){pointerX=w/2f;pointerY=h/2f;}
        pointerX=Math.max(0,Math.min(w-1,pointerX));pointerY=Math.max(0,Math.min(h-1,pointerY));
    }
    private void movePointer(int key,int repeat){
        initPointer();float step=dp(Math.min(65,23+repeat*3)),pad=dp(18);float w=web.getWidth(),h=web.getHeight();
        if(w<2*pad||h<2*pad)return;
        if(key==KeyEvent.KEYCODE_DPAD_UP){if(pointerY<=pad+1&&web.getScrollY()==0){toolbar.setVisibility(View.VISIBLE);homeButton.requestFocus();cursor.setVisibility(View.GONE);return;}pointerY-=step;}
        if(key==KeyEvent.KEYCODE_DPAD_DOWN)pointerY+=step;
        if(key==KeyEvent.KEYCODE_DPAD_LEFT)pointerX-=step;
        if(key==KeyEvent.KEYCODE_DPAD_RIGHT)pointerX+=step;
        if(pointerY<pad){smoothRemoteScroll(0,-Math.round(step*3));pointerY=pad;}
        if(pointerY>h-pad){smoothRemoteScroll(0,Math.round(step*3));pointerY=h-pad;}
        if(pointerX<pad){smoothRemoteScroll(-Math.round(step*2),0);pointerX=pad;}
        if(pointerX>w-pad){smoothRemoteScroll(Math.round(step*2),0);pointerX=w-pad;}
        cursor.setVisibility(View.VISIBLE);cursor.postInvalidateOnAnimation();
    }
    private void confirmPointer(){
        if(web==null||!browsing)return;initPointer();long now=SystemClock.uptimeMillis();
        if(RemoteGesture.isDoublePress(lastOkAt,now,lastOkX,lastOkY,pointerX,pointerY,dp(10),lastAllowed.equals(lastOkPage))){
            lastOkAt=-1L;
            // Deliver a second genuine remote click to an independently injected frame.
            // Its capture handler starts a detected paused video without toggling it back off.
            // A delayed fallback handles video/iframe fullscreen when no native view appeared.
            if(playerDocumentStart){
                final WebView active=web;final String page=lastAllowed;
                clickPointer();
                handler.postDelayed(()->{if(browsing&&web==active&&videoFrame==null&&page.equals(lastAllowed))requestPlayerFullscreen();},140L);
            }else requestPlayerFullscreen();
            return;
        }
        lastOkAt=now;lastOkX=pointerX;lastOkY=pointerY;lastOkPage=lastAllowed;
        clickPointer();
    }
    private void requestPlayerFullscreen(){
        if(web==null||web.getWidth()<1||web.getHeight()<1||fullscreenJs.isEmpty())return;
        final WebView current=web;final String page=lastAllowed;
        double fx=Math.max(0d,Math.min(1d,pointerX/web.getWidth()));
        double fy=Math.max(0d,Math.min(1d,pointerY/web.getHeight()));
        // Standard play() only on a positively identified paused video after intentional double OK.
        String script=fullscreenJs+"("+Double.toString(fx)+","+Double.toString(fy)+");";
        web.evaluateJavascript(script,result->{
            if(!browsing||web!=current||!page.equals(lastAllowed)||videoFrame!=null)return;
            if(!"\"not-player\"".equals(result)&&result!=null&&
                (result.contains("fullscreen-requested")||result.contains("fullscreen-active"))){
                toolbar.setVisibility(View.GONE);focusPage();
                current.post(()->{if(browsing&&web==current&&videoFrame==null){focusPage();cursor.invalidate();}});
            }
        });
    }
    private void clickPointer(){
        initPointer();long t=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,pointerX,pointerY,0);
        MotionEvent up=MotionEvent.obtain(t,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,pointerX,pointerY,0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        web.dispatchTouchEvent(down);web.dispatchTouchEvent(up);down.recycle();up.recycle();cursor.invalidate();
    }
    private void initFullscreenPointer(){
        if(videoFrame==null)return;
        float w=videoFrame.getWidth(),h=videoFrame.getHeight();
        if(w<1||h<1)return;
        if(fullscreenX<0||fullscreenY<0){fullscreenX=w/2f;fullscreenY=h/2f;}
        fullscreenX=Math.max(0,Math.min(w-1,fullscreenX));fullscreenY=Math.max(0,Math.min(h-1,fullscreenY));
    }
    private void moveFullscreenPointer(int key,int repeat){
        if(videoFrame==null||fullscreenCursor==null)return;initFullscreenPointer();
        float step=dp(Math.min(65,23+repeat*3));
        if(key==KeyEvent.KEYCODE_DPAD_UP)fullscreenY-=step;
        if(key==KeyEvent.KEYCODE_DPAD_DOWN)fullscreenY+=step;
        if(key==KeyEvent.KEYCODE_DPAD_LEFT)fullscreenX-=step;
        if(key==KeyEvent.KEYCODE_DPAD_RIGHT)fullscreenX+=step;
        initFullscreenPointer();fullscreenCursor.setVisibility(View.VISIBLE);fullscreenCursor.invalidate();
    }
    private void clickFullscreenPointer(){
        View target=fullscreenContent;if(target==null||videoFrame==null)return;initFullscreenPointer();
        long t=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,fullscreenX,fullscreenY,0);
        MotionEvent up=MotionEvent.obtain(t,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,fullscreenX,fullscreenY,0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        boolean consumed=target.dispatchTouchEvent(down);consumed=target.dispatchTouchEvent(up)||consumed;
        down.recycle();up.recycle();
        if(!consumed&&fullscreenContent==target){
            target.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER));
            target.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_CENTER));
        }
        if(fullscreenCursor!=null)fullscreenCursor.invalidate();
    }
    private final class CursorLayer extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final boolean full;
        CursorLayer(Context c,boolean full){super(c);this.full=full;setFocusable(false);setClickable(false);}
        @Override public void onDraw(Canvas canvas){
            super.onDraw(canvas);if(!browsing)return;
            float x,y;if(full){if(videoFrame==null)return;initFullscreenPointer();x=fullscreenX;y=fullscreenY;}
            else{if(web==null||!web.hasFocus())return;initPointer();x=pointerX;y=pointerY;}
            if(x<0||y<0)return;
            p.setStyle(Paint.Style.FILL);p.setColor(0xaa06131b);canvas.drawCircle(x,y,dp(12),p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(ACCENT);canvas.drawCircle(x,y,dp(10),p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);canvas.drawCircle(x,y,dp(2.5f),p);
        }
    }
    @Override public void onBackPressed(){
        if(videoFrame!=null){exitVideo();return;}
        if(browsing){
            if(toolbar.getVisibility()==View.GONE){toolbar.setVisibility(View.VISIBLE);lastOkAt=-1L;focusPage();return;}
            if(web.canGoBack()){WebBackForwardList list=web.copyBackForwardList();int i=list.getCurrentIndex()-1;
                if(i>=0){String prior=list.getItemAtIndex(i).getUrl();if(Protection.isHttps(prior)&&!Protection.blockResource(prior)){expected=prior;lastAllowed=prior;lastAllowedHost=Protection.host(prior);web.goBack();focusPage();return;}}
            }showHome(true);return;
        }super.onBackPressed();
    }
    private void requestStorageScan(){
        if(destroyed||storageScanning)return;storageScanning=true;
        storageWorker.execute(()->{
            StorageSupervisor.Snapshot measured=StorageSupervisor.measure(getApplicationContext());
            handler.post(()->{
                if(destroyed)return;storageScanning=false;
                storageTotal=measured.totalBytes;storageCache=measured.cacheBytes;storageEstimated=measured.estimated;
                boolean newPressure=StoragePolicy.cachePressure(storageTotal,storagePressure);
                if(newPressure!=storagePressure){
                    storagePressure=newPressure;
                    // Keep the normal browser cache during playback; clearing remains deferred to safe moments.
                }
                cleanupPending=StoragePolicy.shouldClean(storageTotal,lastCleanup,SystemClock.elapsedRealtime());
                maybeCleanStorage();
            });
        });
    }
    private void maybeCleanStorage(){
        if(destroyed||web==null||!cleanupPending||videoFrame!=null||mediaCheckPending)return;
        if(!browsing){performCacheCleanup(false);return;}
        if(loading==null||loading.getVisibility()==View.VISIBLE)return;
        final String checkedPage=lastAllowed;
        mediaCheckPending=true;
        // Resist interrupting a video or opaque embedded player: defer until home when uncertain.
        web.evaluateJavascript("(function(){try{return !document.querySelector('iframe') && !Array.prototype.some.call(document.querySelectorAll('video,audio'),function(m){return !m.paused && !m.ended;});}catch(e){return false;}})()",value->{
            mediaCheckPending=false;
            if(!destroyed&&cleanupPending&&videoFrame==null&&browsing&&checkedPage.equals(lastAllowed)&&
                "true".equals(value)&&loading.getVisibility()!=View.VISIBLE)performCacheCleanup(false);
            else if(!browsing)maybeCleanStorage();
        });
    }
    private void performCacheCleanup(boolean manual){
        if(destroyed||web==null||(!manual&&videoFrame!=null))return;
        cleanupPending=false;lastCleanup=SystemClock.elapsedRealtime();
        // WebView's cache-only API; do not clear cookies, WebStorage, databases, history or preferences.
        web.clearCache(true);
        storageWorker.execute(()->StorageSupervisor.clearOwnedTemp(getApplicationContext()));
        handler.postDelayed(this::requestStorageScan,2200L);
        if(manual)notice("Cache limpo. Logins e preferências mantidos.");
    }
    private String storageDetail(){
        String used=storageTotal<0?"Medindo…":String.format(new Locale("pt","BR"),"%.1f MB",storageTotal/(1024f*1024f));
        String cache=storageCache<0?"":String.format(new Locale("pt","BR"),"\nCache detectado: %.1f MB",storageCache/(1024f*1024f));
        return "Armazenamento"+(storageEstimated?" (estimativa)":"")+": "+used+" / 70 MB"+cache+
            "\nLimpeza automática do cache e temporários; cookies, sessões e preferências são preservados."+
            (cleanupPending?"\nLimpeza pendente até um momento seguro.":"")+
            (storagePressure?"\nLimite de armazenamento atingido. Limpeza no próximo momento seguro, sem alterar o cache durante reprodução.":"");
    }
    @Override protected void onStart(){super.onStart();handler.removeCallbacks(cacheTask);handler.post(cacheTask);}
    @Override protected void onStop(){handler.removeCallbacks(cacheTask);super.onStop();}
    @Override protected void onPause(){super.onPause();if(web!=null)web.onPause();CookieManager.getInstance().flush();}
    @Override protected void onResume(){super.onResume();if(web!=null&&browsing)web.onResume();immersive();requestStorageScan();}
    @Override protected void onDestroy(){destroyed=true;if(remoteFilters!=null)remoteFilters.close();storageWorker.shutdownNow();handler.removeCallbacksAndMessages(null);exitVideo();if(web!=null){web.stopLoading();webFrame.removeView(web);web.destroy();web=null;}super.onDestroy();}
}
