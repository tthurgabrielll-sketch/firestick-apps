package br.com.internet.novo;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.net.URL;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Fetch public community lists in the background; preserve the previous valid snapshot on failure. */
final class RemoteFilterStore {
    private static final String BASE="https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/";
    static final String[] SOURCES={BASE+"multi-onlydomains.txt",BASE+"popupads-onlydomains.txt"};
    private static final long REFRESH=12L*60*60*1000, RETRY=60L*60*1000;
    private final AtomicFile file;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile RemoteRuleSet snapshot=RemoteRuleSet.EMPTY;
    private volatile boolean running,failed,closed;
    private boolean loaded;
    private long lastAttempt;
    RemoteFilterStore(Context c){file=new AtomicFile(new File(c.getFilesDir(),"community-domains-v1.bin"));}
    synchronized boolean refresh(boolean manual){
        if(closed||running)return false;
        long now=System.currentTimeMillis();
        if(loaded&&!manual&&snapshot.updatedAt>0&&now>=snapshot.updatedAt&&now-snapshot.updatedAt<REFRESH)return false;
        if(loaded&&lastAttempt>0&&now>=lastAttempt&&now-lastAttempt<(manual?60000L:RETRY))return false;
        running=true;worker.execute(()->{
            try{
                if(!loaded){
                    try(InputStream in=file.openRead()){snapshot=RemoteRuleSet.read(in);}
                    catch(IOException ignored){}
                    loaded=true;
                }
                long time=System.currentTimeMillis();
                if(!manual&&snapshot.updatedAt>0&&time>=snapshot.updatedAt&&time-snapshot.updatedAt<REFRESH)return;
                lastAttempt=time;
                RemoteRuleSet.Builder b=new RemoteRuleSet.Builder();
                for(String source:SOURCES){
                    if(closed)throw new InterruptedIOException();
                    int total=download(source,b);
                    if(total<1000)throw new IOException("implausibly short source");
                }
                RemoteRuleSet updated=b.finish(System.currentTimeMillis());
                if(updated.count()<10000 || (snapshot.count()>0&&updated.count()<snapshot.count()/2))
                    throw new IOException("implausibly short combined list");
                if(closed)return;
                FileOutputStream out=null;
                try{out=file.startWrite();updated.write(out);file.finishWrite(out);out=null;}
                catch(IOException ex){if(out!=null)file.failWrite(out);throw ex;}
                snapshot=updated;failed=false;
            }catch(IOException|RuntimeException ex){failed=true;}
            finally{synchronized(RemoteFilterStore.this){running=false;}}
        });return true;
    }
    private int download(String path,RemoteRuleSet.Builder b)throws IOException{
        HttpsURLConnection c=(HttpsURLConnection)new URL(path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(18000);
        c.setUseCaches(false);c.setRequestProperty("Accept","text/plain");c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("User-Agent","Internet-FireTV-Blocklists/1.0");
        try{
            if(c.getResponseCode()!=200)throw new IOException("filter HTTP status");
            if(c.getContentLength()>RemoteRuleSet.MAX_BYTES)throw new IOException("filter too large");
            try(InputStream in=c.getInputStream()){return b.append(in);}
        }finally{c.disconnect();}
    }
    private static final String[] CORE={"google.com","google.com.br","youtube.com","youtube-nocookie.com","googlevideo.com","ytimg.com","gstatic.com","recaptcha.net","hcaptcha.com","challenges.cloudflare.com"};
    boolean blocksHost(String h){
        RemoteRuleSet rules=snapshot;if(rules.count()==0)return false;
        // Community rules are supplementary; do not use them to disable core sign-in, video CDN or challenge services.
        for(String core:CORE)
            if(Protection.domain(h,core))return false;
        return rules.blocks(h);
    }
    String status(){
        RemoteRuleSet current=snapshot;
        String s="HaGeZi • Multi NORMAL + Pop-Up Ads\n"+current.count()+" domínios comunitários";
        if(current.updatedAt>0)s+="\nAtualizados: "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(current.updatedAt));
        else s+="\nLista ainda não baixada; proteção local ativa.";
        if(running)s+="\nVerificando atualizações…";
        else if(failed)s+="\nFalha na atualização; regras anteriores mantidas.";
        return s;
    }
    synchronized void close(){closed=true;worker.shutdownNow();}
}
