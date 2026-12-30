package br.com.internet.novo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.*;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final int BG=0xff071018, PANEL=0xff12232d, TEXT=0xfff3f8fa, MUTED=0xffa8bac4, ACCENT=0xff72e3df;
    private static final String[][] SHORTCUTS={
        {"Google","google.com","G","#134C46","https://www.google.com/"},
        {"YouTube","youtube.com","▶","#74292F","https://www.youtube.com/"},
        {"FuteMAX","futemax.healthcare","F","#1C573A","https://futemax.healthcare/"},
        {"Multicanais","multicanais.im","M","#4D386B","https://multicanais.im/"},
        {"Multicanais HD","multicanaishd.download","M","#174D75","https://multicanaishd.download/"},
        {"Pobreflix","pobreflixtv.services","P","#542D73","https://www.pobreflixtv.services/"},
        {"Filme Favoritos","filmefavoritos.com","F","#632D49","https://filmefavoritos.com/"},
        {"Pobreflix MBA","pobreflix.mba","P","#6D302F","https://www.pobreflix.mba/"}
    };
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AtomicInteger blockedRequests=new AtomicInteger(), blockedNav=new AtomicInteger(), blockedPopups=new AtomicInteger();
    private FrameLayout root, webFrame, videoFrame;
    private LinearLayout home, browser, toolbar;
    private EditText homeAddress, address;
    private TextView status;
    private ProgressBar loading;
    private WebView web;
    private CursorLayer cursor;
    private View firstCard, homeButton, webProtection;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private String lastAllowed="", expected="", guardJs="";
    private boolean browsing, firstLoad, documentStart, confirmPending;
    private float pointerX=-1,pointerY=-1;
    private final Runnable cacheTask=new Runnable(){public void run(){
        if(web!=null && !browsing && folderBytes(getCacheDir(),0)>150L*1024*1024) web.clearCache(true);
        handler.postDelayed(this,120000L);
    }};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();
        root=new FrameLayout(this); root.setBackgroundColor(BG); setContentView(root);
        try(InputStream in=getAssets().open("protection.js"); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buf=new byte[4096]; int n; while((n=in.read(buf))!=-1) out.write(buf,0,n);
            guardJs=out.toString("UTF-8");
        }catch(IOException e){guardJs="";}
        buildHome(); buildBrowser(); showHome(false);
        handler.postDelayed(cacheTask,120000L);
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
    private StateListDrawable focusBackground(int color,float radius) {
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},shape(0xff264a52,radius,3,ACCENT));
        d.addState(new int[]{android.R.attr.state_pressed},shape(0xff335b63,radius,3,ACCENT));
        d.addState(new int[]{},shape(color,radius,1,0xff29414a));return d;
    }
    private TextView button(String title, View.OnClickListener listener) {
        TextView b=text(title,15,TEXT,true); b.setGravity(Gravity.CENTER);b.setPadding(dp(15),dp(10),dp(15),dp(10));
        b.setBackground(focusBackground(PANEL,12)); b.setFocusable(true);b.setClickable(true);b.setOnClickListener(listener);b.setId(View.generateViewId());return b;
    }
    private TextClock clock(int size){
        TextClock c=new TextClock(this);c.setFormat12Hour("HH:mm");c.setFormat24Hour("HH:mm");
        c.setTextSize(size);c.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));c.setTextColor(TEXT);
        c.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);c.setIncludeFontPadding(false);return c;
    }
    private EditText addressField(){
        EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(TEXT);e.setHintTextColor(MUTED);
        e.setTextSize(16);e.setSelectAllOnFocus(true);e.setPadding(dp(16),dp(5),dp(16),dp(5));
        e.setBackground(focusBackground(PANEL,12));e.setHint("Pesquisar ou digitar endereço");
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        e.setImeOptions(EditorInfo.IME_ACTION_GO); e.setId(View.generateViewId());
        e.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_GO || (event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                openInput(e.getText().toString());return true;
            }return false;});
        return e;
    }
    private void buildHome() {
        home=vertical();home.setPadding(dp(32),dp(20),dp(32),dp(22));root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=horizontal();home.addView(header,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView name=text("Internet",30,TEXT,true);header.addView(name,new LinearLayout.LayoutParams(0,-1,1));name.setGravity(Gravity.CENTER_VERTICAL);
        TextView shield=button("Proteção ativa",v->showProtection());header.addView(shield,new LinearLayout.LayoutParams(-2,dp(44)));
        TextClock time=clock(44);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(155),-1);cp.leftMargin=dp(20);header.addView(time,cp);
        LinearLayout search=horizontal();LinearLayout.LayoutParams searchP=new LinearLayout.LayoutParams(-1,dp(48));searchP.topMargin=dp(12);home.addView(search,searchP);
        homeAddress=addressField();search.addView(homeAddress,new LinearLayout.LayoutParams(0,-1,1));
        TextView go=button("Abrir",v->openInput(homeAddress.getText().toString()));LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(105),-1);gp.leftMargin=dp(10);search.addView(go,gp);
        TextView label=text("Atalhos",19,MUTED,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(29));lp.topMargin=dp(13);home.addView(label,lp);
        label.setGravity(Gravity.CENTER_VERTICAL);
        View[][] cards=new View[2][4];
        for(int r=0;r<2;r++){
            LinearLayout row=horizontal();LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,0,1);if(r>0)rp.topMargin=dp(9);home.addView(row,rp);
            for(int col=0;col<4;col++){
                String[] item=SHORTCUTS[r*4+col];LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(dp(13),dp(7),dp(10),dp(7));tile.setBackground(focusBackground(Color.parseColor(item[3]),14));
                tile.setId(View.generateViewId());tile.setFocusable(true);tile.setClickable(true);
                tile.setContentDescription(item[0]+", "+item[1]);
                TextView glyph=text(item[2],29,TEXT,true);tile.addView(glyph,new LinearLayout.LayoutParams(-1,0,1));glyph.setGravity(Gravity.CENTER_VERTICAL);
                TextView title=text(item[0],17,TEXT,true);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(title);
                TextView domain=text(item[1],10,0xffdfebef,false);domain.setMaxLines(1);domain.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams dp2=new LinearLayout.LayoutParams(-1,-2);dp2.topMargin=dp(4);tile.addView(domain,dp2);
                LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-1,1);if(col>0)tp.leftMargin=dp(9);row.addView(tile,tp);
                tile.setOnClickListener(v->openDirect(item[4]));cards[r][col]=tile;
            }
        }
        firstCard=cards[0][0];
        for(int r=0;r<2;r++)for(int c=0;c<4;c++){
            View v=cards[r][c];v.setNextFocusUpId(r==0?homeAddress.getId():cards[r-1][c].getId());
            if(r==0)v.setNextFocusDownId(cards[1][c].getId());
            else v.setNextFocusDownId(v.getId());
            v.setNextFocusLeftId(cards[r][Math.max(0,c-1)].getId());v.setNextFocusRightId(cards[r][Math.min(3,c+1)].getId());
        }
        homeAddress.setNextFocusDownId(firstCard.getId());go.setNextFocusDownId(cards[0][3].getId());shield.setNextFocusDownId(homeAddress.getId());
    }
    private void buildBrowser(){
        browser=vertical();browser.setBackgroundColor(BG);root.addView(browser,new FrameLayout.LayoutParams(-1,-1));
        toolbar=horizontal();toolbar.setPadding(dp(10),dp(6),dp(10),dp(6));toolbar.setBackgroundColor(0xff0a151e);
        browser.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(57)));
        homeButton=button("Início",v->showHome(true));toolbar.addView(homeButton,new LinearLayout.LayoutParams(-2,-1));
        address=addressField();LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,-1,1);ap.leftMargin=dp(8);toolbar.addView(address,ap);
        TextView refresh=button("Recarregar",v->{if(web!=null){web.reload();focusPage();}});addTool(refresh);
        webProtection=button("Proteção",v->showProtection());addTool(webProtection);
        TextView hide=button("Tela cheia",v->{toolbar.setVisibility(View.GONE);focusPage();});addTool(hide);
        TextClock time=clock(25);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(92),-1);cp.leftMargin=dp(10);toolbar.addView(time,cp);
        loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loading.setMax(100);loading.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        browser.addView(loading,new LinearLayout.LayoutParams(-1,dp(2)));loading.setVisibility(View.INVISIBLE);
        webFrame=new FrameLayout(this);browser.addView(webFrame,new LinearLayout.LayoutParams(-1,0,1));createWeb();
        status=text("",13,TEXT,false);status.setGravity(Gravity.CENTER);status.setPadding(dp(12),dp(8),dp(12),dp(8));status.setBackground(shape(0xe6213942,10,0,0));
        FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);sp.bottomMargin=dp(16);webFrame.addView(status,sp);status.setVisibility(View.GONE);
        browser.setVisibility(View.GONE);
    }
    private void addTool(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-1);p.leftMargin=dp(7);toolbar.addView(v,p);}
    private void createWeb(){
        web=new WebView(this);web.setId(View.generateViewId());web.setBackgroundColor(BG);
        web.setFocusable(true);web.setFocusableInTouchMode(true);webFrame.addView(web,new FrameLayout.LayoutParams(-1,-1));
        cursor=new CursorLayer(this);cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        webFrame.addView(cursor,new FrameLayout.LayoutParams(-1,-1));cursor.setVisibility(View.GONE);
        web.setOnFocusChangeListener((v,hasFocus)->{if(cursor!=null){cursor.setVisibility(hasFocus&&browsing?View.VISIBLE:View.GONE);cursor.invalidate();}});
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setTextZoom(100);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        documentStart=false;
        try {
            if(!guardJs.isEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,guardJs,Collections.singleton("*"));documentStart=true;
            }
        }catch(RuntimeException ignored){}
        if(Build.VERSION.SDK_INT>=24) installServiceWorkerGuard();
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest r){
                return intercept(r.getUrl().toString());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,String url){return intercept(url);}
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(!req.isForMainFrame()) {
                    if(!Protection.isHttps(url) || Protection.blockResource(url)){blockedNav.incrementAndGet();return true;}return false;
                }
                return decideNavigation(url,req.hasGesture());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return decideNavigation(url,false);}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap favicon){
                if(!browsing || "about:blank".equals(url))return;
                if(!Protection.isHttps(url)||Protection.blockResource(url)||
                   (!expected.equals(url)&&!Protection.sameSite(lastAllowed,url)&&!Protection.sameSite(expected,url))){
                    v.stopLoading();blockedNav.incrementAndGet();notice("Redirecionamento bloqueado");return;
                }
                lastAllowed=url;expected="";address.setText(url);loading.setVisibility(View.VISIBLE);
                if(!documentStart&&!guardJs.isEmpty())v.evaluateJavascript(guardJs,null);
            }
            @Override public void onPageFinished(WebView v,String url){
                if(!browsing || "about:blank".equals(url))return;
                if(!documentStart&&!guardJs.isEmpty())v.evaluateJavascript(guardJs,null);
                if(firstLoad&&Protection.isHttps(url)){v.clearHistory();firstLoad=false;}
                loading.setVisibility(View.INVISIBLE);
                if(!address.hasFocus())address.setText(url);
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();if(browsing) notice("Conexão insegura bloqueada");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame()){loading.setVisibility(View.INVISIBLE);notice("Página indisponível. Tente recarregar ou outro endereço.");}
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
                fullscreenCallback=cb;videoFrame=new FrameLayout(MainActivity.this);videoFrame.setBackgroundColor(Color.BLACK);
                root.addView(videoFrame,new FrameLayout.LayoutParams(-1,-1));videoFrame.addView(view,new FrameLayout.LayoutParams(-1,-1));
                browser.setVisibility(View.GONE);view.setFocusableInTouchMode(true);view.requestFocus();immersive();
            }
            @Override public void onHideCustomView(){exitVideo();}
        });
        web.setDownloadListener((url,userAgent,disposition,mime,len)->notice("Downloads automáticos bloqueados"));
        homeButton.setNextFocusDownId(web.getId());address.setNextFocusDownId(web.getId());webProtection.setNextFocusDownId(web.getId());
    }
    @android.annotation.TargetApi(24) private void installServiceWorkerGuard(){
        try{
            ServiceWorkerController c=ServiceWorkerController.getInstance();
            c.getServiceWorkerWebSettings().setAllowContentAccess(false);
            c.getServiceWorkerWebSettings().setAllowFileAccess(false);
            c.setServiceWorkerClient(new ServiceWorkerClient(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request){return intercept(request.getUrl().toString());}});
        }catch(RuntimeException ignored){}
    }
    private WebResourceResponse intercept(String url){
        if(!Protection.blockResource(url))return null;
        blockedRequests.incrementAndGet();
        return new WebResourceResponse("text/plain","UTF-8",204,"No Content",
            Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    private boolean decideNavigation(String url,boolean gesture){
        if(!browsing)return true;
        Protection.Navigation d=Protection.navigate(lastAllowed,url,gesture,expected.equals(url));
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
    private void openInput(String value){
        String q=value.trim();if(q.isEmpty()){openDirect("https://www.google.com/");return;}
        if(q.startsWith("http://"))q="https://"+q.substring(7);
        if(q.startsWith("https://")){openDirect(q);return;}
        if(!q.contains(" ")&&q.contains(".")&&!q.contains(":")){openDirect("https://"+q);return;}
        try{openDirect("https://www.google.com/search?q="+URLEncoder.encode(q,"UTF-8"));}catch(Exception ignored){}
    }
    private void openDirect(String url){
        if(!Protection.isHttps(url)||Protection.blockResource(url)){notice("Endereço não permitido");return;}
        hideKeyboard();boolean entering=!browsing;browsing=true;
        firstLoad=entering;lastAllowed=url;expected=url;home.setVisibility(View.GONE);browser.setVisibility(View.VISIBLE);toolbar.setVisibility(View.VISIBLE);
        web.onResume();web.stopLoading();if(entering){pointerX=-1;pointerY=-1;}
        address.setText(url);web.loadUrl(url);focusPage();
    }
    private void hideKeyboard(){
        View f=getCurrentFocus();if(f!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(),0);
    }
    private void focusPage(){if(web!=null&&browsing){web.requestFocus();cursor.setVisibility(View.VISIBLE);cursor.invalidate();}}
    private void showHome(boolean stop){
        exitVideo();hideKeyboard();browsing=false;expected="";lastAllowed="";confirmPending=false;
        if(web!=null&&stop){web.stopLoading();web.loadUrl("about:blank");web.clearHistory();web.onPause();}
        if(browser!=null)browser.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);firstCard.requestFocus();
    }
    private void exitVideo(){
        if(videoFrame==null)return;root.removeView(videoFrame);videoFrame=null;
        WebChromeClient.CustomViewCallback cb=fullscreenCallback;fullscreenCallback=null;if(cb!=null)cb.onCustomViewHidden();
        if(browsing){browser.setVisibility(View.VISIBLE);focusPage();}immersive();
    }
    private void notice(String s){
        if(!browsing||status==null){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();return;}
        status.setText(s);status.setVisibility(View.VISIBLE);status.bringToFront();
        handler.removeCallbacks(hideStatus);handler.postDelayed(hideStatus,2200);
    }
    private final Runnable hideStatus=()->{if(status!=null)status.setVisibility(View.GONE);};
    private void showProtection(){
        String detail="Requisições bloqueadas: "+blockedRequests.get()+"\nRedirecionamentos bloqueados: "+blockedNav.get()+
            "\nPop-ups bloqueados: "+blockedPopups.get()+"\n\nFiltro de rede ativo • HTTPS • Cookies de terceiros bloqueados.\n"+
            (documentStart?"Proteção de scripts antes do carregamento.":"Proteção de scripts em modo compatível; o filtro de rede continua ativo.")+
            "\n\nAnúncios integrados ao próprio vídeo podem escapar do filtro.";
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Proteção ativa").setMessage(detail)
            .setPositiveButton("Fechar",(d,w)->{}).setNeutralButton("Limpar cache",(d,w)->{web.clearCache(true);notice("Cache limpo");}).create();
        dialog.show();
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
        if(videoFrame!=null)return super.dispatchKeyEvent(e);
        if(browsing&&web!=null&&web.hasFocus()){
            if(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
                if(down)movePointer(key,e.getRepeatCount());return true;
            }
            if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER){
                if(down&&e.getRepeatCount()==0)clickPointer();return true;
            }
            if(key==KeyEvent.KEYCODE_PAGE_UP||key==KeyEvent.KEYCODE_PAGE_DOWN){
                if(down)web.scrollBy(0,key==KeyEvent.KEYCODE_PAGE_UP?-web.getHeight()/2:web.getHeight()/2);return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    private void initPointer(){if(pointerX<0||pointerY<0){pointerX=web.getWidth()/2f;pointerY=web.getHeight()/2f;}}
    private void movePointer(int key,int repeat){
        initPointer();float step=dp(Math.min(65,23+repeat*3)),pad=dp(18);float w=web.getWidth(),h=web.getHeight();
        if(w<2*pad||h<2*pad)return;
        if(key==KeyEvent.KEYCODE_DPAD_UP){if(pointerY<=pad+1&&web.getScrollY()==0){toolbar.setVisibility(View.VISIBLE);homeButton.requestFocus();cursor.setVisibility(View.GONE);return;}pointerY-=step;}
        if(key==KeyEvent.KEYCODE_DPAD_DOWN)pointerY+=step;
        if(key==KeyEvent.KEYCODE_DPAD_LEFT)pointerX-=step;
        if(key==KeyEvent.KEYCODE_DPAD_RIGHT)pointerX+=step;
        if(pointerY<pad){web.scrollBy(0,-Math.round(step*3));pointerY=pad;}
        if(pointerY>h-pad){web.scrollBy(0,Math.round(step*3));pointerY=h-pad;}
        if(pointerX<pad){web.scrollBy(-Math.round(step*2),0);pointerX=pad;}
        if(pointerX>w-pad){web.scrollBy(Math.round(step*2),0);pointerX=w-pad;}
        cursor.setVisibility(View.VISIBLE);cursor.invalidate();
    }
    private void clickPointer(){
        initPointer();long t=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,pointerX,pointerY,0);
        MotionEvent up=MotionEvent.obtain(t,t+35,MotionEvent.ACTION_UP,pointerX,pointerY,0);
        web.dispatchTouchEvent(down);web.dispatchTouchEvent(up);down.recycle();up.recycle();cursor.invalidate();
    }
    private final class CursorLayer extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);CursorLayer(Context c){super(c);setFocusable(false);setClickable(false);}
        @Override public void onDraw(Canvas canvas){super.onDraw(canvas);if(!browsing||!web.hasFocus())return;initPointer();
            p.setStyle(Paint.Style.FILL);p.setColor(0xaa06131b);canvas.drawCircle(pointerX,pointerY,dp(12),p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(ACCENT);canvas.drawCircle(pointerX,pointerY,dp(10),p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);canvas.drawCircle(pointerX,pointerY,dp(2.5f),p);}
    }
    @Override public void onBackPressed(){
        if(videoFrame!=null){exitVideo();return;}
        if(browsing){
            if(web.canGoBack()){WebBackForwardList list=web.copyBackForwardList();int i=list.getCurrentIndex()-1;
                if(i>=0){String prior=list.getItemAtIndex(i).getUrl();if(Protection.isHttps(prior)&&!Protection.blockResource(prior)){expected=prior;lastAllowed=prior;web.goBack();focusPage();return;}}
            }showHome(true);return;
        }super.onBackPressed();
    }
    private long folderBytes(File f,int depth){if(f==null||depth>8)return 0;if(f.isFile())return f.length();long total=0;File[] files=f.listFiles();if(files!=null)for(File x:files){total+=folderBytes(x,depth+1);if(total>160L*1024*1024)break;}return total;}
    @Override protected void onPause(){super.onPause();if(web!=null)web.onPause();CookieManager.getInstance().flush();}
    @Override protected void onResume(){super.onResume();if(web!=null&&browsing)web.onResume();immersive();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);exitVideo();if(web!=null){web.stopLoading();webFrame.removeView(web);web.destroy();web=null;}super.onDestroy();}
}
