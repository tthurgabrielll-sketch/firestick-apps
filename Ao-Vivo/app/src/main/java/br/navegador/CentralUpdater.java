package br.navegador;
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
    static final String BRANCH="ao-vivo";
    static final String CERT="7fa4d92e0ae6ea5d05cb4e92107d582bf6c81311d6df18c25146fad2fc8a0626";
    static final String MANIFEST="https://raw.githubusercontent.com/"+REPO+"/"+BRANCH+"/tv-update.json";
    static final long MAX_APK=30L*1024*1024;
    static final int CODE=240;
    static final String VERSION="2.4.0";
    private final MainActivity a;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean busy;
    private File pendingInstall;
    volatile String state="a consultar";
    CentralUpdater(MainActivity owner){
        a=owner;state=a.controls.prefs.getString("centralStatus","a consultar");
    }
    void check(boolean manual){
        if(!a.alive()||a.privateMode||worker.isShutdown())return;
        if(busy){if(manual)a.toast("Consulta em andamento");return;}
        long now=System.currentTimeMillis();
        if(!manual && now-a.controls.prefs.getLong("centralLast",0)<21600000)return;
        busy=true;if(manual)a.toast("Consultando a Central…");
        worker.execute(()->{
            try{
                JSONObject j=new JSONObject(new String(fetch(MANIFEST,65536),"UTF-8"));
                int code=j.getInt("code");
                String hash=j.getString("sha256"),asset=j.getString("asset"),name=j.getString("versionName");
                long size=j.getLong("size");
                if(!UpdatePolicy.manifest(code,hash,asset,name,size,j.getString("package"),j.getString("certificateSha256")))
                    throw new IOException("Manifesto inválido");
                Lists.updateOriginal(a,j.optString("filterSha256",""),j.optInt("filterCount",0));
                state=name+" ("+code+") publicada";
                a.controls.prefs.edit().putLong("centralLast",now).putString("centralStatus",state).apply();
                a.runOnUiThread(()->{
                    busy=false;
                    if(!a.alive()||!manual&&(!a.home()||!a.hasWindowFocus()||code<=CODE))return;
                    AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Central de atualizações")
                        .setMessage("Instalada   "+VERSION+" ("+CODE+")\nPublicada   "+name+" ("+code+")\n\n"+
                            (code>CODE?"Baixar e verificar a atualização?":"Nenhuma versão superior disponível."))
                        .setNegativeButton("Fechar",null);
                    if(code>CODE)b.setPositiveButton("Baixar",(d,n)->prepare(code,asset,hash,size));
                    b.show();
                });
            }catch(Exception e){failure("Consulta indisponível ou manifesto inválido.",manual);}
        });
    }
    private void failure(String reason,boolean show){
        state=reason;
        a.runOnUiThread(()->{busy=false;if(a.alive()&&show)a.toast(reason);});
    }
    private void prepare(int code,String asset,String hash,long size){
        if(busy||worker.isShutdown())return;
        busy=true;a.toast("Baixando e verificando o APK…");
        worker.execute(()->{
            File dir=new File(a.getFilesDir(),"updates");dir.mkdirs();
            File temp=new File(dir,"pending.apk"),out=new File(dir,"Ao-Vivo-"+code+".apk");
            try{
                download("https://github.com/"+REPO+"/releases/download/"+asset,temp,hash);
                if(temp.length()!=size)throw new IOException();
                verify(temp,code);
                if(!temp.renameTo(out))throw new IOException();
                a.runOnUiThread(()->{
                    busy=false;if(!a.alive())return;
                    new AlertDialog.Builder(a).setTitle("Atualização verificada")
                        .setMessage("Versão "+code+". O Fire OS pedirá autorização para instalar. Os dados da instalação recuperada serão mantidos.")
                        .setPositiveButton("Instalar",(d,n)->install(out)).setNegativeButton("Agora não",null).show();
                });
            }catch(Exception e){failure("Falha na transferência ou validação. A instalação foi mantida.",true);}
            finally{temp.delete();}
        });
    }
    void install(File file){
        if(!a.alive()||a.privateMode||!file.isFile())return;
        pendingInstall=file;
        try{
            if(android.os.Build.VERSION.SDK_INT>=26&&!a.getPackageManager().canRequestPackageInstalls()){
                a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),701);
                return;
            }
            Uri uri=androidx.core.content.FileProvider.getUriForFile(a,a.getPackageName()+".arquivos",file);
            Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
        }catch(Exception e){a.toast("Instalador indisponível. Confira a permissão de instalação no Fire TV.");}
        pendingInstall=null;
    }
    void permissionResult(){
        File file=pendingInstall;pendingInstall=null;
        if(file!=null&&(android.os.Build.VERSION.SDK_INT<26||a.getPackageManager().canRequestPackageInstalls()))install(file);
    }
    private void verify(File f,int code)throws Exception{
        PackageManager pm=a.getPackageManager();
        int flags=android.os.Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo p=pm.getPackageArchiveInfo(f.getAbsolutePath(),flags);
        PackageInfo own=pm.getPackageInfo(a.getPackageName(),flags);
        if(p==null||!a.getPackageName().equals(p.packageName)||p.versionCode!=code||p.versionCode<=own.versionCode||p.applicationInfo==null||(p.applicationInfo.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0)throw new IOException("Pacote/versão inválidos");
        if(!CERT.equals(cert(p))||!CERT.equals(cert(own)))throw new IOException("Certificado diferente da Central. Não será instalado.");
    }
    static String cert(PackageInfo p)throws Exception{android.content.pm.Signature[] s=android.os.Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;return s!=null&&s.length==1?hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())):"";}
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    private static HttpURLConnection connect(String raw)throws IOException{
        URL u=new URL(raw);
        for(int n=0;n<5;n++){
            String h=u.getHost();if(u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||!"https".equals(u.getProtocol())||!(h.equals("github.com")||h.equals("raw.githubusercontent.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")))throw new IOException("Destino não autorizado");
            HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);
            int status=c.getResponseCode();if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Redirecionamento inválido");u=new URL(u,loc);continue;}
            if(status!=200){c.disconnect();throw new IOException("Central indisponível (HTTP "+status+")");}return c;
        }throw new IOException("Muitos redirecionamentos");
    }
    private static byte[] fetch(String url,int cap)throws Exception{HttpURLConnection c=connect(url);try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>cap)throw new IOException("Manifesto grande");o.write(b,0,n);}return o.toByteArray();}finally{c.disconnect();}}
    private static void download(String url,File out,String hash)throws Exception{HttpURLConnection c=connect(url);MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=c.getInputStream();OutputStream o=new FileOutputStream(out)){byte[] b=new byte[32768];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>MAX_APK)throw new IOException("APK grande demais");o.write(b,0,n);d.update(b,0,n);}if(total==0||!hex(d.digest()).equals(hash))throw new IOException("SHA-256 não confere");}finally{c.disconnect();}}
    void close(){worker.shutdownNow();pendingInstall=null;}
}
