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
 private String status="Ainda sem consulta";
 private boolean manual,repeat;
 public static void openSettings(){
  if(instance!=null && instance.front!=null)central(instance.front);
 }
 public static void central(Activity a){
  start(a);
  Updates u=instance;
  u.front=a;
  String[] repos=Sources.all(a);
  String installed="";
  try{installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}
  catch(PackageManager.NameNotFoundException ignored){}
  String label="Versão "+installed+"\n"+(u.busy?"Verificando…":u.status)
     +"\n\nPrincipal • "+repos[0]+"\nReserva • "+(repos.length>1?repos[1]:"não configurado");
  new AlertDialog.Builder(a).setTitle("Central de atualizações").setMessage(label)
   .setPositiveButton("Verificar agora",(d,w)->u.runCheck(true))
   .setNeutralButton("GitHub",(d,w)->Sources.edit(a,()->u.runCheck(true)))
   .setNegativeButton("Fechar",null).show();
 }
 private void runCheck(boolean requested){
  if(busy){if(requested)repeat=true;return;}
  busy=true;manual=requested;checked=SystemClock.elapsedRealtime();
  apk=null;asked=false;
  if(requested)android.widget.Toast.makeText(app,"Verificando atualizações…",0).show();
  new Thread(this::check,"TVUpdate").start();
 }
 private void finishCheck(File file,int code,String message){
  ui.post(()->{
   busy=false;
   if(repeat){repeat=false;runCheck(true);return;}
   apk=file;version=code;status=message;
   if(file!=null)offer();
   else if(manual)android.widget.Toast.makeText(app,status,1).show();
  });
 }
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
  for(String repo:Sources.all(app))try{
   String id=app.getPackageName();
   String branch=id.equals("org.smarttube.stable")?"youtube-central-tv":"seeyou-web-tv-v1";
   ByteArrayOutputStream raw=new ByteArrayOutputStream();
   get("https://raw.githubusercontent.com/"+repo+"/"+branch+"/tv-update.json",raw,4096);
   JSONObject data=new JSONObject(raw.toString("UTF-8"));
   PackageInfo local=app.getPackageManager().getPackageInfo(id,PackageManager.GET_SIGNATURES);
   int code=data.getInt("code");
   if(code<local.versionCode)throw new IOException();
   String hash=data.getString("sha256"),asset=data.getString("asset");
   if(!asset.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+[.]apk")||asset.contains("..")||!hash.matches("[a-f0-9]{64}"))throw new IOException();
   if(code==local.versionCode){dest.delete();finishCheck(null,code,"Versão atual • "+repo);return;}
   if(!valid(dest,local,code,hash)){
    folder.mkdirs();
    try(FileOutputStream out=new FileOutputStream(temp)){
     get("https://github.com/"+repo+"/"+"releases/download/"+asset,out,160000000);
    }
    if(!valid(temp,local,code,hash)||!temp.renameTo(dest))throw new IOException();
   }
   finishCheck(dest,code,"Atualização pronta • "+repo);
   return;
  }catch(Exception ex){android.util.Log.w("TVUpdate","Fonte indisponível ou incompatível");}
  finally{temp.delete();}
  finishCheck(null,0,"Falha na verificação. Confira as fontes em GitHub.");
 }
 private void offer(){
  final Activity a=front;
  if(a==null||a.isFinishing()||a.isDestroyed()||apk==null||asked)return;
  if(a.getClass().getSimpleName().contains("Playback"))return;
  asked=true;
  new AlertDialog.Builder(a).setTitle("Atualização pronta")
   .setMessage(status+"\nInstalar agora? Depois de confirmar no Fire TV, o aplicativo tentará reabrir.")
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
  }catch(Exception unavailable){settings=false;android.widget.Toast.makeText(a,"Instalador indisponível. Confira as permissões no Fire TV.",1).show();}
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
   runCheck(false);
  }
 }
 public void onActivityPaused(Activity a){if(front==a)front=null;}
 public void onActivityCreated(Activity a,Bundle b){}
 public void onActivityStarted(Activity a){}
 public void onActivityStopped(Activity a){}
 public void onActivitySaveInstanceState(Activity a,Bundle b){}
 public void onActivityDestroyed(Activity a){if(front==a)front=null;}
}
