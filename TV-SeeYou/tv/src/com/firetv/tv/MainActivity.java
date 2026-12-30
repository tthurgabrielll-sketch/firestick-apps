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
 private FrameLayout panel;private WebView web;private View full;
 private WebChromeClient.CustomViewCallback fullCallback;
 private boolean tv,early=false,remoteBusy=false,loading=false,menuLong=false,backBusy=false;
 private volatile String current=HOME;
 private String shields="",navigation="",compat="";
 private boolean compatEarly=false;
 private ScriptHandler shieldHandler,navHandler,compatHandler;
 private int pageGeneration=0,moveToken=0,queuedKey=0;private boolean queuedSelect=false;private String queuedDirection=null,pendingVoice="";
 private final Handler handler=new Handler(Looper.getMainLooper());
 private boolean local(String u){return u!=null&&u.startsWith("https://")&&Shields.suffix(Shields.host(u),"seeyou.tube");}
 private void say(String s){Ui.toast(this,s);}
 private String asset(String name){try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}catch(IOException e){return "";}}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  UiModeManager m=(UiModeManager)getSystemService(UI_MODE_SERVICE);
  tv=(m!=null&&m.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)||getPackageManager().hasSystemFeature("android.software.leanback")||!getPackageManager().hasSystemFeature("android.hardware.touchscreen");
  if(tv)Ui.setup(this);else{getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
  panel=new FrameLayout(this);panel.setBackgroundColor(0xff101722);setContentView(panel);
  web=new WebView(this);web.setBackgroundColor(0xff101722);web.setFocusable(true);web.setFocusableInTouchMode(true);
  panel.addView(web,new FrameLayout.LayoutParams(-1,-1));
  shields=asset("shields.js");navigation=asset("navigation.js");compat=asset("compat.js");configure();
  // Preserve the disk cache on startup; trim only above the app budget, off the initial layout path.
  handler.postDelayed(()->{new Thread(()->{if(Budget.cache(this)>75*1048576L)handler.post(()->{if(web!=null&&!loading&&!isFinishing())web.clearCache(true);});}).start();},10000);
  if(b==null||web.restoreState(b)==null)web.loadUrl(HOME);
  web.requestFocus();if(b==null)handleVoice(VoiceRouter.incoming(getIntent(),VoiceCommand.App.TV));else pendingVoice=b.getString("voiceQuery","");
 }
 private WebResourceResponse empty(){return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
 private void configure(){
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(tv?115:100);s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);if(Build.VERSION.SDK_INT>=26){s.setSafeBrowsingEnabled(true);web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);}
  CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  HashSet<String> origins=new HashSet<>(Arrays.asList("https://seeyou.tube","https://*.seeyou.tube"));
  if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
    try{if(!compat.isEmpty()){compatHandler=WebViewCompat.addDocumentStartJavaScript(web,compat,origins);compatEarly=true;}
        if(!shields.isEmpty())shieldHandler=WebViewCompat.addDocumentStartJavaScript(web,shields,origins);
        if(tv&&!navigation.isEmpty())navHandler=WebViewCompat.addDocumentStartJavaScript(web,navigation,origins);
        early=true;
    }catch(RuntimeException ignored){}
  }
  android.util.Log.i("SeeYouCompat","document-start UUID shim available: "+compatEarly);
  if(WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)&&WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)){
    try{ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return null;}});}catch(RuntimeException ignored){}
  }
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){if(Shields.block(r.getUrl().toString())){blocked.incrementAndGet();return empty();}return compatEarly?null:compatBootstrap(r); }
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    String u=r.getUrl().toString();
    if(!r.isForMainFrame())return Shields.block(u)||(!Shields.allowed(u)&&!u.startsWith("blob:")&&!u.startsWith("about:"));
    if(!Shields.allowed(u)||!u.startsWith("https://")||Shields.block(u)){blocked.incrementAndGet();return true;}
    if(local(u)||Shields.auth(u)||Shields.sameSite(current,u))return false;
    if(r.hasGesture())new AlertDialog.Builder(MainActivity.this).setTitle("Abrir link externo?").setMessage(Shields.host(u)).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(a,b)->v.loadUrl(u)).show();
    else blocked.incrementAndGet();return true;
   }
   @Override public void onPageStarted(WebView v,String u,Bitmap b){current=u;pageGeneration++;moveToken++;backBusy=false;remoteBusy=false;queuedDirection=null;queuedSelect=false;loading=true;if(!compatEarly&&local(u)&&!compat.isEmpty())v.evaluateJavascript(compat,null);}
   @Override public void onPageFinished(WebView v,String u){loading=false;if(local(u)){if(!compatEarly&&!compat.isEmpty())v.evaluateJavascript(compat,null);if(!early&&!shields.isEmpty())v.evaluateJavascript(shields,null);if(tv&&!navigation.isEmpty())v.evaluateJavascript(navigation,null);if(!pendingVoice.isEmpty())searchPage(0);}}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();say("Conexão insegura bloqueada");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){loading=false;say("Não foi possível conectar ao SeeYou. Volte e tente novamente.");}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(Build.VERSION.SDK_INT>=26){say("A página foi reiniciada para liberar memória.");panel.removeView(v);shieldHandler=null;navHandler=null;compatHandler=null;v.destroy();web=null;recreate();return true;}return false;}
  });
  web.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView w,boolean d,boolean g,Message m){blocked.incrementAndGet();return false;}
   @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
   @Override public void onShowCustomView(View v,CustomViewCallback cb){if(full!=null){cb.onCustomViewHidden();return;}full=v;fullCallback=cb;panel.addView(v,new FrameLayout.LayoutParams(-1,-1));web.setVisibility(View.INVISIBLE);v.requestFocus();}
   @Override public void onHideCustomView(){hideFull();}
  });
  web.setDownloadListener((u,a,c,m,l)->say("Downloads automáticos bloqueados"));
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
  if(web==null)return;
  if(web.canGoBack()){web.goBack();return;}
  // Back from a secondary page returns home; at home it never exits unexpectedly.
  if(!HOME.equals(current)&&!current.startsWith(HOME+"#")){web.loadUrl(HOME);return;}
  say("Você está na tela inicial. Use Home para sair.");
 }
 private void back(){
  if(full!=null){hideFull();return;}
  if(web==null||backBusy)return;
  backBusy=true;final int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.back() : false",r->{
   backBusy=false;if(web==null||gen!=pageGeneration)return;
   if(!"true".equals(r))navigateBack();
  });
  handler.postDelayed(()->{if(gen==pageGeneration)backBusy=false;},700);
 }

 private void nativeKey(int k){if(web==null)return;long t=SystemClock.uptimeMillis();web.dispatchKeyEvent(new KeyEvent(t,t,KeyEvent.ACTION_DOWN,k,0));web.dispatchKeyEvent(new KeyEvent(t,t+1,KeyEvent.ACTION_UP,k,0));}
 private void direction(int key,String dir){
  if(web==null)return;if(remoteBusy){queuedKey=key;queuedDirection=dir;return;}
  remoteBusy=true;final int gen=pageGeneration,token=++moveToken;
  Runnable finish=()->{if(gen!=pageGeneration||token!=moveToken)return;remoteBusy=false;if(queuedDirection!=null){int k=queuedKey;String d=queuedDirection;queuedDirection=null;direction(k,d);}else if(queuedSelect){queuedSelect=false;select();}};
  handler.postDelayed(()->{if(gen==pageGeneration&&token==moveToken&&remoteBusy){moveToken++;remoteBusy=false;queuedDirection=null;queuedSelect=false;}},600);
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.move('"+dir+"') : false",r->{if(gen!=pageGeneration||token!=moveToken)return;if(!"true".equals(r))nativeKey(key);finish.run();});
 }
 private void focusMenu(){if(web!=null)web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.focusMenu() : false",r->{if(!"true".equals(r))say("O menu ainda não está disponível.");});}
 private void handleVoice(VoiceCommand command){
  if(command==null||VoiceRouter.forward(this,command,VoiceCommand.App.TV))return;if(command.query.isEmpty())return;
  pendingVoice=command.query;if(!local(current)&&web!=null)web.loadUrl(HOME);else if(!loading)searchPage(0);
 }
 private void searchPage(int attempt){
  if(web==null||pendingVoice.isEmpty()||!local(current))return;
  final String q=pendingVoice;final int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? window.__tvRemote.search("+JSONObject.quote(q)+") : false",r->{
    if(web==null||gen!=pageGeneration||!q.equals(pendingVoice))return;
    if("true".equals(r)){pendingVoice="";return;}
    if(attempt<6){handler.postDelayed(()->{if(gen==pageGeneration&&q.equals(pendingVoice))searchPage(attempt+1);},250);}
    else{pendingVoice="";say("Busca do site indisponível. Abra Buscar no menu superior.");}
  });
 }
 private void voice(){
  try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR");startActivityForResult(i,17);}
  catch(RuntimeException e){EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Canal, categoria ou comando");new AlertDialog.Builder(this).setTitle("Buscar no SeeYou").setView(field).setPositiveButton("Buscar",(d,i)->handleVoice(VoiceCommand.parse(field.getText().toString(),VoiceCommand.App.TV,false))).setNegativeButton("Cancelar",null).show();}
 }
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleVoice(VoiceRouter.incoming(intent,VoiceCommand.App.TV));}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==17&&result==RESULT_OK&&data!=null){ArrayList<String> list=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(list!=null&&!list.isEmpty())handleVoice(VoiceCommand.parse(list.get(0),VoiceCommand.App.TV,false));}}

 private void select(){
  if(web==null)return;if(remoteBusy){queuedSelect=true;return;}int gen=pageGeneration;
  web.evaluateJavascript("window.__tvRemote ? (window.__tvRemote.target() || {blocked:true}) : null",r->{
   if(web==null||gen!=pageGeneration)return;
   try{
    JSONObject o=new JSONObject(r);if(o.optBoolean("blocked"))return;float x=(float)o.getDouble("x")*web.getWidth(),y=(float)o.getDouble("y")*web.getHeight();
    if(x<0||y<0||x>web.getWidth()||y>web.getHeight()){nativeKey(KeyEvent.KEYCODE_DPAD_CENTER);return;}
    long t=SystemClock.uptimeMillis();MotionEvent a=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0),b=MotionEvent.obtain(t,t+40,MotionEvent.ACTION_UP,x,y,0);
    web.dispatchTouchEvent(a);web.dispatchTouchEvent(b);a.recycle();b.recycle();
    if(o.optBoolean("editable"))web.postDelayed(()->{if(web!=null){web.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(web,InputMethodManager.SHOW_IMPLICIT);}},100);
   }catch(Exception e){nativeKey(KeyEvent.KEYCODE_DPAD_CENTER);}
  });
 }
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();if(web==null)return super.dispatchKeyEvent(e);
  if(k==KeyEvent.KEYCODE_BACK){if(keyboardVisible())return super.dispatchKeyEvent(e);if(e.getAction()==KeyEvent.ACTION_UP)back();return true;}
  if(full==null&&(k==KeyEvent.KEYCODE_SEARCH||k==KeyEvent.KEYCODE_VOICE_ASSIST)){if(e.getAction()==KeyEvent.ACTION_UP)voice();return true;}
  if(tv&&full==null&&k==KeyEvent.KEYCODE_MENU){if(e.getAction()==KeyEvent.ACTION_DOWN){if(e.getRepeatCount()>0)menuLong=true;return true;}if(e.getAction()==KeyEvent.ACTION_UP){if(menuLong)voice();else focusMenu();menuLong=false;return true;}}
  if(!tv||full!=null||keyboardVisible()||!local(current))return super.dispatchKeyEvent(e);
  String dir=k==KeyEvent.KEYCODE_DPAD_UP?"up":k==KeyEvent.KEYCODE_DPAD_DOWN?"down":k==KeyEvent.KEYCODE_DPAD_LEFT?"left":k==KeyEvent.KEYCODE_DPAD_RIGHT?"right":null;
  if(dir!=null){if(e.getAction()==KeyEvent.ACTION_DOWN)direction(k,dir);return true;}
  if(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){if(e.getAction()==KeyEvent.ACTION_UP)select();return true;}
  return super.dispatchKeyEvent(e);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("voiceQuery",pendingVoice);if(web!=null)web.saveState(b);}
 @Override protected void onPause(){super.onPause();new Thread(()->CookieManager.getInstance().flush()).start();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);hideFull();if(shieldHandler!=null)shieldHandler.remove();if(navHandler!=null)navHandler.remove();if(web!=null){web.stopLoading();panel.removeView(web);web.destroy();web=null;}super.onDestroy();}
}
