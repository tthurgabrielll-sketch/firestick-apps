package com.firetv.internet;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.*;

/** Mesmo protocolo central-sign: manifesto de branch e APK de release com hash, pacote, versão e certificado. */
final class CentralUpdater {
    static final String REPO="tthurgabrielll-sketch/firestick-apps";
    static final String BRANCH="internet-fire-tv";
    static final String CERT="1e16867af0af2586b8c405778ec04e6bdd8faa54ba0fc33c864bfe5a7c7dd4fd";
    static final String MANIFEST="https://raw.githubusercontent.com/"+REPO+"/"+BRANCH+"/tv-update.json";
    static final long MAX_APK=30L*1024*1024;
    private final Activity a;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean busy;
    private ProgressDialog progress;
    private volatile boolean ready;
    CentralUpdater(Activity a){this.a=a;}
    private File output(){return new File(a.getFilesDir(),"updates/Internet.apk");}
    void check(){
        if(busy||worker.isShutdown()||a.isFinishing()||a.isDestroyed())return;busy=true;ready=false;
        progress=new ProgressDialog(a);progress.setMessage("Consultando a Central Fire TV…");progress.setCancelable(false);progress.show();
        worker.execute(()->{
            String error=null;int newer=0;try{
                int installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;
                JSONObject j=new JSONObject(new String(fetch(MANIFEST,65536),"UTF-8"));
                int code=j.getInt("code");
                if(code>installed){
                    String hash=j.getString("sha256"),asset=j.getString("asset");
                    if(!hash.matches("[0-9a-f]{64}")||!asset.equals("central-internet-"+code+"/Internet-"+code+".apk"))throw new IOException("Manifesto inválido");
                    File out=output();out.getParentFile().mkdirs();File temp=new File(out.getParentFile(),"pending.apk");temp.delete();
                    try{
                        download("https://github.com/"+REPO+"/releases/download/"+asset,temp,hash);verify(temp,code);
                        if(!temp.renameTo(out))throw new IOException("Não foi possível salvar a atualização");
                        ready=true;newer=code;
                    }finally{temp.delete();}
                }
            }catch(Exception e){error=e.getMessage()==null?"Falha de conexão ou assinatura":e.getMessage();}
            String problem=error;int code=newer;
            a.runOnUiThread(()->{
                busy=false;if(progress!=null){try{progress.dismiss();}catch(RuntimeException ignored){}progress=null;}if(a.isFinishing()||a.isDestroyed())return;
                if(problem!=null)new AlertDialog.Builder(a).setTitle("Central").setMessage(problem).setPositiveButton("OK",null).show();
                else if(code==0)new AlertDialog.Builder(a).setTitle("Central").setMessage("Nenhuma versão superior publicada.").setPositiveButton("OK",null).show();
                else new AlertDialog.Builder(a).setTitle("Atualização verificada").setMessage("Versão "+code+" pronta. O Fire OS pode pedir autorização e confirmação para instalar.").setPositiveButton("Instalar",(d,w)->install()).setNegativeButton("Agora não",null).show();
            });
        });
    }
    private void install(){
        if(!ready||!output().isFile())return;
        try{
            if(android.os.Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
                a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),701);return;
            }
            Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.firetv.internet.update/Internet.apk"));i.setDataAndType(i.getData(),"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(i);
        }catch(Exception e){new AlertDialog.Builder(a).setMessage("Instalador indisponível. Permita instalações do Internet nas configurações do Fire TV.").setPositiveButton("OK",null).show();}
    }
    void permissionResult(){if(ready&&(android.os.Build.VERSION.SDK_INT<26||a.getPackageManager().canRequestPackageInstalls()))install();}
    private void verify(File f,int code)throws Exception{
        PackageManager pm=a.getPackageManager();
        int flags=android.os.Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo p=pm.getPackageArchiveInfo(f.getAbsolutePath(),flags);
        PackageInfo own=pm.getPackageInfo(a.getPackageName(),flags);
        if(p==null||!a.getPackageName().equals(p.packageName)||p.versionCode!=code||p.versionCode<=own.versionCode||p.applicationInfo==null||(p.applicationInfo.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0)throw new IOException("Pacote/versão inválidos");
        if(!CERT.equals(cert(p))||!CERT.equals(cert(own)))throw new IOException("Certificado diferente da Central. Não será instalado.");
    }
    private static String cert(PackageInfo p)throws Exception{android.content.pm.Signature[] s=android.os.Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;return s!=null&&s.length==1?hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())):"";}
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    private static HttpURLConnection connect(String raw)throws IOException{
        URL u=new URL(raw);
        for(int n=0;n<5;n++){
            String h=u.getHost();if(!"https".equals(u.getProtocol())||!(h.equals("github.com")||h.equals("raw.githubusercontent.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")))throw new IOException("Destino não autorizado");
            HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
            int status=c.getResponseCode();if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Redirecionamento inválido");u=new URL(u,loc);continue;}
            if(status!=200){c.disconnect();throw new IOException("Central indisponível (HTTP "+status+")");}return c;
        }throw new IOException("Muitos redirecionamentos");
    }
    private static byte[] fetch(String url,int cap)throws Exception{HttpURLConnection c=connect(url);try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>cap)throw new IOException("Manifesto grande");o.write(b,0,n);}return o.toByteArray();}finally{c.disconnect();}}
    private static void download(String url,File out,String hash)throws Exception{HttpURLConnection c=connect(url);MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=c.getInputStream();OutputStream o=new FileOutputStream(out)){byte[] b=new byte[32768];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>MAX_APK)throw new IOException("APK grande demais");o.write(b,0,n);d.update(b,0,n);}if(total==0||!hex(d.digest()).equals(hash))throw new IOException("SHA-256 não confere");}finally{c.disconnect();}}
    void close(){worker.shutdownNow();ready=false;if(progress!=null){try{progress.dismiss();}catch(RuntimeException ignored){}progress=null;}}
}
