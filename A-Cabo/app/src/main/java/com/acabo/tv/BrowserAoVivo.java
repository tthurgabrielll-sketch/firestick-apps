package com.acabo.tv;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;
import org.json.JSONObject;

/** Separate Ao Vivo channel. Never replaces the original beta or A Cabo APK. */
final class BrowserAoVivo {
    static final String BASE="https://raw.githubusercontent.com/tthurgabrielll-sketch/firestick-apps/navegador-voz-engenharia/";
    static final String PKG="br.navegador.voz.recuperado";
    static final String CERT="7fa4d92e0ae6ea5d05cb4e92107d582bf6c81311d6df18c25146fad2fc8a0626";
    static final int MAX=20000000;
    final MainActivity a;
    BrowserAoVivo(MainActivity activity){a=activity;}
    static String sha(byte[] bytes)throws Exception{
        StringBuilder s=new StringBuilder();
        for(byte x:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format(Locale.ROOT,"%02x",x&255));
        return s.toString();
    }
    static byte[] get(String path,int max)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);
        try{
            if(c.getResponseCode()!=200)throw new IOException("HTTP");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[16384];int n;
                while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("size");out.write(b,0,n);}
                return out.toByteArray();
            }
        }finally{c.disconnect();}
    }
    static final class Version {
        final int code,size; final String name,hash,path;
        Version(JSONObject d)throws Exception{
            code=d.getInt("code");size=d.getInt("size");name=d.getString("versionName");hash=d.getString("sha256");path=d.getString("apk");
            if(code<3||size<1||size>MAX||!hash.matches("[0-9a-f]{64}")||!name.matches("[A-Za-z0-9._-]{1,40}")
                ||!PKG.equals(d.getString("package"))||!CERT.equals(d.getString("certificateSha256"))
                ||!path.matches("apk/Ao-Vivo-[0-9]+[.][0-9]+[.][0-9]+[.]apk")||!path.equals("apk/Ao-Vivo-"+name+".apk")||!"recuperado".equals(d.getString("channel")))throw new IOException("manifest");
        }
    }
    PackageInfo installed()throws Exception{
        try{return a.getPackageManager().getPackageInfo(PKG,PackageManager.GET_SIGNATURES);}
        catch(PackageManager.NameNotFoundException e){return null;}
    }
    static boolean trusted(PackageInfo p)throws Exception{
        return p!=null&&PKG.equals(p.packageName)&&p.signatures!=null&&p.signatures.length==1
            &&CERT.equals(sha(p.signatures[0].toByteArray()));
    }
    boolean active(){return !a.destroyed&&!a.background&&!a.isFinishing();}
    void message(String s){a.ui.post(()->{if(active())Toast.makeText(a,s,Toast.LENGTH_LONG).show();});}
    void open(){
        if(Build.VERSION.SDK_INT<24){message("Ao Vivo exige Android 7 ou superior.");return;}
        Toast.makeText(a,"Consultando Ao Vivo…",Toast.LENGTH_SHORT).show();
        a.updates.execute(()->{
            try{
                Version v=new Version(new JSONObject(new String(get("tv-update.json",4096),"UTF-8")));
                PackageInfo p=installed();
                if(p!=null&&!trusted(p)){message("Certificado instalado diferente. Atualização recusada.");return;}
                boolean current=p!=null&&p.versionCode>=v.code;
                a.ui.post(()->{
                    if(!active())return;
                    AlertDialog.Builder d=new AlertDialog.Builder(a).setTitle("Ao Vivo • 2.4+")
                        .setMessage(v.name+" • "+String.format(Locale.ROOT,"%.1f MB",v.size/1000000.0)
                            +"\n"+(current?"Versão instalada igual ou mais recente.":p==null?"Disponível para instalar.":"Atualização disponível.")
                            +"\nCanal separado do Navegador Voz beta original.")
                        .setNegativeButton("Fechar",null);
                    if(!current)d.setPositiveButton(p==null?"Baixar e instalar":"Atualizar",(dialog,w)->download(v));
                    d.show();
                });
            }catch(Exception e){message("Não foi possível consultar o Ao Vivo.");}
        });
    }
    void download(Version v){
        if(Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
            try{a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}
            catch(Exception e){message("Permita a instalação de fontes desconhecidas nas configurações.");}
            return;
        }
        Toast.makeText(a,"Baixando APK e conferindo assinatura…",Toast.LENGTH_LONG).show();
        a.updates.execute(()->{
            File tmp=new File(a.getCacheDir(),"updates/Ao-Vivo.pending.apk");
            File apk=new File(a.getCacheDir(),"updates/Ao-Vivo.apk");
            try{
                byte[] bytes=get(v.path,MAX);
                if(bytes.length!=v.size||!v.hash.equals(sha(bytes)))throw new IOException("hash");
                if(!tmp.getParentFile().isDirectory()&&!tmp.getParentFile().mkdirs())throw new IOException("folder");
                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);}
                PackageInfo candidate=a.getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(),PackageManager.GET_SIGNATURES);
                PackageInfo previous=installed();
                if(!trusted(candidate)||candidate.versionCode!=v.code||(previous!=null&&(!trusted(previous)||previous.versionCode>=v.code)))throw new IOException("package");
                if(apk.exists()&&!apk.delete())throw new IOException("cache");
                if(!tmp.renameTo(apk))throw new IOException("rename");
                a.ui.post(()->{
                    if(!active())return;
                    try{
                        Uri uri=FileProvider.getUriForFile(a,"com.acabo.tv.updates",apk);
                        a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    }catch(Exception e){message("Instalador indisponível.");}
                });
            }catch(Exception e){message("Download ou validação falhou. Nenhum APK foi instalado.");}
            finally{tmp.delete();}
        });
    }
}
