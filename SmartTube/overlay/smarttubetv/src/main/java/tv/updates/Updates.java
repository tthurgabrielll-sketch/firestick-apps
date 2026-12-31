package tv.updates;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.JSONObject;

public final class Updates implements Application.ActivityLifecycleCallbacks {
 private static final String REPO="tthurgabrielll-sketch/firestick-apps/";
 private static Updates instance;
 private final Application app;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private Activity front;
 private int version;
 private File apk;
 private boolean busy,asked,settings;
 private long checked;
 private Updates(Application a){app=a;}
 public static synchronized void start(Activity a){
  if(instance==null){
   instance=new Updates(a.getApplication());
   a.getApplication().registerActivityLifecycleCallbacks(instance);
  }
 }
 private static void get(String url,OutputStream out,long limit)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  c.setConnectTimeout(12000);c.setReadTimeout(25000);c.setUseCaches(false);
  try{
   if(c.getResponseCode()!=200||!"https".equals(c.getURL().getProtocol()))throw new IOException();
   try(InputStream in=c.getInputStream()){
    byte[] buf=new byte[32768];int n;
    while((n=in.read(buf))!=-1){limit-=n;if(limit<0)throw new IOException();out.write(buf,0,n);}
   }
  }finally{c.disconnect();}
 }
 private boolean valid(File file,PackageInfo local,int code,String hash)throws Exception{
  if(!file.isFile()||file.length()>160000000)return false;
  MessageDigest digest=MessageDigest.getInstance("SHA-256");
  try(FileInputStream in=new FileInputStream(file)){
   byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);
  }
  StringBuilder hex=new StringBuilder();
  for(byte b:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
  if(!hash.equals(hex.toString()))return false;
  PackageInfo info=app.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES);
  return info!=null&&local.packageName.equals(info.packageName)&&info.versionCode==code&&code>local.versionCode
   &&local.signatures!=null&&local.signatures.length>0&&Arrays.equals(local.signatures,info.signatures);
 }
 private void check(){
  File folder=new File(app.getCacheDir(),"tv-updates");
  File temp=new File(folder,"download.tmp"),dest=new File(folder,"update.apk");
  try{
   String id=app.getPackageName();
   String branch=id.equals("org.smarttube.stable")?"youtube-central-tv":"seeyou-web-tv-v1";
   ByteArrayOutputStream raw=new ByteArrayOutputStream();
   get("https://raw.githubusercontent.com/"+REPO+branch+"/tv-update.json",raw,4096);
   JSONObject data=new JSONObject(raw.toString("UTF-8"));
   PackageInfo local=app.getPackageManager().getPackageInfo(id,PackageManager.GET_SIGNATURES);
   int code=data.getInt("code");
   if(code<=local.versionCode){dest.delete();return;}
   String hash=data.getString("sha256"),asset=data.getString("asset");
   if(!asset.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+[.]apk")||asset.contains(".."))return;
   if(!valid(dest,local,code,hash)){
    folder.mkdirs();
    try(FileOutputStream out=new FileOutputStream(temp)){
     get("https://github.com/"+REPO+"releases/download/"+asset,out,160000000);
    }
    if(!valid(temp,local,code,hash)||!temp.renameTo(dest))throw new IOException();
   }
   ui.post(()->{apk=dest;version=code;offer();});
  }catch(Exception ex){android.util.Log.w("TVUpdate","Atualização indisponível ou incompatível");}
  finally{temp.delete();ui.post(()->busy=false);}
 }
 private void offer(){
  final Activity a=front;
  if(a==null||a.isFinishing()||a.isDestroyed()||apk==null||asked)return;
  if(a.getClass().getSimpleName().contains("Playback"))return;
  asked=true;
  new AlertDialog.Builder(a).setTitle("Atualização pronta")
   .setMessage("Instalar agora? Depois de confirmar no Fire TV, o aplicativo tentará reabrir.")
   .setPositiveButton("Instalar",(d,w)->install(a)).setNegativeButton("Depois",null).show();
 }
 private void install(Activity a){
  try{
   if(Build.VERSION.SDK_INT>=26&&!app.getPackageManager().canRequestPackageInstalls()){
    settings=true;
    a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+app.getPackageName())));return;
   }
   Uri u=androidx.core.content.FileProvider.getUriForFile(app,app.getPackageName()+".tvupdates",apk);
   AfterUpdate.mark(app,version);
   a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(Exception unavailable){settings=false;android.widget.Toast.makeText(a,"Use o Downloader para instalar.",1).show();}
 }
 public void onActivityResumed(Activity a){
  front=a;
  if(settings){
   settings=false;
   if(Build.VERSION.SDK_INT>=26&&app.getPackageManager().canRequestPackageInstalls())install(a);
   return;
  }
  if(apk!=null){offer();return;}
  long now=SystemClock.elapsedRealtime();
  if(!busy&&(checked==0||now-checked>=3600000L)){
   busy=true;checked=now;new Thread(this::check,"TVUpdate").start();
  }
 }
 public void onActivityPaused(Activity a){if(front==a)front=null;}
 public void onActivityCreated(Activity a,Bundle b){}
 public void onActivityStarted(Activity a){}
 public void onActivityStopped(Activity a){}
 public void onActivitySaveInstanceState(Activity a,Bundle b){}
 public void onActivityDestroyed(Activity a){if(front==a)front=null;}
}
