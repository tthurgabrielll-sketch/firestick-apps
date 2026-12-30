package com.firetv.tv;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.http.SslError;
import android.os.*;
import android.speech.RecognizerIntent;
import android.widget.EditText;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import androidx.webkit.*;
import com.firetv.common.*;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;

public class MainActivity extends Activity {
 private static final String HOME="https://seeyou.tube/";
 private final AtomicInteger blocked=new AtomicInteger();
 private FrameLayout panel;private WebView web;private View full;private LinearLayout errorPanel;
 private WebChromeClient.CustomViewCallback fullCallback;
 private boolean tv,early=false,remoteBusy=false,loading=false,menuLong=false,selectBusy=false,pendingOk=false;
 private boolean backBusy=false;private long lastOk=0;private String failedUrl=HOME;
 private volatile String current=HOME;
 private String shields="",navigation="",compat="";private boolean compatEarly=false;
 private ScriptHandler shieldHandler,navHandler,compatHandler;
 private int pageGeneration=0,moveToken=0,queuedKey=0;private String queuedDirection=null,pendingVoice="";private boolean pendingTune=false;private int voiceGeneration=0;private String pendingSelection="";private long selectionDeadline=0;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private boolean local(String u){return u!=null&&u.startsWith("https://")&&Shields.suffix(Shields.host(u),"seeyou.tube");}
 private void say(String s){Ui.toast(this,s);}
 private String asset(String name){try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}catch(IOException e){return "";}}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  UiModeManager m=(UiModeManager)getSystemService(UI_MODE_SERVICE);
  tv=(m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
  if(tv){setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);Ui.setup(this);}else{getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
  panel=new FrameLayout(this);panel.setBackgroundColor(0xff101722);setContentView(panel);
  web=new WebView(this);web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);
  panel.addView(web,new FrameLayout.LayoutParams(-1,-1));
  shields=asset("shields.js");navigation=asset("navigation.js");compat=asset("compat.js");configure();
  // Keep the WebView cache warm; do not clear it while a page is loading or playing.
  if(b==null||web.restoreState(b)==null)web.loadUrl(HOME);
  web.requestFocus();if(b==null){if(!handleCentral(getIntent()))handleVoice(VoiceRouter.incoming(getIntent(),VoiceCommand.App.TV));}else{pendingVoice=b.getString("voiceQuery","");pendingTune=b.getBoolean("voiceTune",false);}
 }
 private void installRemote(WebView v){if(!compatEarly&&!compat.isEmpty())v.evaluateJavascript(compat,null);if(!early&&!shields.isEmpty())v.evaluateJavascript(shields,null);if(tv&&!navigation.isEmpty())v.evaluateJavascript(navigation,null);}
 private WebResourceResponse empty(){return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
 private void configure(){
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(100);s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);if(Build.VERSION.SDK_INT>=26){s.setSafeBrowsingEnabled(true);web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);s.setOffscreenPreRaster(false);}
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  HashSet<String> origins=new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube"));
  if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
    try{if(!compat.isEmpty()){compatHandler=WebViewCompat.addDocumentStartJavaScript(web,compat,origins);compatEarly=true;}if(!shields.isEmpty())shieldHandler=WebViewCompat.addDocumentStartJavaScript(web,shields,origins);
        if(tv&&!navigation.isEmpty())navHandler=WebViewCompat.addDocumentStartJavaScript(web,navigation,origins);
        early=true;
    }catch(RuntimeException ignored){}
  }
  if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
    try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return null;}});}catch(RuntimeException ignored){}
  }
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return compatEarly?null:compatBootstrap(r);}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String u=r.getUrl().toString();
    if(!r.isForMainFrame())return Shields.block(u)||(!Shields.allowed(u)&&!u.startsWith("blob:")&&!u.startsWith("about:"));
    if(!Shields.allowed(u)||!u.startsWith("https://")||Shields.block(u)){blocked.incrementAndGet();return true;}
    if(local(u)||Shields.auth(u)||Shields.sameSite(current,u))return false;
    if(r.hasGesture())new AlertDialog.Builder(MainActivity.this).setTitle("Abrir link externo?").setMessage(Shields.host(u)).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(a,b)->v.loadUrl(u)).show();
    else blocked.incrementAndGet();return true;
   }
   @Override public void onPageStarted(WebView v,String u,Bitmap b){current=u;pageGeneration++;moveToken++;backBusy=false;remoteBusy=false;selectBusy=false;pendingOk=false;queuedDirection=null;loading=true;hideError();if(!compatEarly&&local(u)&&!compat.isEmpty())v.evaluateJavascript(compat,null);}
   @Override public void onPageCommitVisible(WebView v,String u){if(local(u)){installRemote(v);}}
   @Override public void onPageFinished(WebView v,String u){if(!local(u)&&!local(v.getUrl()))return;loading=false;if(local(u)||local(v.getUrl())){installRemote(v);if(!pendingVoice.isEmpty())searchPage(0);else if(!pendingSelection.isEmpty()&&SystemClock.elapsedRealtime()<selectionDeadline){final String q=pendingSelection;final int gen=pageGeneration,token=voiceGeneration;handler.postDelayed(()->tuneResult(q,gen,token,0),350);}}}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();say("Conexão insegura bloqueada");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){loading=false;showError(r.getUrl().toString(),"Não foi possível conectar ao SeeYou.");}}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame()&&e.getStatusCode()>=500){loading=false;showError(r.getUrl().toString(),"O servidor do SeeYou não respondeu.");}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(Build.VERSION.SDK_INT>=26){String retry=local(current)?current:HOME;hideFull();panel.removeView(v);shieldHandler=null;navHandler=null;compatHandler=null;compatEarly=false;v.destroy();web=new WebView(MainActivity.this);web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);panel.addView(web,0,new FrameLayout.LayoutParams(-1,-1));early=false;configure();showError(retry,"A página foi interrompida. Tente continuar.");return true;}return false;}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView w,boolean d,boolean g,Message m){blocked.incrementAndGet();return false;}
   @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
   @Override public void onShowCustomView(View v,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=v;fullCallback=cb;panel.addView(v,new FrameLayout.LayoutParams(-1,-1));web.setVisibility(View.INVISIBLE);v.requestFocus();}
   @Override public void onHideCustomView(){hideFull();}
  });
  web.setDownloadListener((u,a,c,m,l)->say("Downloads automáticos bloqueados"));
 }
 private void hideError(){if(errorPanel!=null){panel.removeView(errorPanel);errorPanel=null;if(web!=null)web.requestFocus();}}
 private void showError(String u,String message){
  failedUrl=local(u)?u:HOME;hideError();remoteBusy=false;selectBusy=false;pendingOk=false;
  errorPanel=new LinearLayout(this);errorPanel.setOrientation(LinearLayout.VERTICAL);errorPanel.setGravity(Gravity.CENTER);errorPanel.setBackgroundColor(0xff101722);errorPanel.setPadding(40,40,40,40);
  TextView text=new TextView(this);text.setText(message);text.setTextColor(Color.WHITE);text.setTextSize(23);text.setGravity(Gravity.CENTER);errorPanel.addView(text);
  Button retry=new Button(this);retry.setText("Tentar novamente");retry.setOnClickListener(v->{hideError();if(web!=null)web.loadUrl(failedUrl);});errorPanel.addView(retry);
  Button home=new Button(this);home.setText("Início");home.setOnClickListener(v->{hideError();if(web!=null)web.loadUrl(HOME);});errorPanel.addView(home);
  panel.addView(errorPanel,new FrameLayout.LayoutParams(-1,-1));retry.requestFocus();
 }
 // Old WebViews cannot always inject at document start. In that case only, prepend
 // the standards-compatible UUID shim to the site's public same-origin Vite bootstrap.
 // Never intercept HTML, authentication, API, audio/video, or arbitrary third-party resources.
 private WebResourceResponse compatBootstrap(WebResourceRequest r){
  android.net.Uri uri=r.getUrl();
  if(compat.isEmpty()||r.isForMainFrame()||!"GET".equals(r.getMethod())||
     !"https".equalsIgnoreCase(uri.getScheme())||!"seeyou.tube".equalsIgnoreCase(uri.getHost())||
     uri.getPort()!=-1||uri.getQuery()!=null||uri.getPath()==null||
     !uri.getPath().matches("/assets/index-[A-Za-z0-9_-]+\\.js"))return null;
  HttpsURLConnection connection=null;
  try{
   connection=(HttpsURLConnection)new URL(uri.toString()).openConnection();
   connection.setConnectTimeout(8000);connection.setReadTimeout(12000);
   connection.setInstanceFollowRedirects(false);
   connection.setRequestProperty("Accept","application/javascript, text/javascript, */*;q=0.5");
   connection.setRequestProperty("Accept-Encoding","identity");
   String agent=r.getRequestHeaders().get("User-Agent");
   if(agent!=null)connection.setRequestProperty("User-Agent",agent);
   // This static asset is publicly served. Do not forward cookies, authorization or other credentials.
   int code=connection.getResponseCode();String mime=connection.getContentType();
   if(code!=200||mime==null||!mime.toLowerCase(Locale.ROOT).contains("javascript")||
      connection.getContentLengthLong()>16L*1024*1024){connection.disconnect();return null;}
   final HttpsURLConnection owned=connection;
   InputStream source=new FilterInputStream(connection.getInputStream()){
    @Override public void close() throws IOException{try{super.close();}finally{owned.disconnect();}}
   };
   InputStream prefix=new ByteArrayInputStream((compat+"\n;\n").getBytes(StandardCharsets.UTF_8));
   android.util.Log.i("SeeYouCompat","Applied UUID compatibility to public bootstrap");
   return new WebResourceResponse("application/javascript","UTF-8",200,"OK",
       Collections.singletonMap("Cache-Control","no-store"),new SequenceInputStream(prefix,source));
  }catch(IOException|RuntimeException e){
   if(connection!=null)connection.disconnect();
   android.util.Log.w("SeeYouCompat","Could not apply bootstrap compatibility; using original WebView request");
   return null;
  }
 }
 private boolean keyboardVisible(){
  if(Build.VERSION.SDK_INT>=30){WindowInsets in=getWindow().getDecorView().getRootWindowInsets();if(in!=null&&in.isVisible(WindowInsets.Type.ime()))return true;}
  Rect r=new Rect();getWindow().getDecorView().getWindowVisibleDisplayFrame(r);android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(dm);return dm.heightPixels-r.height()>Ui.dp(this,150);
 }
 private void hideFull(){if(full==null)return;panel.removeView(full);full=null;if(fullCallback!=null){fullCallback.onCustomViewHidden();fullCallback=null;}if(web!=null){web.setVisibility(View.VISIBLE);web.requestFocus();}}
 private void navigateBack(){
  if(web.canGoBack()){web.goBack();return;}
  if(!HOME.equals(current)){web.loadUrl(HOME);return;}
  say("Você está no início. Use o botão Casa para sair.");
 }
 private void back(){
  if(full!=null){hideFull();return;}if(web==null||backBusy)return;
  if(errorPanel!=null){hideError();web.loadUrl(HOME);return;}
  backBusy=true;final int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.back() : false",r->{
   backBusy=false;if(web==null||gen!=pageGeneration)return;
   if(!"true".equals(r))navigateBack();
  });
  handler.postDelayed(()->{if(gen==pageGeneration)backBusy=false;},700);
 }
 private void nativeKey(int k){if(web==null)return;long t=SystemClock.uptimeMillis();web.dispatchKeyEvent(new KeyEvent(t,t,KeyEvent.ACTION_DOWN,k,0));web.dispatchKeyEvent(new KeyEvent(t,t+1,KeyEvent.ACTION_UP,k,0));}
 private void direction(int key,String dir){
  if(web==null)return;if(remoteBusy||selectBusy){queuedKey=key;queuedDirection=dir;return;}
  remoteBusy=true;final int gen=pageGeneration,token=++moveToken;
  Runnable finish=()->{if(gen!=pageGeneration||token!=moveToken)return;remoteBusy=false;if(pendingOk){pendingOk=false;queuedDirection=null;select();return;}if(queuedDirection!=null){int k=queuedKey;String d=queuedDirection;queuedDirection=null;direction(k,d);}};
  handler.postDelayed(()->{if(gen==pageGeneration&&token==moveToken&&remoteBusy){moveToken++;remoteBusy=false;pendingOk=false;queuedDirection=null;}},600);
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.move('"+dir+"') : null",r->{if(gen!=pageGeneration||token!=moveToken)return;if(("null".equals(r)||"false".equals(r))&&!loading)nativeKey(key);finish.run();});
 }
 private void focusBottom(){if(web!=null)web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.focusMenu() : false",r->{if(!"true".equals(r))say("O menu ainda não está disponível.");});}
 private void handleVoice(VoiceCommand command){
  if(command==null||VoiceRouter.forward(this,command,VoiceCommand.App.TV))return;
  localVoice(command.query,command.play);
 }
 private boolean handleCentral(Intent i){
  if(i==null||!"com.firetv.central.OPEN".equals(i.getAction()))return false;
  String q=i.getStringExtra(android.app.SearchManager.QUERY),verb=i.getStringExtra("com.firetv.central.VERB");
  if(q!=null&&q.length()<=240)localVoice(q,"open".equals(verb)||"tune".equals(verb)||"play".equals(verb));
  return true;
 }
 private void localVoice(String q,boolean tune){
  voiceGeneration++;pendingSelection="";pendingVoice=q.trim();pendingTune=tune;
  if(pendingVoice.isEmpty())return;
  if(!local(current)&&web!=null)web.loadUrl(HOME);else if(!loading)searchPage(0);
 }
 private void searchPage(int attempt){
  if(web==null||pendingVoice.isEmpty()||!local(current))return;
  final String q=pendingVoice;final int gen=pageGeneration,token=voiceGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.search("+JSONObject.quote(q)+") : false",r->{
    if(web==null||gen!=pageGeneration||token!=voiceGeneration||!q.equals(pendingVoice))return;
    if("true".equals(r)){
      boolean tune=pendingTune;pendingVoice="";pendingTune=false;
      if(tune){pendingSelection=q;selectionDeadline=SystemClock.elapsedRealtime()+6000;handler.postDelayed(()->tuneResult(q,gen,token,0),350);}
      return;
    }
    if(attempt<9){handler.postDelayed(()->{if(gen==pageGeneration&&token==voiceGeneration&&q.equals(pendingVoice))searchPage(attempt+1);},350);}
    else{pendingVoice="";pendingTune=false;say("Busca do site indisponível. Abra Buscar no menu.");}
  });
 }
 private void tuneResult(String q,int gen,int token,int attempt){
  if(web==null||gen!=pageGeneration||token!=voiceGeneration||!local(current)||!q.equals(pendingSelection))return;
  if(SystemClock.elapsedRealtime()>=selectionDeadline){pendingSelection="";say("Selecione o canal nos resultados da busca.");return;}
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.tuneExact("+JSONObject.quote(q)+") : false",r->{
   if(web==null||token!=voiceGeneration||!q.equals(pendingSelection))return;
   if("true".equals(r)){pendingSelection="";return;}
   if(gen!=pageGeneration)return;
   if(attempt<10)handler.postDelayed(()->tuneResult(q,gen,token,attempt+1),350);
   else{pendingSelection="";say("Selecione o canal nos resultados da busca.");}
  });
 }
 private void voice(){
  try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR");startActivityForResult(i,17);}
  catch(RuntimeException e){EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Canal, categoria ou comando");new AlertDialog.Builder(this).setTitle("Buscar no SeeYou").setView(field).setPositiveButton("Buscar",(d,i)->handleVoice(VoiceCommand.parse(field.getText().toString(),VoiceCommand.App.TV,false))).setNegativeButton("Cancelar",null).show();}
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(!handleCentral(intent))handleVoice(VoiceRouter.incoming(intent,VoiceCommand.App.TV));}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==17&&result==RESULT_OK&&data!=null){ArrayList<String> list=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(list!=null&&!list.isEmpty())handleVoice(VoiceCommand.parse(list.get(0),VoiceCommand.App.TV,false));}}

 private void select(){
  if(web==null||selectBusy||loading)return;
  if(remoteBusy){pendingOk=true;return;}
  long now=SystemClock.elapsedRealtime();if(now-lastOk<260)return;lastOk=now;
  selectBusy=true;final int gen=pageGeneration;
  handler.postDelayed(()->{if(gen==pageGeneration)selectBusy=false;},650);
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.target() : {unavailable:true}",r->{
   if(web==null||gen!=pageGeneration)return;
   try{
    if(!"null".equals(r)){
     JSONObject o=new JSONObject(r);
     if(o.optBoolean("unavailable")){if(!loading)nativeKey(KeyEvent.KEYCODE_DPAD_CENTER);}
     else if(!o.optBoolean("clicked")){
      float x=(float)o.getDouble("x")*web.getWidth(),y=(float)o.getDouble("y")*web.getHeight();
      if(x>=0&&y>=0&&x<web.getWidth()&&y<web.getHeight()){
       long t=SystemClock.uptimeMillis();MotionEvent a=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),b=MotionEvent.obtain(t,t+40,MotionEvent.ACTION_UP,x,y,0);
       web.dispatchTouchEvent(a);web.dispatchTouchEvent(b);a.recycle();b.recycle();
       if(o.optBoolean("editable"))web.postDelayed(()->{if(web!=null){web.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(web,InputMethodManager.SHOW_IMPLICIT);}},100);
      }
     }
    }
   }catch(Exception ignored){} // Never fall back to a native click on an unrelated element.
   finally{selectBusy=false;if(queuedDirection!=null){int k=queuedKey;String d=queuedDirection;queuedDirection=null;direction(k,d);}}
  });
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();if(web==null)return super.dispatchKeyEvent(e);if(errorPanel!=null&&k!=KeyEvent.KEYCODE_BACK)return super.dispatchKeyEvent(e);
  if(k==KeyEvent.KEYCODE_BACK){if(keyboardVisible())return super.dispatchKeyEvent(e);if(e.getAction()==KeyEvent.ACTION_UP)back();return true;}
  if(full==null&&(k==KeyEvent.KEYCODE_SEARCH)){if(e.getAction()==KeyEvent.ACTION_UP)voice();return true;}
  if(tv&&full==null&&k==KeyEvent.KEYCODE_MENU){if(e.getAction()==KeyEvent.ACTION_DOWN){if(e.getRepeatCount()>0)menuLong=true;return true;}if(e.getAction()==KeyEvent.ACTION_UP){if(menuLong)voice();else focusBottom();menuLong=false;return true;}}
  if(!tv||full!=null||keyboardVisible()||!local(current))return super.dispatchKeyEvent(e);
  String dir=k==KeyEvent.KEYCODE_DPAD_UP?"up":k==KeyEvent.KEYCODE_DPAD_DOWN?"down":k==KeyEvent.KEYCODE_DPAD_LEFT?"left":k==KeyEvent.KEYCODE_DPAD_RIGHT?"right":null;
  if(dir!=null){if(e.getAction()==KeyEvent.ACTION_DOWN)direction(k,dir);return true;}
  if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled())select();return true;}
  return super.dispatchKeyEvent(e);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("voiceQuery",pendingVoice);b.putBoolean("voiceTune",pendingTune);if(web!=null)web.saveState(b);}
 @Override protected void onPause(){super.onPause();new Thread(()->CookieManager.getInstance().flush()).start();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);hideFull();if(shieldHandler!=null)shieldHandler.remove();if(navHandler!=null)navHandler.remove();if(compatHandler!=null)compatHandler.remove();if(web!=null){web.stopLoading();panel.removeView(web);web.destroy();web=null;}super.onDestroy();}
}


