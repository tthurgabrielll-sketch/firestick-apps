package com.firetv.internet;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** Compila listas fora da UI; mantém a última cópia válida, substituição atômica. */
final class FilterStore {
    private final Context c;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile FilterEngine current=new FilterEngine();
    private static final String[] SOURCES={"https://easylist.to/easylist/easylist.txt","https://easylist.to/easylist/easyprivacy.txt"};
    private static final int MAX=8*1024*1024;
    FilterStore(Context c){this.c=c.getApplicationContext();try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("seed_filters.txt"),"UTF-8"))){current.read(r);}catch(IOException ignored){}}
    boolean blocks(String url,String page){return current.blocks(url,page);}
    int count(){return current.size();}
    static FilterEngine diskRules(Context context){
        File dir=new File(context.getFilesDir(),"filters");
        FilterEngine next=new FilterEngine();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(context.getAssets().open("seed_filters.txt"),"UTF-8"))){next.read(r);}catch(IOException ignored){}
        for(int i=0;i<SOURCES.length;i++){File f=new File(dir,i+".txt");try(BufferedReader r=new BufferedReader(new FileReader(f))){next.read(r);}catch(IOException ignored){}}
        return next;
    }
    private void loadCached(File dir){
        FilterEngine next=new FilterEngine();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("seed_filters.txt"),"UTF-8"))){next.read(r);}catch(IOException ignored){}
        for(int i=0;i<SOURCES.length;i++){File f=new File(dir,i+".txt");try(BufferedReader r=new BufferedReader(new FileReader(f))){next.read(r);}catch(IOException ignored){}}
        current=next;
    }
    void refresh(boolean force,Runnable done){
        if(worker.isShutdown())return;
        worker.execute(()->{
            File dir=new File(c.getFilesDir(),"filters");dir.mkdirs();
            loadCached(dir);if(done!=null)done.run();
            for(int i=0;i<SOURCES.length;i++){
                File f=new File(dir,i+".txt");
                if(!force&&f.exists()&&System.currentTimeMillis()-f.lastModified()<86400000L)continue;
                File temp=new File(dir,i+".tmp"); HttpURLConnection conn=null;
                try{
                    conn=(HttpURLConnection)new URL(SOURCES[i]).openConnection();
                    conn.setConnectTimeout(6000);conn.setReadTimeout(8000);conn.setInstanceFollowRedirects(false);
                    if(conn.getResponseCode()!=200)continue;
                    try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(temp)){
                        byte[] b=new byte[8192];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>MAX)throw new IOException("lista grande");out.write(b,0,n);}
                        if(total<1000)throw new IOException("lista incompleta");
                    }
                    try(BufferedReader r=new BufferedReader(new FileReader(temp))){String first=r.readLine();if(first==null||!first.startsWith("[Adblock"))throw new IOException("lista inválida");}
                    if(!temp.renameTo(f))throw new IOException("falha de gravação");
                }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();temp.delete();}
            }
            loadCached(dir);
            if(done!=null)done.run();
        });
    }
    void close(){worker.shutdownNow();}
}
