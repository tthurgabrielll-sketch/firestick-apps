package br.navegador;

import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.format.Formatter;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.*;
import android.widget.*;
import android.content.Intent;
import android.content.pm.*;
import android.os.SystemClock;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;
import javax.net.ssl.HttpsURLConnection;
import static android.app.DownloadManager.*;

final class FileDownloads implements DownloadListener {
    private static final int STORAGE=214;
    private static final String APK="application/vnd.android.package-archive";
    final MainActivity owner;
    final SharedPreferences prefs;
    final DownloadManager manager;
    final ExecutorService io=Executors.newSingleThreadExecutor();
    final Handler handler=new Handler(Looper.getMainLooper());
    final Map<Long,long[]> samples=new HashMap<>();
    private String filename,expected;
    private DownloadManager.Request pending;
    private AlertDialog dialog,browser;
    private android.app.ProgressDialog scopedProgress;
    private ArrayAdapter<String> adapter;
    private volatile boolean stopped;
    private final Runnable refresh=this::scan;
    private List<Row> visible=new ArrayList<>();
    private static class Row {
        long id,done,total,speed; int status,error;
        String name,type,source;
        File local;
        Uri uri;
    }
    FileDownloads(MainActivity a){
        owner=a;prefs=a.getSharedPreferences("downloads_owned",0);
        manager=(DownloadManager)a.getSystemService(Context.DOWNLOAD_SERVICE);
        if(!a.privateMode)handler.postDelayed(refresh,3000);
    }
    static String safeName(String url, String disposition, String mime) {
        String file = URLUtil.guessFileName(url, disposition, mime).replaceAll("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]", "_").replaceFirst("^[. ]+", "").replaceFirst("[. ]+$", "");
        if (file.isEmpty()) {
            file = "arquivo";
        }
        return file.length() > 76 ? file.substring(0, 50) + "_" + file.substring(file.length() - 24) : file;
    }

