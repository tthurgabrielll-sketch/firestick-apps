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
    private boolean liveOnly,touchDevice,serviceWorkerInstalled;
    private Button mobileMenu;
    private static final String TAG="SeeYouStartup";
    private boolean early,loading=true,closed,scanning,pressure,cleanupPending,checkingMedia,backBusy,started;
    private long errorEpoch=0,menuDown=0;
    private final Runnable releaseBack=()->backBusy=false;
    private volatile boolean authAllowed;
    private long total=-1,cache=-1,lastClean=-1;
    private boolean estimated=true;
    private final Runnable storageTick=new Runnable(){public void run(){if(!started||closed)return;scan();handler.postDelayed(this,25000);}};
    private final Runnable finishLoading=()->{if(!closed&&loading&&web!=null){web.stopLoading();showError("O carregamento demorou demais. Tente novamente.");}};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        liveOnly="br.com.seeyou.aovivo".equals(getPackageName());
        android.content.pm.PackageManager pm=getPackageManager();
        int mode=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK;
        touchDevice=pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)
            && !pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
            && mode!=android.content.res.Configuration.UI_MODE_TYPE_TELEVISION;
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);
        root.addView(progress,new FrameLayout.LayoutParams(-1,dp(3),Gravity.TOP));
        buildError();
        if(touchDevice){
            mobileMenu=new Button(this);mobileMenu.setText("⋮");mobileMenu.setTextSize(22);
            mobileMenu.setContentDescription("Controles e atualizações");
            mobileMenu.setTextColor(Color.WHITE);mobileMenu.setBackgroundColor(0xcc18293a);
            FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.END);
            mp.setMargins(0,dp(6),dp(6),0);root.addView(mobileMenu,mp);
            mobileMenu.setOnClickListener(v->{if(web==null||errorPanel.getVisibility()==View.VISIBLE)tv.updates.Updates.central(this);else showTools();});
        }
        try{tv.updates.Updates.start(this);}catch(RuntimeException|LinkageError ex){android.util.Log.e(TAG,"Updater initialization",ex);}
        immersive();
        startWeb();
    }
    private void startWeb(){
        if(closed||web!=null)return;
        try{
            if(filters==null)filters=new RemoteFilterStore(getApplicationContext());
            navJs=(liveOnly?"window.__seeyouLiveOnly=true;\n":"")
                +(touchDevice?"window.__seeyouTouchDevice=true;\n":"")+asset("tv-navigation.js");
            adJs=asset("ad-cosmetic.js");
            early=false;
            web=new WebView(this);
            web.setBackgroundColor(Color.BLACK);web.setFocusable(true);web.setFocusableInTouchMode(true);
            root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));
            configure();
            navigate(homeUrl());
            // Avoid concurrent WebView initialization, remote filters and storage work on phones.
            handler.postDelayed(()->{if(!closed&&web!=null&&filters!=null)filters.refresh(false);},touchDevice?12000:liveOnly?5000:1200);
            android.util.Log.i(TAG,"WebView initialized; touch="+touchDevice);
        }catch(RuntimeException|LinkageError ex){
            android.util.Log.e(TAG,"WebView initialization failed",ex);
            discardWeb();
            showError("Não foi possível iniciar o Android System WebView. Atualize o WebView ou o Chrome e tente novamente. A Central continua disponível.");
        }
    }
    private void discardWeb(){
        handler.removeCallbacks(finishLoading);
        if(custom!=null){if(fullScreen!=null){fullScreen.removeAllViews();root.removeView(fullScreen);}custom=null;customCallback=null;fullScreen=null;}
        stopPointer();
        if(web!=null){WebView old=web;web=null;root.removeView(old);
            try{old.destroy();}catch(RuntimeException|LinkageError ex){android.util.Log.w(TAG,"WebView cleanup",ex);}}
        early=false;checkingMedia=false;backBusy=false;
        if(mobileMenu!=null)mobileMenu.setVisibility(View.VISIBLE);
    }
    private void retryWeb(boolean home){
        if(home){getPreferences(MODE_PRIVATE).edit().remove("live_url").apply();lastSafe=WebPolicy.HOME;}
        if(web==null)startWeb();else navigate(home?WebPolicy.HOME:lastSafe);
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
        TextView title=new TextView(this);title.setText("Não foi possível abrir a TV");title.setTextSize(28);title.setTextColor(Color.WHITE);title.setGravity(Gravity.CENTER);errorPanel.addView(title);
        errorText=new TextView(this);errorText.setTextColor(0xffc1d1e0);errorText.setTextSize(16);errorText.setGravity(Gravity.CENTER);errorText.setPadding(0,dp(10),0,dp(20));errorPanel.addView(errorText);
        Button retry=new Button(this);retry.setText("Tentar novamente");retry.setFocusableInTouchMode(true);styleRecoveryButton(retry);retry.setId(View.generateViewId());retry.setOnClickListener(v->retryWeb(false));errorPanel.addView(retry);
        Button home=new Button(this);home.setText(liveOnly?"Voltar ao Ao Vivo":"Voltar ao início");home.setFocusableInTouchMode(true);styleRecoveryButton(home);home.setId(View.generateViewId());home.setOnClickListener(v->retryWeb(true));errorPanel.addView(home);
        Button updates=new Button(this);updates.setText("Atualizações");updates.setId(View.generateViewId());updates.setFocusableInTouchMode(true);styleRecoveryButton(updates);updates.setOnClickListener(v->tv.updates.Updates.central(this));errorPanel.addView(updates);
        retry.setNextFocusDownId(home.getId());home.setNextFocusUpId(retry.getId());home.setNextFocusDownId(updates.getId());updates.setNextFocusUpId(home.getId());
        if(touchDevice){errorPanel.setPadding(dp(18),dp(8),dp(18),dp(8));title.setTextSize(20);errorText.setTextSize(14);
            for(Button b:new Button[]{retry,home,updates}){b.setTextSize(14);b.setMinimumHeight(dp(40));b.setPadding(dp(12),dp(4),dp(12),dp(4));}}
        root.addView(errorPanel,new FrameLayout.LayoutParams(-1,-1));errorPanel.setTag(retry);
    }
    private void styleRecoveryButton(Button b){
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        int[][] keys={new int[]{android.R.attr.state_focused},new int[]{android.R.attr.state_pressed},new int[]{}};
        int[] colors={0xff164b76,0xff246899,0xff253244};
        for(int i=0;i<keys.length;i++){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(colors[i]);d.setCornerRadius(dp(6));d.setStroke(dp(i==0?3:1),i==0?0xff7df4ff:0xff4c6177);states.addState(keys[i],d);}
        b.setBackground(states);b.setTextColor(Color.WHITE);b.setTextSize(18);b.setPadding(dp(16),dp(12),dp(16),dp(12));b.setMinimumHeight(dp(54));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));b.setLayoutParams(lp);
    }
    private void restoreWeb(){
        if(web==null)return;errorEpoch++;errorPanel.setVisibility(View.GONE);
        if(custom==null)web.setVisibility(View.VISIBLE);web.setFocusable(true);web.setFocusableInTouchMode(true);web.requestFocus();
    }
    private void navigate(String url){
        if(web==null||closed)return;stopPointer();restoreWeb();loading=true;progress.setVisibility(View.VISIBLE);progress.setProgress(5);
        handler.removeCallbacks(finishLoading);handler.postDelayed(finishLoading,30000);web.loadUrl(url);
    }
    private void showError(String reason){
        if(closed)return;stopPointer();errorEpoch++;loading=false;handler.removeCallbacks(finishLoading);progress.setVisibility(View.GONE);
        if(web!=null){web.clearFocus();web.setFocusable(false);web.setVisibility(View.INVISIBLE);}errorText.setText(reason);errorPanel.setVisibility(View.VISIBLE);
        View retry=(View)errorPanel.getTag();retry.requestFocus();errorPanel.post(()->{if(!closed&&errorPanel.getVisibility()==View.VISIBLE)retry.requestFocus();});
    }
    private void inspectBlank(long epoch){
        if(closed||web==null||custom!=null||loading||errorPanel.getVisibility()==View.VISIBLE||errorEpoch!=epoch)return;
        web.evaluateJavascript("(function(){var b=document.body;if(!b)return true;return !((b.innerText||'').trim().length>2||b.querySelector('video,iframe,img,button,input,a[href],canvas,svg'));})()",v->{
            if(!closed&&web!=null&&!loading&&errorEpoch==epoch&&"true".equals(v))showError("A página não apresentou conteúdo. Tente novamente.");
        });
    }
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
        if(!touchDevice)s.setUserAgentString(s.getUserAgentString().replace(" Mobile",""));
        if(Build.VERSION.SDK_INT>=23)s.setOffscreenPreRaster(false);
        if(Build.VERSION.SDK_INT>=26){try{s.setSafeBrowsingEnabled(true);if(!touchDevice)web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);}catch(RuntimeException|LinkageError ex){android.util.Log.w(TAG,"Optional WebView settings unavailable",ex);}}
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        Set<String> origins=new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube"));
        // Optional Chromium extensions may not be present in every vendor WebView.
        // Touch mode uses the normal onPageFinished injection path.
        try{
            if(!touchDevice&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                WebViewCompat.addDocumentStartJavaScript(web,navJs+"\n"+adJs,origins);early=true;
            }
        }catch(RuntimeException|LinkageError ex){android.util.Log.w(TAG,"Document-start extension unavailable",ex);}
        try{
            if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
                ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat(){
                    @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){return inspect(r);}
                });serviceWorkerInstalled=true;
            }
        }catch(RuntimeException|LinkageError ex){android.util.Log.w(TAG,"Service-worker extension unavailable",ex);}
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
                if(closed||web!=v)return;
                if(!WebPolicy.firstParty(u)&&!(authAllowed&&WebPolicy.googleLogin(u))){v.stopLoading();return;}
                if(WebPolicy.firstParty(u))lastSafe=u;
                rememberLive(u);
                loading=true;progress.setVisibility(View.VISIBLE);progress.setProgress(0);restoreWeb();
                handler.removeCallbacks(finishLoading);handler.postDelayed(finishLoading,30000);
            }
            @Override public void onPageFinished(WebView v,String u){
                if(closed||web!=v)return;rememberLive(u);loading=false;progress.setVisibility(View.GONE);handler.removeCallbacks(finishLoading);
                if(WebPolicy.firstParty(u)&&errorPanel.getVisibility()!=View.VISIBLE){if(!early)v.evaluateJavascript(navJs+"\n"+adJs,null);v.requestFocus();final long epoch=errorEpoch;handler.postDelayed(()->inspectBlank(epoch),10000);}
                scan();maybeClean();
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame())showError("Não foi possível carregar a página. Confira a internet e tente novamente.");
            }
            @Override public void onReceivedError(WebView v,int code,String description,String failingUrl){if(Build.VERSION.SDK_INT<23&&WebPolicy.firstParty(failingUrl))showError("Não foi possível carregar a página. Tente novamente.");}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,android.net.http.SslError error){h.cancel();if(error.getUrl()!=null&&(error.getUrl().equals(v.getUrl())||error.getUrl().equals(lastSafe)))showError("Não foi possível verificar a conexão segura. Tente novamente.");}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){
                if(r.isForMainFrame()&&e.getStatusCode()>=400)showError("O servidor respondeu com erro "+e.getStatusCode()+".");
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
                // Recover safely rather than leaving a black screen after renderer memory pressure.
                if(Build.VERSION.SDK_INT>=26){
                    // The dead view must be detached immediately, before returning true.
                    if(web==v){android.util.Log.e(TAG,"Renderer gone; crashed="+d.didCrash());discardWeb();
                        showError("O componente de reprodução foi encerrado. Tente novamente ou verifique o Android System WebView.");}
                    return true;
                }return false;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int p){if(loading){progress.setProgress(p);if(p>=100)progress.setProgress(100);}}
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message result){blocked.incrementAndGet();return false;}
            @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback cb){cb.invoke(origin,false,false);}
            @Override public void onShowCustomView(View view,CustomViewCallback callback){
                if(custom!=null){callback.onCustomViewHidden();return;}
                stopPointer();custom=view;customCallback=callback;fullScreen=new FrameLayout(MainActivity.this);fullScreen.setBackgroundColor(Color.BLACK);
                fullScreen.addView(view,new FrameLayout.LayoutParams(-1,-1));root.addView(fullScreen,new FrameLayout.LayoutParams(-1,-1));
                web.setVisibility(View.INVISIBLE);if(mobileMenu!=null)mobileMenu.setVisibility(View.GONE);fullScreen.setFocusableInTouchMode(true);view.requestFocus();immersive();
            }
            @Override public void onHideCustomView(){exitFull();}
        });
    }
    private void exitFull(){
        if(custom==null)return;
        stopPointer();
        if(fullScreen!=null){fullScreen.removeAllViews();root.removeView(fullScreen);}
        WebChromeClient.CustomViewCallback cb=customCallback;custom=null;customCallback=null;fullScreen=null;
        if(web!=null){web.setVisibility(View.VISIBLE);web.requestFocus();}if(mobileMenu!=null)mobileMenu.setVisibility(View.VISIBLE);immersive();if(cb!=null)cb.onCustomViewHidden();maybeClean();
    }
    private View pointer;
    private int px,py;
    private boolean pointerScrollBusy=false;
    private long pointerScrollAt=0;
    private void stopPointer(){
        if(pointer!=null){root.removeView(pointer);pointer=null;}
        pointerScrollBusy=false;pointerScrollAt=0;
    }
    private void togglePointer(){
        if(pointer!=null){stopPointer();return;}
        if(errorPanel.getVisibility()==View.VISIBLE){Toast.makeText(this,"Use as setas para escolher uma opção",Toast.LENGTH_SHORT).show();return;}
        pointer=new View(this);
        android.graphics.drawable.GradientDrawable dot=new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(0xff50e7ff);dot.setStroke(3,Color.BLACK);pointer.setBackground(dot);
        pointer.setClickable(false);pointer.setFocusable(false);
        int diameter=dp(22);root.addView(pointer,new FrameLayout.LayoutParams(diameter,diameter));
        px=root.getWidth()/2;py=root.getHeight()/2;movePointer(0,0);
        Toast.makeText(this,"Setas movem • OK clica • Voltar desliga o ponteiro",Toast.LENGTH_SHORT).show();
    }
    private void movePointer(int dx,int dy){
        px=Math.max(1,Math.min(root.getWidth()-2,px+dx));
        py=Math.max(1,Math.min(root.getHeight()-2,py+dy));
        pointer.setX(px-pointer.getLayoutParams().width/2f);pointer.setY(py-pointer.getLayoutParams().height/2f);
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
            int rep=e.getRepeatCount();int step=Math.min(Math.max(16,root.getWidth()/22),Math.max(12,root.getWidth()/85)+rep*3);
            boolean edge=(up&&py<=step+2)||(down&&py>=root.getHeight()-step-3);
            movePointer(left?-step:right?step:0,up?-step:down?step:0);
            // Let the web layer scroll the actual panel under the pointer, not only the screen edge.
            long now=SystemClock.uptimeMillis();
            if((up||down)&&rep>0&&custom==null&&web!=null&&!pointerScrollBusy&&now-pointerScrollAt>=65){
                double x=px/(double)Math.max(1,root.getWidth()),y=py/(double)Math.max(1,root.getHeight());
                // Limit bridge traffic and accelerate long holds. No backlog of scroll events.
                pointerScrollBusy=true;pointerScrollAt=now;int speed=rep>18?3:rep>7?2:1;
                web.evaluateJavascript("window.__webtvPointerScroll&&window.__webtvPointerScroll("+x+","+y+","+(down?1:-1)+","+edge+","+speed+")",ignored->pointerScrollBusy=false);
            }

        }
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(web==null)return super.dispatchKeyEvent(e);
        int key=e.getKeyCode();
        if(key==KeyEvent.KEYCODE_MENU){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)menuDown=e.getEventTime();
            if(e.getAction()==KeyEvent.ACTION_UP){
                boolean longPress=menuDown>0&&e.getEventTime()-menuDown>=650;menuDown=0;
                if(pointer!=null)stopPointer();
                else if(longPress&&errorPanel.getVisibility()!=View.VISIBLE)toggleFullscreen();
                else showTools();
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
        if(web==null||errorPanel.getVisibility()==View.VISIBLE){confirmExit();return;}
        if(backBusy)return;
        View focus=getCurrentFocus();if(focus!=null&&focus!=web){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(),0);}
        backBusy=true;handler.removeCallbacks(releaseBack);handler.postDelayed(releaseBack,1800);
        web.evaluateJavascript("typeof window.__webtvBack==='function'&&window.__webtvBack()",value->{
            handler.removeCallbacks(releaseBack);backBusy=false;if(closed||web==null||"true".equals(value))return;
            if(liveOnly){confirmExit();return;}
            if(web.canGoBack()){web.goBack();return;}
            if(!WebPolicy.HOME.equals(web.getUrl())){goHome();return;}
            confirmExit();
        });
    }
    private void confirmExit(){AlertDialog d=new AlertDialog.Builder(this).setTitle(liveOnly?"Sair do SeeYou Ao Vivo?":"Sair do SeeYou?").setPositiveButton("Sair",(v,w)->finish()).setNegativeButton("Continuar",null).create();d.show();d.getButton(AlertDialog.BUTTON_NEGATIVE).setFocusableInTouchMode(true);d.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();}
    private void toggleFullscreen(){if(web==null||closed)return;if(custom!=null){exitFull();return;}web.evaluateJavascript("window.__webtvScreen && window.__webtvScreen()",value->{if(!closed&&!"true".equals(value))Toast.makeText(this,"Abra um vídeo primeiro",Toast.LENGTH_SHORT).show();});}
    private String homeUrl(){String url=liveOnly?getPreferences(MODE_PRIVATE).getString("live_url",""):"";return WebPolicy.livePage(url)?url:WebPolicy.HOME;}
    private void rememberLive(String url){if(liveOnly&&WebPolicy.livePage(url))getPreferences(MODE_PRIVATE).edit().putString("live_url",url).apply();}
    private void goHome(){authAllowed=false;if(liveOnly&&errorPanel.getVisibility()==View.VISIBLE){getPreferences(MODE_PRIVATE).edit().remove("live_url").apply();navigate(WebPolicy.HOME);}else navigate(homeUrl());}
    private void showTools(){
        String measured=total<0?"Medindo…":String.format(new Locale("pt","BR"),"%.1f MB de 70 MB%s",total/(1024f*1024f),estimated?" (estimativa)":"");
        LinearLayout controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        Button cursor=new Button(this),screen=new Button(this);
        cursor.setText("Ponteiro");screen.setText("Tela cheia");
        controls.addView(cursor,new LinearLayout.LayoutParams(0,-2,1));
        controls.addView(screen,new LinearLayout.LayoutParams(0,-2,1));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(liveOnly?"SeeYou Ao Vivo • controles":"SeeYou • controles").setView(controls)
            .setMessage("Armazenamento: "+measured+"\nPublicidade e redirecionamentos bloqueados: "+blocked.get()+"\n\n"+filters.status()+"\n\nLimpeza automática apenas do cache; sessões e preferências preservadas.")
            .setPositiveButton("Limpar cache",(d,w)->{cleanupPending=true;maybeClean();Toast.makeText(this,"Limpeza no próximo momento sem reprodução",Toast.LENGTH_SHORT).show();})
            .setNeutralButton("Atualizar filtros",(d,w)->filters.refresh(true)).setNegativeButton("Atualizações",(d,w)->tv.updates.Updates.central(this)).create();
        cursor.setOnClickListener(v->{dialog.dismiss();togglePointer();});
        screen.setOnClickListener(v->{
            dialog.dismiss();toggleFullscreen();
        });
        dialog.show();cursor.requestFocus();
    }
    private void scan(){
        if(closed||scanning||web==null)return;scanning=true;storageWorker.execute(()->{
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
        if(!started||errorPanel.getVisibility()==View.VISIBLE){clean();return;}
        checkingMedia=true;
        web.evaluateJavascript("typeof window.__webtvMediaPlaying==='function'?window.__webtvMediaPlaying():true",v->{
            checkingMedia=false;if(closed||custom!=null||loading)return;
            if("false".equals(v)){clean();if(filters!=null)filters.refresh(false);}
        });
    }
    private void clean(){
        if(closed||!cleanupPending||custom!=null||web==null)return;
        cleanupPending=false;lastClean=SystemClock.elapsedRealtime();
        web.clearCache(true); // Never clear cookies, WebStorage, login databases, history or preferences.
        storageWorker.execute(()->StorageSupervisor.clearOwnedTemp(getApplicationContext()));
        // Prevent persistent disk-cache growth only under pressure; keep normal cache otherwise.
        web.getSettings().setCacheMode(pressure?WebSettings.LOAD_NO_CACHE:WebSettings.LOAD_DEFAULT);
        handler.postDelayed(()->{if(!closed)scan();},3000);
    }
    @Override protected void onStart(){super.onStart();started=true;handler.removeCallbacks(storageTick);handler.post(storageTick);}
    @Override protected void onResume(){super.onResume();if(web!=null){try{web.onResume();if(!pressure)web.getSettings().setCacheMode(WebSettings.LOAD_DEFAULT);}catch(RuntimeException|LinkageError ex){android.util.Log.e(TAG,"WebView resume",ex);discardWeb();showError("Não foi possível retomar a reprodução. Tente novamente.");}}immersive();handler.postDelayed(()->{if(!closed&&web!=null&&filters!=null)filters.refresh(false);},touchDevice?15000:1500);}
    @Override protected void onPause(){if(web!=null){try{web.onPause();CookieManager.getInstance().flush();}catch(RuntimeException|LinkageError ex){android.util.Log.w(TAG,"WebView pause",ex);}}super.onPause();}
    @Override protected void onStop(){if(web!=null)rememberLive(web.getUrl());started=false;handler.removeCallbacks(storageTick);if(custom==null&&cleanupPending&&!loading)clean();super.onStop();}
    @Override protected void onDestroy(){closed=true;handler.removeCallbacksAndMessages(null);if(filters!=null)filters.close();storageWorker.shutdownNow();
        if(serviceWorkerInstalled){try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(null);}catch(RuntimeException|LinkageError ignored){}}
        discardWeb();super.onDestroy();}
}
