package br.com.seeyou.webtv;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** One WebView, no content catalog, no added persistent toolbar, no media proxy. */
public final class MainActivity extends Activity {
    private WebView web;
    private FrameLayout root,fullScreen;
    private View custom;
    private WebChromeClient.CustomViewCallback customCallback;
    private ProgressBar progress;
    private LinearLayout errorPanel;
    private TextView errorText;
    private Handler handler=new Handler(Looper.getMainLooper());
    private ExecutorService storageWorker=Executors.newSingleThreadExecutor();
    private RemoteFilterStore filters;
    private final AtomicLong blocked=new AtomicLong();
    private String navJs="",adJs="",lastSafe=WebPolicy.HOME;
    private boolean early,loading=true,closed,scanning,pressure,cleanupPending,checkingMedia,backBusy,started;
    private volatile boolean authAllowed;
    private long total=-1,cache=-1,lastClean=-1;
    private boolean estimated=true;
    private final Runnable storageTick=new Runnable(){public void run(){if(!started||closed)return;scan();handler.postDelayed(this,25000);}};
    private final Runnable finishLoading=()->{if(!closed&&loading){loading=false;progress.setVisibility(View.GONE);}};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        tv.updates.Updates.start(this);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
        filters=new RemoteFilterStore(getApplicationContext());
        navJs=asset("tv-navigation.js");adJs=asset("ad-cosmetic.js");
        web=new WebView(this);web.setBackgroundColor(Color.BLACK);web.setFocusable(true);web.setFocusableInTouchMode(true);
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-1,dp(3),Gravity.TOP);root.addView(progress,pp);
        buildError();configure();immersive();
        web.loadUrl(WebPolicy.HOME);web.requestFocus();
        // Load cached rules asynchronously, then update without blocking first render.
        handler.postDelayed(()->{if(!closed)filters.refresh(false);},1200);
    }
    private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private String asset(String name){try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){
        byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");
    }catch(IOException e){return "";}}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)immersive();}
    private void buildError(){
        errorPanel=new LinearLayout(this);errorPanel.setOrientation(LinearLayout.VERTICAL);errorPanel.setGravity(Gravity.CENTER);errorPanel.setPadding(dp(32),dp(24),dp(32),dp(24));errorPanel.setBackgroundColor(Color.rgb(9,13,22));errorPanel.setVisibility(View.GONE);
        TextView title=new TextView(this);title.setText("Não foi possível conectar");title.setTextSize(28);title.setTextColor(Color.WHITE);title.setGravity(Gravity.CENTER);errorPanel.addView(title);
        errorText=new TextView(this);errorText.setTextColor(0xffc1d1e0);errorText.setTextSize(16);errorText.setGravity(Gravity.CENTER);errorText.setPadding(0,dp(10),0,dp(20));errorPanel.addView(errorText);
        Button retry=new Button(this);retry.setText("Tentar novamente");retry.setOnClickListener(v->{errorPanel.setVisibility(View.GONE);web.loadUrl(lastSafe);web.requestFocus();});errorPanel.addView(retry);
        Button home=new Button(this);home.setText("Voltar ao início");home.setOnClickListener(v->{errorPanel.setVisibility(View.GONE);web.loadUrl(WebPolicy.HOME);web.requestFocus();});errorPanel.addView(home);
        root.addView(errorPanel,new FrameLayout.LayoutParams(-1,-1));errorPanel.setTag(retry);
    }
    private void showError(String reason){if(closed)return;loading=false;progress.setVisibility(View.GONE);errorText.setText(reason);errorPanel.setVisibility(View.VISIBLE);((View)errorPanel.getTag()).requestFocus();}
    private WebResourceResponse reject(){blocked.incrementAndGet();return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));}
    private WebResourceResponse inspect(WebResourceRequest request){
        String url=request.getUrl().toString();
        if(request.isForMainFrame()){
            if(!WebPolicy.firstParty(url)&&!(authAllowed&&WebPolicy.googleLogin(url)))return reject();
            return Protection.blockResource(url)?reject():null;
        }
        if(url.startsWith("data:")||MediaRequestPolicy.safeEmbeddedInternal(url))return null;
        CommunityIndex.Match match=filters==null?CommunityIndex.Match.NONE:filters.matchHost(Protection.host(url));
        return WebPolicy.shouldBlock(url,request.getMethod(),request.getRequestHeaders(),match)?reject():null;
    }
    private boolean navigation(String dest,boolean gesture){
        if(Protection.blockResource(dest))return true;
        if(WebPolicy.firstParty(dest)){authAllowed=false;return false;}
        if(WebPolicy.googleLogin(dest)&&(gesture||authAllowed)){authAllowed=true;return false;}
        // No automatic exits, external app launches, market links or betting redirects.
        return true;
    }
    @SuppressWarnings("deprecation") private void configure(){
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(100);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setSupportZoom(false);s.setDisplayZoomControls(false);
        // Keep actual WebView version and Android in UA, remove only the Mobile form-factor token.
        s.setUserAgentString(s.getUserAgentString().replace(" Mobile",""));
        if(Build.VERSION.SDK_INT>=23)s.setOffscreenPreRaster(false);
        if(Build.VERSION.SDK_INT>=26){s.setSafeBrowsingEnabled(true);web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);}
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        Set<String> origins=new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube"));
        if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
            try{WebViewCompat.addDocumentStartJavaScript(web,navJs+"\n"+adJs,origins);early=true;}catch(RuntimeException ignored){}
        }
        if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
            try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat(){
                @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){return inspect(r);}
            });}catch(RuntimeException ignored){}
        }
        web.setDownloadListener((u,a,c,m,n)->Toast.makeText(this,"Downloads desativados neste app",Toast.LENGTH_SHORT).show());
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
                String u=req.getUrl().toString();
                if(req.isForMainFrame())return navigation(u,req.hasGesture());
                return Protection.blockResource(u)||(!Protection.isHttps(u)&&!MediaRequestPolicy.safeEmbeddedInternal(u));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return navigation(url,false);}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return inspect(r);}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,String u){
                if(u.startsWith("data:")||MediaRequestPolicy.safeEmbeddedInternal(u))return null;
                CommunityIndex.Match match=filters==null?CommunityIndex.Match.NONE:filters.matchHost(Protection.host(u));
                return WebPolicy.shouldBlock(u,"GET",Collections.emptyMap(),match)?reject():null;
            }
            @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap f){
                if(!WebPolicy.firstParty(u)&&!(authAllowed&&WebPolicy.googleLogin(u))){v.stopLoading();return;}
                if(WebPolicy.firstParty(u))lastSafe=u;
                loading=true;progress.setVisibility(View.VISIBLE);progress.setProgress(0);errorPanel.setVisibility(View.GONE);
                handler.removeCallbacks(finishLoading);handler.postDelayed(finishLoading,30000);
            }
            @Override public void onPageFinished(WebView v,String u){
                if(closed)return;loading=false;progress.setVisibility(View.GONE);handler.removeCallbacks(finishLoading);
                if(WebPolicy.firstParty(u)){if(!early)v.evaluateJavascript(navJs+"\n"+adJs,null);if(errorPanel.getVisibility()!=View.VISIBLE)v.requestFocus();}
                scan();maybeClean();
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame())showError("Confira a internet do Fire Stick e tente novamente.");
            }
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){
                if(r.isForMainFrame()&&e.getStatusCode()>=500)showError("O servidor respondeu com erro "+e.getStatusCode()+".");
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
                // Recover safely rather than leaving a black screen after renderer memory pressure.
                if(Build.VERSION.SDK_INT>=26){handler.post(()->{if(!closed&&web==v){root.removeView(v);v.destroy();web=null;recreate();}});return true;}return false;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int p){if(loading){progress.setProgress(p);if(p>=100)progress.setVisibility(View.GONE);}}
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message result){blocked.incrementAndGet();return false;}
            @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback cb){cb.invoke(origin,false,false);}
            @Override public void onShowCustomView(View view,CustomViewCallback callback){
                if(custom!=null){callback.onCustomViewHidden();return;}
                stopPointer();custom=view;customCallback=callback;fullScreen=new FrameLayout(MainActivity.this);fullScreen.setBackgroundColor(Color.BLACK);
                fullScreen.addView(view,new FrameLayout.LayoutParams(-1,-1));root.addView(fullScreen,new FrameLayout.LayoutParams(-1,-1));
                web.setVisibility(View.INVISIBLE);fullScreen.setFocusableInTouchMode(true);view.requestFocus();immersive();
            }
            @Override public void onHideCustomView(){exitFull();}
        });
    }
    private void exitFull(){
        if(custom==null)return;
        stopPointer();
        if(fullScreen!=null){fullScreen.removeAllViews();root.removeView(fullScreen);}
        WebChromeClient.CustomViewCallback cb=customCallback;custom=null;customCallback=null;fullScreen=null;
        web.setVisibility(View.VISIBLE);web.requestFocus();immersive();if(cb!=null)cb.onCustomViewHidden();maybeClean();
    }
    private View pointer;
    private int px,py;
    private void stopPointer(){
        if(pointer!=null){root.removeView(pointer);pointer=null;}
    }
    private void togglePointer(){
        if(pointer!=null){stopPointer();return;}
        pointer=new View(this);
        android.graphics.drawable.GradientDrawable dot=new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(0xff50e7ff);dot.setStroke(3,Color.BLACK);pointer.setBackground(dot);
        pointer.setClickable(false);pointer.setFocusable(false);
        root.addView(pointer,new FrameLayout.LayoutParams(20,20));
        px=root.getWidth()/2;py=root.getHeight()/2;movePointer(0,0);
        Toast.makeText(this,"Setas movem • OK clica • Voltar desliga o ponteiro",Toast.LENGTH_SHORT).show();
    }
    private void movePointer(int dx,int dy){
        px=Math.max(1,Math.min(root.getWidth()-2,px+dx));
        py=Math.max(1,Math.min(root.getHeight()-2,py+dy));
        pointer.setX(px-10);pointer.setY(py-10);
        View target=custom!=null?fullScreen:web;
        long now=SystemClock.uptimeMillis();
        MotionEvent hover=MotionEvent.obtain(now,now,MotionEvent.ACTION_HOVER_MOVE,px,py,0);
        hover.setSource(android.view.InputDevice.SOURCE_MOUSE);
        target.dispatchGenericMotionEvent(hover);hover.recycle();
    }
    private boolean pointerKey(KeyEvent e){
        int k=e.getKeyCode();
        boolean left=k==KeyEvent.KEYCODE_DPAD_LEFT,right=k==KeyEvent.KEYCODE_DPAD_RIGHT,
            up=k==KeyEvent.KEYCODE_DPAD_UP,down=k==KeyEvent.KEYCODE_DPAD_DOWN;
        boolean click=k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER;
        if(!left&&!right&&!up&&!down&&!click)return false;
        if(e.getAction()!=KeyEvent.ACTION_DOWN)return true;
        if(click){
            if(e.getRepeatCount()!=0)return true;
            View target=custom!=null?fullScreen:web;
            long now=SystemClock.uptimeMillis();
            for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                MotionEvent tap=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,px,py,0);
                tap.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                target.dispatchTouchEvent(tap);tap.recycle();
            }
        }else{
            int step=e.getRepeatCount()>8?Math.max(24,root.getWidth()/38):Math.max(6,root.getWidth()/160);
            movePointer(left?-step:right?step:0,up?-step:down?step:0);
        }
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(web==null)return super.dispatchKeyEvent(e);
        int key=e.getKeyCode();
        if(key==KeyEvent.KEYCODE_MENU){
            if(e.getAction()==KeyEvent.ACTION_UP){
                if(pointer!=null)stopPointer();else showTools();
            }
            return true;
        }
        if(pointer!=null&&pointerKey(e))return true;
        if(custom==null&&web.hasFocus()&&errorPanel.getVisibility()!=View.VISIBLE){
            if(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE&&e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                web.evaluateJavascript("window.__webtvPlayPause&&window.__webtvPlayPause()",null);return true;
            }
            if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER){
                KeyEvent enter=new KeyEvent(e.getDownTime(),e.getEventTime(),e.getAction(),KeyEvent.KEYCODE_ENTER,e.getRepeatCount(),e.getMetaState(),e.getDeviceId(),e.getScanCode(),e.getFlags(),android.view.InputDevice.SOURCE_KEYBOARD);
                return super.dispatchKeyEvent(enter);
            }
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onBackPressed(){
        if(pointer!=null){stopPointer();return;}
        if(custom!=null){exitFull();return;}
        if(errorPanel.getVisibility()==View.VISIBLE){errorPanel.setVisibility(View.GONE);goHome();return;}
        if(backBusy)return;
        View focus=getCurrentFocus();if(focus!=null&&focus!=web){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(),0);}
        backBusy=true;
        web.evaluateJavascript("typeof window.__webtvBack==='function'&&window.__webtvBack()",value->{
            backBusy=false;if(closed||"true".equals(value))return;
            if(web.canGoBack()){web.goBack();return;}
            if(!WebPolicy.HOME.equals(web.getUrl())){goHome();return;}
            new AlertDialog.Builder(this).setTitle("Sair do SeeYou Web?").setPositiveButton("Sair",(d,w)->finish()).setNegativeButton("Continuar",null).show();
        });
    }
    private void goHome(){authAllowed=false;web.loadUrl(WebPolicy.HOME);web.requestFocus();}
    private void showTools(){
        String measured=total<0?"Medindo…":String.format(new Locale("pt","BR"),"%.1f MB de 70 MB%s",total/(1024f*1024f),estimated?" (estimativa)":"");
        LinearLayout controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        Button cursor=new Button(this),screen=new Button(this);
        cursor.setText("Ponteiro");screen.setText("Tela cheia");
        controls.addView(cursor,new LinearLayout.LayoutParams(0,-2,1));
        controls.addView(screen,new LinearLayout.LayoutParams(0,-2,1));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("SeeYou Web • controles").setView(controls)
            .setMessage("Armazenamento: "+measured+"\nPublicidade e redirecionamentos bloqueados: "+blocked.get()+"\n\n"+filters.status()+"\n\nLimpeza automática apenas do cache; sessões e preferências preservadas.")
            .setPositiveButton("Limpar cache",(d,w)->{cleanupPending=true;maybeClean();Toast.makeText(this,"Limpeza no próximo momento sem reprodução",Toast.LENGTH_SHORT).show();})
            .setNeutralButton("Atualizar filtros",(d,w)->filters.refresh(true)).setNegativeButton("Atualizações",(d,w)->tv.updates.Updates.central(this)).create();
        cursor.setOnClickListener(v->{dialog.dismiss();togglePointer();});
        screen.setOnClickListener(v->{
            dialog.dismiss();
            if(custom!=null){exitFull();return;}
            web.evaluateJavascript("window.__webtvScreen && window.__webtvScreen()",result->{
                if(!"true".equals(result))Toast.makeText(this,"Abra um vídeo primeiro",Toast.LENGTH_SHORT).show();
            });
        });
        dialog.show();cursor.requestFocus();
    }
    private void scan(){
        if(closed||scanning)return;scanning=true;storageWorker.execute(()->{
            StorageSupervisor.Snapshot s=StorageSupervisor.measure(getApplicationContext());
            handler.post(()->{
                scanning=false;if(closed)return;total=s.totalBytes;cache=s.cacheBytes;estimated=s.estimated;
                boolean before=pressure;pressure=StoragePolicy.cachePressure(total,pressure);
                if(before&&!pressure&&web!=null)web.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);
                cleanupPending=cleanupPending||StoragePolicy.shouldClean(total,lastClean,SystemClock.elapsedRealtime());maybeClean();
            });
        });
    }
    private void maybeClean(){
        if(closed||!cleanupPending||loading||custom!=null||checkingMedia||web==null)return;
        if(!started){clean();return;}
        checkingMedia=true;
        web.evaluateJavascript("typeof window.__webtvMediaPlaying==='function'?window.__webtvMediaPlaying():true",v->{
            checkingMedia=false;if(closed||custom!=null||loading)return;
            if("false".equals(v)){clean();if(filters!=null)filters.refresh(false);}
        });
    }
    private void clean(){
        if(closed||!cleanupPending||custom!=null)return;
        cleanupPending=false;lastClean=SystemClock.elapsedRealtime();
        web.clearCache(true); // Never clear cookies, WebStorage, login databases, history or preferences.
        storageWorker.execute(()->StorageSupervisor.clearOwnedTemp(getApplicationContext()));
        // Prevent persistent disk-cache growth only under pressure; keep normal cache otherwise.
        web.getSettings().setCacheMode(pressure?WebSettings.LOAD_NO_CACHE:WebSettings.LOAD_DEFAULT);
        handler.postDelayed(()->{if(!closed)scan();},3000);
    }
    @Override protected void onStart(){super.onStart();started=true;handler.removeCallbacks(storageTick);handler.post(storageTick);}
    @Override protected void onResume(){super.onResume();if(web!=null){web.onResume();if(!pressure)web.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);}immersive();handler.postDelayed(()->{if(!closed&&filters!=null)filters.refresh(false);},1500);}
    @Override protected void onPause(){if(web!=null){web.onPause();CookieManager.getInstance().flush();}super.onPause();}
    @Override protected void onStop(){started=false;handler.removeCallbacks(storageTick);if(custom==null&&cleanupPending&&!loading)clean();super.onStop();}
    @Override protected void onDestroy(){closed=true;handler.removeCallbacksAndMessages(null);if(filters!=null)filters.close();storageWorker.shutdownNow();
        if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(null);}catch(RuntimeException ignored){}}
        if(web!=null){root.removeView(web);web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