    @Override public void onDownloadStart(String url,String agent,String cd,String mime,long length){
        if(!owner.alive()||owner.privateMode||pending!=null||dialog!=null&&dialog.isShowing())return;
        Uri u=Uri.parse(url);
        if(!MainActivity.isWeb(u)||!owner.reason(u,true).isEmpty()||Rules.adPath(u.getPath())){
            owner.toast("É necessário um link direto e seguro.");return;
        }
        String clean=mime==null?"":mime.split(";",2)[0].trim();
        String name=safeName(url,cd,clean);
        boolean apk=APK.equalsIgnoreCase(clean)||name.toLowerCase(Locale.ROOT).endsWith(".apk")||
            u.getPath().toLowerCase(Locale.ROOT).endsWith(".apk")||name.toLowerCase(Locale.ROOT).endsWith(".apk.bin");
        if(apk){
            name=name.replaceFirst("(?i)\\.apk\\.bin$",".apk");
            if(!name.toLowerCase(Locale.ROOT).endsWith(".apk"))name+=".apk";
            clean=APK;
        }
        boolean tls="https".equalsIgnoreCase(u.getScheme());
        if(Rules.suspiciousFile(name)||apk&&!tls){owner.toast("APK sem HTTPS ou nome suspeito. Download recusado.");return;}
        String dest=name,type=clean;
        Uri source=Uri.parse(String.valueOf(owner.web.getUrl()));
        boolean same=tls&&"https".equalsIgnoreCase(source.getScheme())&&u.getEncodedAuthority().equalsIgnoreCase(source.getEncodedAuthority());
        String cookie=same?CookieManager.getInstance().getCookie(url):null;
        boolean auth=cookie!=null&&!cookie.isEmpty()&&!cookie.contains("\r")&&!cookie.contains("\n");
        boolean secret=Rules.sensitive(Uri.decode(url));
        if(secret&&!tls){owner.toast("Use HTTPS para links privados.");return;}
        String frag=u.getFragment();
        String hash=frag!=null&&frag.matches("(?i)sha256=[0-9a-f]{64}")?frag.substring(7).toLowerCase(Locale.ROOT):null;
        Uri target=u.buildUpon().fragment(null).build();
        String size=length>0?"\n"+Formatter.formatFileSize(owner,length):"";
        AlertDialog.Builder b=new AlertDialog.Builder(owner).setTitle("Baixar arquivo?")
            .setMessage(name+size+"\nDe "+u.getHost()+(tls?"":" • HTTP sem proteção")+
              (secret?"\nLink reservado. Salvar apenas no aplicativo.":"\nSalvar na pasta Downloads.")+
              (auth?"\n“Com login” usa os cookies deste site e salva apenas no aplicativo.":""))
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Baixar",(d,i)->{
                if(secret)scoped(target,dest,type,agent,null,hash);
                else prepare(target,dest,type,agent,hash);
            });
        if(auth)b.setNeutralButton("Com login",(d,i)->scoped(target,dest,type,agent,cookie,hash));
        dialog=b.show();dialog.getButton(-2).requestFocus();
    }
    private void prepare(Uri u,String name,String cleanMime,String ua,String hash){
        expected=hash;
        try {
            DownloadManager.Request req = new DownloadManager.Request(u).setTitle(name).setDescription(u.getHost()).setNotificationVisibility(1);
            if (cleanMime != null && !cleanMime.isEmpty()) {
                req.setMimeType(cleanMime);
            }
            if (ua != null && !ua.contains("\r") && !ua.contains("\n")) {
                req.addRequestHeader("User-Agent", ua);
            }
            this.filename = name;
            this.pending = req;
            if (Build.VERSION.SDK_INT < 29 && this.owner.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != 0) {
                this.owner.requestPermissions(new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, STORAGE);
            } else {
                enqueue();
            }
        } catch (RuntimeException e) {
            this.pending = null;
            this.owner.toast("Não foi possível preparar o download.");
        }
    }

    boolean permission(int code, int[] results) {
        if (code != STORAGE) {
            return false;
        }
        if (results.length <= 0 || results[0] != 0) {
            this.pending = null;
            this.owner.toast("É preciso permitir a gravação em Downloads.");
            return true;
        }
        enqueue();
        return true;
    }

    private void enqueue() {
        DownloadManager.Request req = this.pending;
        this.pending = null;
        if (req == null) {
            return;
        }
        String dest=filename,hash=expected;
        io.execute(()->{
            try{
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,System.currentTimeMillis()+"-"+dest);
                long id=manager.enqueue(req);
                if(id<0)throw new IllegalStateException();
                SharedPreferences.Editor edit=prefs.edit().putLong(String.valueOf(id),System.currentTimeMillis()).putBoolean("ativo"+id,true);
                if(hash!=null)edit.putString("sha"+id,hash);
                edit.apply();report("Download iniciado. Acompanhe pelo menu Downloads.");
                handler.removeCallbacks(refresh);handler.postDelayed(refresh,1300);
            }catch(RuntimeException e){fail("Gerenciador indisponível ou sem permissão.");}
        });
    }
    private void report(String s){owner.runOnUiThread(()->{if(!stopped&&owner.alive())owner.toast(s);});}
    private void fail(String s){owner.diag.downloads.incrementAndGet();report(s);}
    private String human(long n){return Formatter.formatFileSize(owner,n);}
    private String failure(int code){
        if(code==ERROR_INSUFFICIENT_SPACE)return "Sem espaço disponível";
        if(code==ERROR_CANNOT_RESUME)return "O servidor não aceitou a retomada";
        if(code==401||code==403)return "Acesso negado. Confira seu login e o link";
        if(code==404)return "Arquivo não encontrado";
        return "Falha de rede ou servidor ("+code+")";
    }
    private String label(Row r){
        String progress=human(r.done)+(r.total>0?" / "+human(r.total)+" • "+(int)(100.0*r.done/r.total)+"%":"");
        return r.name+"   •   "+(r.status==STATUS_SUCCESSFUL?"Concluído • "+human(r.done):
            r.status==STATUS_FAILED?failure(r.error):r.status==STATUS_PAUSED?"Aguardando retomada • "+progress:
            r.status==STATUS_PENDING?"Na fila":progress+" • "+human(r.speed)+"/s");
    }
    void manage(){
        if(owner.privateMode||stopped)return;
        adapter=new ArrayAdapter<>(owner,android.R.layout.simple_list_item_1,new ArrayList<>());
        browser=new AlertDialog.Builder(owner).setTitle("Downloads").setAdapter(adapter,(d,i)->{if(i<visible.size())options(visible.get(i));})
            .setNegativeButton("Fechar",null).setNeutralButton("Pasta Downloads",(d,i)->{
                try{owner.startActivity(new Intent(ACTION_VIEW_DOWNLOADS));}catch(RuntimeException e){owner.toast("Pasta indisponível");}
            }).show();
        browser.setOnDismissListener(d->browser=null);
        scan();
    }
    private void scan(){
        if(stopped)return;
        handler.removeCallbacks(refresh);
        io.execute(()->{
            List<Row> rows=new ArrayList<>();
            boolean running=false;
            try{
                if(manager!=null)try(Cursor c=manager.query(new DownloadManager.Query())){
                    while(c!=null&&c.moveToNext()){
                        long id=c.getLong(c.getColumnIndexOrThrow(COLUMN_ID));
                        String key=String.valueOf(id);
                        if(!prefs.contains(key))continue;
                        Row r=new Row();r.id=id;
                        r.name=c.getString(c.getColumnIndexOrThrow(COLUMN_TITLE));
                        r.source=c.getString(c.getColumnIndexOrThrow(COLUMN_URI));
                        r.type=c.getString(c.getColumnIndexOrThrow(COLUMN_MEDIA_TYPE));
                        r.status=c.getInt(c.getColumnIndexOrThrow(COLUMN_STATUS));
                        r.error=c.getInt(c.getColumnIndexOrThrow(COLUMN_REASON));
                        r.done=c.getLong(c.getColumnIndexOrThrow(COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        r.total=c.getLong(c.getColumnIndexOrThrow(COLUMN_TOTAL_SIZE_BYTES));
                        if(r.status==STATUS_SUCCESSFUL||r.status==STATUS_FAILED){
                            samples.remove(id);
                            if(prefs.getBoolean("ativo"+id,false)){
                                prefs.edit().remove("ativo"+id).apply();
                                if(r.status==STATUS_FAILED)fail(failure(r.error));else report("Arquivo salvo em Downloads");
                            }
                            if(r.status==STATUS_FAILED&&System.currentTimeMillis()-prefs.getLong(key,0)>604800000L){
                                manager.remove(id);forget(id);continue;
                            }
                            if(r.status==STATUS_SUCCESSFUL)r.uri=manager.getUriForDownloadedFile(id);
                        }else{
                            running=true;long now=SystemClock.elapsedRealtime();
                            long[] last=samples.put(id,new long[]{r.done,now});
                            if(last!=null)r.speed=Math.max(0,r.done-last[0])*1000/Math.max(1,now-last[1]);
                        }
                        rows.add(r);
                    }
                }
            }catch(RuntimeException e){report("O sistema não informou os downloads.");}
            File[] files=new File(owner.getFilesDir(),"baixados").listFiles();
            if(files!=null)for(File f:files){
                if(f.getName().endsWith(".part")){
                    if(System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
                    continue;
                }
                if(!f.getName().matches("[0-9]{13}-.+"))continue;
                Row r=new Row();r.id=-Long.parseLong(f.getName().substring(0,13));r.local=f;
                r.name=f.getName().substring(14);r.status=STATUS_SUCCESSFUL;r.done=f.length();r.type=prefs.getString("type"+r.id,"");
                r.uri=FileProvider.getUriForFile(owner,owner.getPackageName()+".arquivos",f);rows.add(r);
            }
            final boolean active=running;
            owner.runOnUiThread(()->{
                if(stopped||!owner.alive())return;
                boolean shown=browser!=null&&browser.isShowing();
                if(shown){
                    visible=rows;adapter.clear();for(Row r:rows)adapter.add(label(r));
                    if(rows.isEmpty())adapter.add("Nenhum arquivo registrado.");
                }
                handler.removeCallbacks(refresh);
                if(active)handler.postDelayed(refresh,shown?1400:6000);
            });
        });
    }
    private void forget(long id){prefs.edit().remove(String.valueOf(id)).remove("ativo"+id).remove("sha"+id).remove("type"+id).apply();}
    private void options(Row r){
        boolean success=r.status==STATUS_SUCCESSFUL,failed=r.status==STATUS_FAILED;
        boolean apk=APK.equals(r.type)||r.name.toLowerCase(Locale.ROOT).endsWith(".apk");
        String[] items=success?(apk?new String[]{"Verificar APK","Conferir SHA-256","Excluir arquivo"}:new String[]{"Conferir SHA-256","Excluir arquivo"}):
            failed?new String[]{"Tentar novamente","Remover falha"}:new String[]{"Cancelar download"};
        new AlertDialog.Builder(owner).setTitle(r.name).setItems(items,(d,i)->{
            String action=items[i];
            if(action.equals("Tentar novamente")){
                if(r.source!=null)onDownloadStart(r.source+(prefs.contains("sha"+r.id)?"#sha256="+prefs.getString("sha"+r.id,""):""),
                    owner.web.getSettings().getUserAgentString(),null,r.type,r.total);
            }else if(action.equals("Verificar APK")||action.equals("Conferir SHA-256")){
                inspect(r,action.equals("Verificar APK"));
            }else new AlertDialog.Builder(owner).setTitle(action+"?").setNegativeButton("Voltar",null)
                .setPositiveButton("Confirmar",(dialog,n)->io.execute(()->{
                    try{if(r.local!=null){if(!r.local.delete())throw new IOException();}else manager.remove(r.id);forget(r.id);report("Removido");}
                    catch(Exception e){fail("Não foi possível remover.");}
                })).show();
        }).show();
    }
    private void inspect(Row r,boolean install){
        if(r.uri==null){owner.toast("Arquivo indisponível.");return;}
        owner.toast("Conferindo arquivo…");
        io.execute(()->{
            File dir=new File(owner.getCacheDir(),"verificados");
            File out=new File(dir,"instalar-"+System.currentTimeMillis()+".apk");
            try{
                if(install)dir.mkdirs();
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                try(InputStream in=owner.getContentResolver().openInputStream(r.uri);FileOutputStream copy=install?new FileOutputStream(out):null){
                    byte[] b=new byte[65536];
                    for(int n;(n=in.read(b))!=-1;){if(stopped)throw new IOException();sha.update(b,0,n);if(copy!=null)copy.write(b,0,n);}
                }
                String digest=CentralUpdater.hex(sha.digest()),hash=prefs.getString("sha"+r.id,null);
                if(hash!=null&&!hash.equals(digest))throw new IOException();
                StringBuilder info=new StringBuilder(hash==null?"SHA-256 sem referência externa\n":"SHA-256 confirmado\n").append(digest);
                if(install){
                    int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
                    PackageInfo pkg=owner.getPackageManager().getPackageArchiveInfo(out.getPath(),flags);
                    if(pkg==null||CentralUpdater.cert(pkg).isEmpty())throw new IOException();
                    if(owner.getPackageName().equals(pkg.packageName)){out.delete();report("Use a Central para atualizar o Ao Vivo.");return;}
                    info.append("\n\n").append(pkg.packageName).append("\nCertificado SHA-256\n").append(CentralUpdater.cert(pkg))
                        .append("\n\nInstale apenas se reconhecer a origem. Uma assinatura não comprova que o arquivo seja seguro.");
                }
                owner.runOnUiThread(()->{
                    if(!owner.alive())return;
                    AlertDialog.Builder b=new AlertDialog.Builder(owner).setTitle(install?"Abrir instalador?":"Integridade")
                        .setMessage(info).setNegativeButton("Fechar",null);
                    if(install)b.setPositiveButton("Abrir instalador",(d,n)->owner.updates.install(out));
                    b.show();
                });
            }catch(Exception e){out.delete();fail("Arquivo inválido, assinatura ausente, hash divergente ou espaço insuficiente.");}
        });
    }

    /** Não entregar cookies ao DownloadManager. Um só salto HTTPS, sem cookies em redirecionamentos. */
    private void scoped(Uri u,String name,String type,String agent,String cookie,String hash){
        android.app.ProgressDialog pg=new android.app.ProgressDialog(owner);
        scopedProgress=pg;pg.setTitle("Download reservado");pg.setMessage("Conectando…");
        java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean();
        pg.setOnCancelListener(x->cancel.set(true));pg.show();
        io.execute(()->{
            long id=System.currentTimeMillis();
            File dir=new File(owner.getFilesDir(),"baixados");dir.mkdirs();
            File tmp=new File(dir,id+".part"),dest=new File(dir,id+"-"+name);
            HttpsURLConnection c=null;
            try{
                c=(HttpsURLConnection)new URL(u.toString()).openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);
                c.setRequestProperty("Accept-Encoding","identity");
                if(agent!=null&&!agent.contains("\n")&&!agent.contains("\r"))c.setRequestProperty("User-Agent",agent);
                if(cookie!=null)c.setRequestProperty("Cookie",cookie);
                int status=c.getResponseCode();
                if(status!=200){fail(status>=300&&status<400?"Link redirecionado. Abra o destino e tente novamente.":failure(status));return;}
                long size=c.getContentLengthLong(),start=SystemClock.elapsedRealtime(),last=start,total=0;
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                String promised=c.getHeaderField("Digest");
                try(InputStream in=c.getInputStream();FileOutputStream output=new FileOutputStream(tmp)){
                    byte[] data=new byte[65536];
                    for(int n;(n=in.read(data))!=-1;){
                        if(stopped||cancel.get())return;
                        output.write(data,0,n);sha.update(data,0,n);total+=n;
                        long now=SystemClock.elapsedRealtime();
                        if(now-last>900){
                            String progress=human(total)+(size>0?" / "+human(size):"")+" • "+human(total*1000/(now-start))+"/s";
                            handler.post(()->{if(pg.isShowing())pg.setMessage(progress);});last=now;
                            if(dir.getUsableSpace()<15000000)throw new IOException();
                        }
                    }output.getFD().sync();
                }
                byte[] bytes=sha.digest();String digest=CentralUpdater.hex(bytes);
                boolean hasDigest=promised!=null&&promised.toLowerCase(Locale.ROOT).startsWith("sha-256=");
                if(total==0||size>=0&&size!=total||hash!=null&&!hash.equals(digest)||
                    hasDigest&&!android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP).equals(promised.substring(8).trim())||
                    stopped||cancel.get()||!tmp.renameTo(dest))throw new IOException();
                SharedPreferences.Editor save=prefs.edit().putString("type"+(-id),type);
                if(hash!=null||hasDigest)save.putString("sha"+(-id),digest);
                save.apply();report("Download reservado salvo no aplicativo.");
            }catch(Exception e){if(!cancel.get())fail("Falha na conexão, integridade ou armazenamento.");}
            finally{tmp.delete();if(c!=null)c.disconnect();handler.post(()->{if(pg.isShowing()&&owner.alive())pg.dismiss();});}
        });
    }
    void close(){
        stopped=true;handler.removeCallbacksAndMessages(null);
        if(dialog!=null)dialog.dismiss();
        if(browser!=null)browser.dismiss();
        if(scopedProgress!=null)scopedProgress.dismiss();
        io.shutdownNow();
    }
}

