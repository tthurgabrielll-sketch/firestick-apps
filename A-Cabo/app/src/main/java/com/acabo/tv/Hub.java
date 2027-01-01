package com.acabo.tv;
import android.content.*;
import android.content.pm.*;
import android.app.*;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.util.*;
import java.security.MessageDigest;
import org.json.*;

final class Hub {
 static String base(String repo){return "https://raw.githubusercontent.com/"+repo+"/a-cabo-2/";}
 static final String EMPTY="{\"revision\":0,\"changes\":[]}";
 final Context context;
 final SharedPreferences prefs;
 Hub(Context c){context=c.getApplicationContext();prefs=context.getSharedPreferences("hub",0);}
 static byte[] get(String repo,String path,int limit)throws Exception{
    HttpURLConnection h=(HttpURLConnection)new URL(base(repo)+path).openConnection();
    h.setInstanceFollowRedirects(false);h.setUseCaches(false);h.setConnectTimeout(6000);h.setReadTimeout(12000);
    try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
      if(h.getResponseCode()!=200)throw new IOException();
      byte[] b=new byte[16384];int n;
      while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException();out.write(b,0,n);}
      return out.toByteArray();
    }finally{h.disconnect();}
 }
 static void validate(JSONObject doc)throws Exception{
    if(doc.getInt("revision")<1)throw new IOException();
    JSONArray changes=doc.getJSONArray("changes");
    if(changes.length()>500)throw new IOException();
    for(int i=0;i<changes.length();i++){
      JSONObject x=changes.getJSONObject(i);
      if(!Catalog.validPath(x.getString("list"))||x.getString("id").trim().isEmpty())throw new IOException();
      if(x.optBoolean("hide"))continue;
      URI u=new URI(x.getString("url"));
      if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||x.getString("name").trim().isEmpty())throw new IOException();
    }
 }
 boolean refresh(boolean force){
    synchronized(Hub.class){
      if(!force&&System.currentTimeMillis()-prefs.getLong("checked",0)<3600000)return false;
      for(String repo:tv.updates.Sources.all(context))try{
        String t=new String(get(repo,"central/channels.json",256000),"UTF-8");
        JSONObject doc=new JSONObject(t);validate(doc);int rev=doc.getInt("revision"),old=prefs.getInt("rev",0);
        boolean had=new JSONObject(prefs.getString("data",EMPTY)).getJSONArray("changes").length()>0;if(rev<old)throw new IOException();
        prefs.edit().putString("data",t).putInt("rev",rev).putLong("checked",System.currentTimeMillis()).putBoolean("offline",false).apply();
        return rev!=old&&(had||doc.getJSONArray("changes").length()>0);
      }catch(Exception ignored){}
      prefs.edit().putBoolean("offline",true).apply();return false;
    }
 }
 List<M3u.Channel> apply(String path,List<M3u.Channel> channels){
    try{
      JSONArray arr=new JSONObject(prefs.getString("data",EMPTY)).getJSONArray("changes");
      for(int i=0;i<arr.length();i++){
        JSONObject x=arr.getJSONObject(i);if(!path.equals(x.getString("list")))continue;
        String id=x.getString("id");int pos=0;
        for(int j=0;j<channels.size();j++)if(id.equalsIgnoreCase(channels.get(j).id)){channels.remove(j);pos=j;break;}
        if(!x.optBoolean("hide")){
          M3u.Channel ch=new M3u.Channel(id,x.getString("name"),x.optString("group","Outros"),"");
          ch.streams.add(new M3u.Stream(x.getString("url"),Collections.emptyMap()));channels.add(pos,ch);
        }
      }
    }catch(Exception ignored){}
    return channels;
 }
 File apk(){return new File(context.getCacheDir(),"updates/A-Cabo.apk");}
 boolean valid(File f,int code,String hash)throws Exception{
    if(!f.isFile()||f.length()>40000000)return false;
    MessageDigest md=MessageDigest.getInstance("SHA-256");
    try(InputStream in=new FileInputStream(f)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
    StringBuilder h=new StringBuilder();for(byte b:md.digest())h.append(String.format(Locale.ROOT,"%02x",b&255));
    if(!hash.equals(h.toString()))return false;
    PackageManager pm=context.getPackageManager();
    PackageInfo a=pm.getPackageInfo(context.getPackageName(),64),b=pm.getPackageArchiveInfo(f.getAbsolutePath(),64);
    return b!=null&&a.packageName.equals(b.packageName)&&b.versionCode==code&&code>a.versionCode&&a.signatures!=null&&a.signatures.length>0&&Arrays.equals(a.signatures,b.signatures);
 }
 boolean check(boolean force){
    synchronized(Hub.class){
      for(String repo:tv.updates.Sources.all(context))try{
        int current=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionCode;
        if(!force&&System.currentTimeMillis()-prefs.getLong("apkTime",0)<3600000)return ready();
        JSONObject d=new JSONObject(new String(get(repo,"apk/version.json",4096),"UTF-8"));
        int code=d.getInt("code");String hash=d.getString("sha256");File f=apk();
        if(code<current||!hash.matches("[a-f0-9]{64}"))throw new IOException();
        if(code>current&&!valid(f,code,hash)){
          f.getParentFile().mkdirs();File tmp=new File(f.getParentFile(),"pending.apk");
          try{
            HttpURLConnection c=(HttpURLConnection)new URL(base(repo)+"apk/A-Cabo.apk").openConnection();
            c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
            try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
              byte[] buf=new byte[32768];int n,total=0;while((n=in.read(buf))!=-1){if((total+=n)>40000000)throw new IOException();out.write(buf,0,n);}
            }finally{c.disconnect();}
            if(!valid(tmp,code,hash))throw new IOException();
            if(!tmp.renameTo(f))throw new IOException();
          }finally{tmp.delete();}
        }
        if(code<=current)f.delete();
        prefs.edit().putInt("code",code).putString("hash",hash).putLong("apkTime",System.currentTimeMillis()).putString("app",(code>current?"Atualização pronta":"Versão atual")+" • "+repo).apply();
        return code>current;
      }catch(Exception ignored){}
      prefs.edit().putString("app","Verificação indisponível").apply();return ready();
    }
 }
 boolean ready(){try{return valid(apk(),prefs.getInt("code",0),prefs.getString("hash",""));}catch(Exception e){return false;}}
 void install(Activity a){
    try{
      if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
        a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));return;
      }
      Uri u=androidx.core.content.FileProvider.getUriForFile(a,"com.acabo.tv.updates",apk());
      tv.updates.AfterUpdate.mark(a,prefs.getInt("code",-1));
      a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }catch(Exception e){android.widget.Toast.makeText(a,"Instalador indisponível. Use o Downloader.",1).show();}
 }
}

